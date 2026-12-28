package com.example.domain.stats

import com.example.domain.model.BacktestReport
import com.example.domain.model.DrawRecord
import com.example.domain.model.LotteryType
import com.example.domain.model.ModelKind
import com.example.domain.model.ModelMetric
import com.example.domain.model.SuggestedTicket
import java.util.Locale
import kotlin.math.sqrt
import kotlin.random.Random

object WalkForwardBacktester {

    const val CURRENT_MODEL_VERSION = "CLI-v1.0.0"

    /**
     * Strictly out-of-sample Walk-Forward Backtesting:
     * For each target draw at index t (chronological oldest -> newest),
     * EVERY model uses ONLY history draws [0 until t] — zero future leakage.
     */
    fun runBacktest(
        lotteryType: LotteryType,
        rawDraws: List<DrawRecord>,
        modelVersion: String = CURRENT_MODEL_VERSION,
    ): BacktestReport? {
        val currentEra = rawDraws
            .filter { it.lotteryType == lotteryType && it.isCurrentFormatEra() }
            .sortedBy { it.drawDate }
        val chronological = (if (currentEra.size >= 8) {
            currentEra
        } else {
            rawDraws
                .filter { it.lotteryType == lotteryType && it.isMainFormatValid() }
                .sortedBy { it.drawDate }
        }).takeLast(100)

        val minHistory = when {
            chronological.size >= 40 -> 20
            chronological.size >= 20 -> 10
            chronological.size >= 8 -> 4
            else -> return null
        }

        val evaluatedCount = chronological.size - minHistory
        val modelHitsMain = mutableMapOf<ModelKind, MutableList<Double>>()
        val modelHitsBonus = mutableMapOf<ModelKind, MutableList<Double>>()
        ModelKind.entries.forEach {
            modelHitsMain[it] = mutableListOf()
            modelHitsBonus[it] = mutableListOf()
        }

        // Fixed seed for reproducible audit comparison
        val rng = Random(20261228L + lotteryType.ordinal * 997L)

        for (t in minHistory until chronological.size) {
            val history = chronological.subList(0, t)
            val actual = chronological[t]
            val actualMain = actual.mainNumbers.toSet()
            val hasBonus = actual.isBonusCompatibleWithCurrentFormat()
            val actualBonus = if (hasBonus) actual.bonusNumbers.toSet() else emptySet()

            // Precompute scores strictly from history [0..t-1]
            val freqMain = computeFrequencyScores(history, lotteryType.mainMax, isBonus = false)
            val shortHistory = history.takeLast(minOf(20, history.size))
            val shortMain = computeFrequencyScores(shortHistory, lotteryType.mainMax, isBonus = false)
            val pairMain = computePairAffinityScores(history, lotteryType.mainMax)
            val dualMain = DoubleArray(lotteryType.mainMax + 1) { i ->
                0.55 * freqMain[i] + 0.45 * shortMain[i]
            }
            val weightedMain = computeBalancedScores(lotteryType, freqMain, pairMain, history)
            val ensembleMain = DoubleArray(lotteryType.mainMax + 1) { i ->
                0.25 * freqMain[i] + 0.25 * dualMain[i] + 0.25 * pairMain[i] + 0.25 * weightedMain[i]
            }

            val freqBonus = computeFrequencyScores(history, lotteryType.bonusMax, isBonus = true)
            val shortBonus = computeFrequencyScores(shortHistory, lotteryType.bonusMax, isBonus = true)
            val dualBonus = DoubleArray(lotteryType.bonusMax + 1) { i ->
                0.55 * freqBonus[i] + 0.45 * shortBonus[i]
            }

            // 1. Monte-Carlo Random Baseline (averaged over 25 random tickets per draw for low variance)
            var randMainSum = 0.0
            var randBonusSum = 0.0
            val mcTrials = 25
            repeat(mcTrials) {
                val rMain = (1..lotteryType.mainMax).shuffled(rng).take(lotteryType.mainCount)
                val rBonus = (1..lotteryType.bonusMax).shuffled(rng).take(lotteryType.bonusCount)
                randMainSum += rMain.count { it in actualMain }
                randBonusSum += rBonus.count { it in actualBonus }
            }
            modelHitsMain[ModelKind.RANDOM]!!.add(randMainSum / mcTrials)
            if (hasBonus) {
                modelHitsBonus[ModelKind.RANDOM]!!.add(randBonusSum / mcTrials)
            }

            // 2-6. Statistical models
            val selections = mapOf(
                ModelKind.FREQUENCY to (pickTopBalanced(freqMain, lotteryType.mainCount, lotteryType.lowThreshold) to pickTop(freqBonus, lotteryType.bonusCount)),
                ModelKind.DUAL_WINDOW to (pickTopBalanced(dualMain, lotteryType.mainCount, lotteryType.lowThreshold) to pickTop(dualBonus, lotteryType.bonusCount)),
                ModelKind.PAIR_AFFINITY to (pickTopBalanced(pairMain, lotteryType.mainCount, lotteryType.lowThreshold) to pickTop(freqBonus, lotteryType.bonusCount)),
                ModelKind.WEIGHTED_STATS to (pickTopBalanced(weightedMain, lotteryType.mainCount, lotteryType.lowThreshold) to pickTop(dualBonus, lotteryType.bonusCount)),
                ModelKind.ENSEMBLE to (pickTopBalanced(ensembleMain, lotteryType.mainCount, lotteryType.lowThreshold) to pickTop(dualBonus, lotteryType.bonusCount)),
            )

            selections.forEach { (kind, pair) ->
                val (mPick, bPick) = pair
                modelHitsMain[kind]!!.add(mPick.count { it in actualMain }.toDouble())
                if (hasBonus) {
                    modelHitsBonus[kind]!!.add(bPick.count { it in actualBonus }.toDouble())
                }
            }
        }

        val expectedRandomMain = lotteryType.expectedMainHitsRandom
        val expectedRandomBonus = lotteryType.expectedBonusHitsRandom
        val bonusEvaluatedCount = modelHitsBonus[ModelKind.RANDOM]?.size ?: 0

        val metrics = ModelKind.entries.map { kind ->
            val mainList = modelHitsMain[kind]!!
            val bonusList = modelHitsBonus[kind]!!
            val avgMain = mainList.average()
            val avgBonus = if (bonusList.isNotEmpty()) bonusList.average() else 0.0
            val deltaMain = avgMain - expectedRandomMain
            val deltaBonus = if (bonusList.isNotEmpty()) avgBonus - expectedRandomBonus else 0.0
            val hitTwoPlus = mainList.count { it >= 2.0 }.toDouble() / evaluatedCount.toDouble()

            // Hypergeometric variance for a single random draw:
            // Var(X) = n * (K/N) * (1 - K/N) * (N - n) / (N - 1)
            val nPick = lotteryType.mainCount.toDouble()
            val nTotal = lotteryType.mainMax.toDouble()
            val p = nPick / nTotal
            val singleVar = nPick * p * (1.0 - p) * ((nTotal - nPick) / (nTotal - 1.0))
            val seMean = sqrt(singleVar / evaluatedCount.toDouble()).coerceAtLeast(1e-6)

            val zScore = deltaMain / seMean
            val pValue = StatisticalAnalyzer.normalUpperTailPValue(zScore)
            val isSignificant = kind != ModelKind.RANDOM && deltaMain > 0.0 && pValue < 0.05

            val verdict = when {
                kind == ModelKind.RANDOM -> "Referenzbasis (theor. Ø ${fmt(expectedRandomMain)} Treffer)"
                isSignificant -> "Signifikant über Zufallsbasis (p=${fmtP(pValue)})"
                deltaMain > 0.0 -> "Leicht positiv (+${fmt(deltaMain)}), nicht signifikant (p=${fmtP(pValue)})"
                else -> "Kein Vorteil gegenüber Zufall (${fmt(deltaMain)}, p=${fmtP(pValue)})"
            }

            ModelMetric(
                kind = kind,
                evaluatedDraws = evaluatedCount,
                avgMainHits = avgMain,
                avgBonusHits = avgBonus,
                randomBaselineMain = expectedRandomMain,
                randomBaselineBonus = expectedRandomBonus,
                deltaMainVsRandom = deltaMain,
                deltaBonusVsRandom = deltaBonus,
                zScoreVsRandom = zScore,
                pValueVsRandom = pValue,
                hitTwoPlusRate = hitTwoPlus,
                isStatisticallyBetter = isSignificant,
                verdict = verdict,
            )
        }

        val bestNonRandom = metrics
            .filter { it.kind != ModelKind.RANDOM }
            .maxByOrNull { it.avgMainHits } ?: metrics.first()

        val hasProvenAdvantage = bestNonRandom.isStatisticallyBetter
        val bonusSuffix = if (bonusEvaluatedCount == 0) {
            " (Hinweis: ${lotteryType.bonusPluralLabel} fehlen im ausgewerteten Archivzeitraum.)"
        } else {
            ""
        }
        val summaryStatement = (if (hasProvenAdvantage) {
            "Im Walk-Forward-Test ($evaluatedCount Ziehungen) erreichte ${bestNonRandom.kind.displayName} " +
                "Ø ${fmt(bestNonRandom.avgMainHits)} Haupttreffer (Δ ${signedFmt(bestNonRandom.deltaMainVsRandom)}, p=${fmtP(bestNonRandom.pValueVsRandom)}). " +
                "Hinweis: Auch ein historisch signifikanter Wert garantiert keinen künftigen Gewinn (Stichprobenrisiko)."
        } else {
            "Über $evaluatedCount Out-of-Sample-Ziehungen wurde keine statistisch signifikante Überlegenheit " +
                "gegenüber der Zufallsbasis (Ø ${fmt(expectedRandomMain)} Haupttreffer) nachgewiesen. " +
                "Bestes Modell im Test: ${bestNonRandom.kind.displayName} (Ø ${fmt(bestNonRandom.avgMainHits)}, p=${fmtP(bestNonRandom.pValueVsRandom)})."
        }) + bonusSuffix

        return BacktestReport(
            lotteryType = lotteryType,
            modelVersion = modelVersion,
            trainingWindow = minHistory,
            evaluatedDraws = evaluatedCount,
            computedAtMillis = System.currentTimeMillis(),
            metrics = metrics,
            bestModelKind = bestNonRandom.kind,
            hasProvenAdvantage = hasProvenAdvantage,
            summaryStatement = summaryStatement,
        )
    }

    /**
     * Generates 5 distinct statistical combinations for the next draw.
     * Explicitly uses transparent multi-factor statistical weighting and avoids the Gambler's Fallacy.
     */
    fun generateFiveSuggestions(
        lotteryType: LotteryType,
        rawDraws: List<DrawRecord>,
        backtest: BacktestReport?,
    ): List<SuggestedTicket> {
        val currentEra = rawDraws
            .filter { it.lotteryType == lotteryType && it.isCurrentFormatEra() }
            .sortedBy { it.drawDate }
        val history = (if (currentEra.isNotEmpty()) {
            currentEra
        } else {
            rawDraws
                .filter { it.lotteryType == lotteryType && it.isMainFormatValid() }
                .sortedBy { it.drawDate }
        }).takeLast(100)

        if (history.isEmpty()) return emptyList()
        val hasBonusHistory = history.any { it.isBonusCompatibleWithCurrentFormat() }

        val freqMain = computeFrequencyScores(history, lotteryType.mainMax, isBonus = false)
        val shortHistory = history.takeLast(minOf(20, history.size))
        val shortMain = computeFrequencyScores(shortHistory, lotteryType.mainMax, isBonus = false)
        val pairMain = computePairAffinityScores(history, lotteryType.mainMax)
        val dualMain = DoubleArray(lotteryType.mainMax + 1) { i -> 0.55 * freqMain[i] + 0.45 * shortMain[i] }
        val weightedMain = computeBalancedScores(lotteryType, freqMain, pairMain, history)
        val ensembleMain = DoubleArray(lotteryType.mainMax + 1) { i ->
            0.25 * freqMain[i] + 0.25 * dualMain[i] + 0.25 * pairMain[i] + 0.25 * weightedMain[i]
        }

        val freqBonus = computeFrequencyScores(history, lotteryType.bonusMax, isBonus = true)
        val shortBonus = computeFrequencyScores(shortHistory, lotteryType.bonusMax, isBonus = true)
        val dualBonus = DoubleArray(lotteryType.bonusMax + 1) { i -> 0.55 * freqBonus[i] + 0.45 * shortBonus[i] }

        val pairMatrix = buildPairCountMatrix(history, lotteryType.mainMax)
        val seed = System.currentTimeMillis() xor (history.size * 31L)
        val rng = Random(seed)
        val usedSignatures = mutableSetOf<String>()

        data class Recipe(val model: ModelKind, val scores: DoubleArray, val bonusScores: DoubleArray, val label: String)

        val recipes = listOf(
            Recipe(
                ModelKind.ENSEMBLE,
                ensembleMain,
                dualBonus,
                "Ausgewogener Ensemble-Vorschlag aus Häufigkeit, Kurzzeit-Trend und Paar-Affinität.",
            ),
            Recipe(
                ModelKind.WEIGHTED_STATS,
                weightedMain,
                freqBonus,
                "Fokus auf ausgeglichene Gerade/Ungerade- und Hoch/Tief-Verteilung ohne Überfälligkeits-Boost.",
            ),
            Recipe(
                ModelKind.PAIR_AFFINITY,
                pairMain,
                dualBonus,
                "Priorisiert Zahlen mit überdurchschnittlich beobachteten gemeinsamen Ziehungen.",
            ),
            Recipe(
                ModelKind.DUAL_WINDOW,
                dualMain,
                shortBonus,
                "Kombiniert Langzeitfenster (${history.size} Ziehungen) mit Kurzzeitfenster (${shortHistory.size} Ziehungen).",
            ),
            Recipe(
                ModelKind.FREQUENCY,
                freqMain,
                freqBonus,
                if (backtest != null && !backtest.hasProvenAdvantage) {
                    "Reiner Häufigkeits-Mix zur Vergleichsbeobachtung (kein nachgewiesener Vorteil ggü. Zufall)."
                } else {
                    "Basierend auf historischer Ziehungshäufigkeit mit Diversitäts-Streuung."
                },
            ),
        )

        return recipes.mapIndexed { idx, recipe ->
            var bestMain: List<Int> = emptyList()
            var bestBonus: List<Int> = emptyList()
            for (attempt in 0 until 80) {
                val candidateMain = sampleWeightedUnique(
                    scores = recipe.scores,
                    maxNum = lotteryType.mainMax,
                    pickCount = lotteryType.mainCount,
                    rng = rng,
                    lowThreshold = lotteryType.lowThreshold,
                    temperature = 0.85 + (attempt * 0.02),
                ).sorted()
                val sig = candidateMain.joinToString("-")
                if (sig !in usedSignatures) {
                    usedSignatures.add(sig)
                    bestMain = candidateMain
                    bestBonus = sampleWeightedBonus(
                        scores = recipe.bonusScores,
                        maxNum = lotteryType.bonusMax,
                        pickCount = lotteryType.bonusCount,
                        rng = rng,
                        diversifyShift = idx,
                    ).sorted()
                    break
                }
            }
            if (bestMain.isEmpty()) {
                bestMain = (1..lotteryType.mainMax).shuffled(rng).take(lotteryType.mainCount).sorted()
                bestBonus = (1..lotteryType.bonusMax).shuffled(rng).take(lotteryType.bonusCount).sorted()
            }

            val evens = bestMain.count { it % 2 == 0 }
            val odds = bestMain.size - evens
            val lows = bestMain.count { it <= lotteryType.lowThreshold }
            val highs = bestMain.size - lows
            val sumVal = bestMain.sum()
            val pairScore = computeComboPairScore(bestMain, pairMatrix, history.size)

            val rationaleText = if (!hasBonusHistory) {
                "${recipe.label} (${lotteryType.bonusLabel} 1–${lotteryType.bonusMax} gleichverteilt, da im Archiv keine vorliegt.)"
            } else {
                recipe.label
            }

            SuggestedTicket(
                index = idx + 1,
                mainNumbers = bestMain,
                bonusNumbers = bestBonus,
                modelKind = recipe.model,
                rationale = rationaleText,
                evenOddLabel = "${evens}G / ${odds}U",
                lowHighLabel = "${lows}T / ${highs}H",
                sumValue = sumVal,
                pairScore = pairScore,
            )
        }
    }

    private fun computeFrequencyScores(draws: List<DrawRecord>, maxNum: Int, isBonus: Boolean): DoubleArray {
        val counts = DoubleArray(maxNum + 1)
        draws.forEach { d ->
            val list = if (isBonus) {
                if (d.isBonusCompatibleWithCurrentFormat()) d.bonusNumbers else emptyList()
            } else {
                d.mainNumbers
            }
            list.forEach { n ->
                if (n in 1..maxNum) counts[n] += 1.0
            }
        }
        // Laplace smoothing so unseen numbers never collapse to 0
        val smoothed = DoubleArray(maxNum + 1)
        var maxVal = 0.0
        for (i in 1..maxNum) {
            smoothed[i] = counts[i] + 1.0
            if (smoothed[i] > maxVal) maxVal = smoothed[i]
        }
        if (maxVal > 0.0) {
            for (i in 1..maxNum) smoothed[i] /= maxVal
        }
        return smoothed
    }

    private fun buildPairCountMatrix(draws: List<DrawRecord>, maxNum: Int): Array<IntArray> {
        val mat = Array(maxNum + 1) { IntArray(maxNum + 1) }
        draws.forEach { d ->
            val sorted = d.mainNumbers.sorted()
            for (i in sorted.indices) {
                for (j in i + 1 until sorted.size) {
                    val a = sorted[i]
                    val b = sorted[j]
                    if (a in 1..maxNum && b in 1..maxNum) {
                        mat[a][b]++
                        mat[b][a]++
                    }
                }
            }
        }
        return mat
    }

    private fun computePairAffinityScores(draws: List<DrawRecord>, maxNum: Int): DoubleArray {
        val mat = buildPairCountMatrix(draws, maxNum)
        val totals = DoubleArray(maxNum + 1)
        var maxVal = 0.0
        for (i in 1..maxNum) {
            var sum = 1.0
            for (j in 1..maxNum) sum += mat[i][j].toDouble()
            totals[i] = sum
            if (sum > maxVal) maxVal = sum
        }
        if (maxVal > 0.0) {
            for (i in 1..maxNum) totals[i] /= maxVal
        }
        return totals
    }

    private fun computeBalancedScores(
        lotteryType: LotteryType,
        freq: DoubleArray,
        pair: DoubleArray,
        history: List<DrawRecord>,
    ): DoubleArray {
        val maxNum = lotteryType.mainMax
        val shortWindow = history.takeLast(minOf(15, history.size))
        val recentFreq = computeFrequencyScores(shortWindow, maxNum, isBonus = false)
        val out = DoubleArray(maxNum + 1)
        var maxVal = 0.0
        for (i in 1..maxNum) {
            // Explicitly neutral toward "overdue" gaps to avoid the Gambler's Fallacy.
            out[i] = 0.45 * freq[i] + 0.30 * pair[i] + 0.25 * recentFreq[i]
            if (out[i] > maxVal) maxVal = out[i]
        }
        if (maxVal > 0.0) {
            for (i in 1..maxNum) out[i] /= maxVal
        }
        return out
    }

    private fun computeComboPairScore(combo: List<Int>, mat: Array<IntArray>, drawCount: Int): Double {
        if (drawCount <= 0 || combo.size < 2) return 0.0
        var sum = 0.0
        var pairs = 0
        for (i in combo.indices) {
            for (j in i + 1 until combo.size) {
                sum += mat[combo[i]][combo[j]].toDouble()
                pairs++
            }
        }
        return if (pairs > 0) sum / (pairs * drawCount.toDouble()) * 100.0 else 0.0
    }

    private fun pickTop(scores: DoubleArray, count: Int): List<Int> {
        return (1 until scores.size)
            .sortedByDescending { scores[it] }
            .take(count)
            .sorted()
    }

    private fun pickTopBalanced(scores: DoubleArray, count: Int, lowThreshold: Int): List<Int> {
        val ranked = (1 until scores.size).sortedByDescending { scores[it] }
        val chosen = mutableListOf<Int>()
        val targetEven = count / 2
        val targetLow = count / 2

        for (num in ranked) {
            if (chosen.size >= count) break
            val curEven = chosen.count { it % 2 == 0 }
            val curLow = chosen.count { it <= lowThreshold }
            val remaining = count - chosen.size
            val needMoreEven = curEven < targetEven
            val needMoreOdd = (chosen.size - curEven) < (count - targetEven - 1)
            val needMoreLow = curLow < targetLow
            val needMoreHigh = (chosen.size - curLow) < (count - targetLow - 1)

            val okParity = (remaining > 2) ||
                (needMoreEven && num % 2 == 0) ||
                (needMoreOdd && num % 2 != 0) ||
                (!needMoreEven && !needMoreOdd)
            val okRange = (remaining > 2) ||
                (needMoreLow && num <= lowThreshold) ||
                (needMoreHigh && num > lowThreshold) ||
                (!needMoreLow && !needMoreHigh)

            if (okParity && okRange) chosen.add(num)
        }
        for (num in ranked) {
            if (chosen.size >= count) break
            if (num !in chosen) chosen.add(num)
        }
        return chosen.sorted()
    }

    private fun sampleWeightedUnique(
        scores: DoubleArray,
        maxNum: Int,
        pickCount: Int,
        rng: Random,
        lowThreshold: Int,
        temperature: Double,
    ): List<Int> {
        val pool = (1..maxNum).toMutableList()
        val chosen = mutableListOf<Int>()
        repeat(pickCount) {
            val weights = pool.map { n ->
                val base = scores[n].coerceAtLeast(0.05)
                // Slight soft balancing for realistic spread across even/odd & low/high
                val curEven = chosen.count { it % 2 == 0 }
                val curOdd = chosen.size - curEven
                val parityBoost = if (chosen.size >= 2 && ((n % 2 == 0 && curEven > curOdd + 1) || (n % 2 != 0 && curOdd > curEven + 1))) 0.55 else 1.0
                val curLow = chosen.count { it <= lowThreshold }
                val curHigh = chosen.size - curLow
                val rangeBoost = if (chosen.size >= 2 && ((n <= lowThreshold && curLow > curHigh + 1) || (n > lowThreshold && curHigh > curLow + 1))) 0.55 else 1.0
                Math.pow(base, 1.0 / temperature) * parityBoost * rangeBoost
            }
            val pick = weightedPick(pool, weights, rng)
            chosen.add(pick)
            pool.remove(pick)
        }
        return chosen
    }

    private fun sampleWeightedBonus(
        scores: DoubleArray,
        maxNum: Int,
        pickCount: Int,
        rng: Random,
        diversifyShift: Int,
    ): List<Int> {
        val pool = (1..maxNum).toMutableList()
        val chosen = mutableListOf<Int>()
        repeat(pickCount) {
            val weights = pool.map { n ->
                val base = scores[n].coerceAtLeast(0.1)
                val shiftBonus = if ((n + diversifyShift) % maxNum == 0) 1.35 else 1.0
                base * shiftBonus
            }
            val pick = weightedPick(pool, weights, rng)
            chosen.add(pick)
            pool.remove(pick)
        }
        return chosen
    }

    private fun weightedPick(items: List<Int>, weights: List<Double>, rng: Random): Int {
        val total = weights.sum().coerceAtLeast(1e-9)
        var r = rng.nextDouble() * total
        items.forEachIndexed { idx, item ->
            r -= weights[idx]
            if (r <= 0.0) return item
        }
        return items.last()
    }

    private fun fmt(v: Double): String = String.format(Locale.GERMAN, "%.2f", v)
    private fun signedFmt(v: Double): String = String.format(Locale.GERMAN, "%+.2f", v)
    private fun fmtP(v: Double): String = if (v < 0.001) "< 0,001" else String.format(Locale.GERMAN, "%.3f", v)
}
