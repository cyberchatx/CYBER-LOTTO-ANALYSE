package com.example.domain.stats

import com.example.domain.model.DataQualityReport
import com.example.domain.model.DrawRecord
import com.example.domain.model.IssueSeverity
import com.example.domain.model.LotteryType
import com.example.domain.model.NumberStat
import com.example.domain.model.PairStat
import com.example.domain.model.RangeBucket
import com.example.domain.model.StatisticalReport
import com.example.domain.model.ValidationIssue
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

object StatisticalAnalyzer {

    fun analyze(lotteryType: LotteryType, rawDraws: List<DrawRecord>): StatisticalReport? {
        val currentEraDraws = rawDraws
            .filter { it.lotteryType == lotteryType && it.isCurrentFormatEra() }
            .sortedByDescending { it.drawDate }
        val draws = (if (currentEraDraws.isNotEmpty()) {
            currentEraDraws
        } else {
            rawDraws
                .filter { it.lotteryType == lotteryType && it.isMainFormatValid() }
                .sortedByDescending { it.drawDate }
        }).take(100)

        if (draws.isEmpty()) return null

        val n = draws.size
        val mainCounts = IntArray(lotteryType.mainMax + 1)
        val bonusCounts = IntArray(lotteryType.bonusMax + 1)
        val mainPositions = Array(lotteryType.mainMax + 1) { mutableListOf<Int>() }
        val bonusPositions = Array(lotteryType.bonusMax + 1) { mutableListOf<Int>() }
        val pairCounts = mutableMapOf<Pair<Int, Int>, Int>()

        var evenCount = 0
        var oddCount = 0
        var lowCount = 0
        var highCount = 0
        var sumTotal = 0
        var minSum = Int.MAX_VALUE
        var maxSum = Int.MIN_VALUE
        var consecutiveDrawCount = 0
        var totalConsecutivePairs = 0

        draws.forEachIndexed { idx, draw ->
            val sortedMain = draw.mainNumbers.sorted()
            var drawSum = 0
            var hasConsecutive = false

            sortedMain.forEachIndexed { pos, num ->
                mainCounts[num]++
                mainPositions[num].add(idx)
                drawSum += num
                if (num % 2 == 0) evenCount++ else oddCount++
                if (num <= lotteryType.lowThreshold) lowCount++ else highCount++
                if (pos > 0 && num == sortedMain[pos - 1] + 1) {
                    hasConsecutive = true
                    totalConsecutivePairs++
                }
            }

            if (hasConsecutive) consecutiveDrawCount++
            sumTotal += drawSum
            if (drawSum < minSum) minSum = drawSum
            if (drawSum > maxSum) maxSum = drawSum

            // Co-occurrence pairs
            for (i in 0 until sortedMain.size) {
                for (j in i + 1 until sortedMain.size) {
                    val key = sortedMain[i] to sortedMain[j]
                    pairCounts[key] = (pairCounts[key] ?: 0) + 1
                }
            }

            if (draw.isBonusCompatibleWithCurrentFormat()) {
                draw.bonusNumbers.forEach { b ->
                    bonusCounts[b]++
                    bonusPositions[b].add(idx)
                }
            }
        }

        val bonusDrawCount = draws.count { it.isBonusCompatibleWithCurrentFormat() }
        val bonusDataAvailable = bonusDrawCount > 0

        // Carryovers between consecutive draws (draws sorted newest -> oldest)
        var carryoverTotal = 0
        var maxCarryover = 0
        if (n >= 2) {
            for (i in 0 until n - 1) {
                val overlap = draws[i].mainNumbers.intersect(draws[i + 1].mainNumbers.toSet()).size
                carryoverTotal += overlap
                if (overlap > maxCarryover) maxCarryover = overlap
            }
        }
        val avgCarryover = if (n >= 2) carryoverTotal.toDouble() / (n - 1).toDouble() else 0.0

        val expectedMain = n.toDouble() * lotteryType.mainCount.toDouble() / lotteryType.mainMax.toDouble()
        val pMain = lotteryType.mainCount.toDouble() / lotteryType.mainMax.toDouble()
        val sdMain = sqrt(n.toDouble() * pMain * (1.0 - pMain)).coerceAtLeast(1e-6)

        val mainStats = (1..lotteryType.mainMax).map { num ->
            val count = mainCounts[num]
            val positions = mainPositions[num] // already ascending (0 = newest)
            val gap = positions.firstOrNull() ?: n
            val avgGap = if (positions.size >= 2) {
                positions.zipWithNext { a, b -> b - a }.average()
            } else {
                lotteryType.mainMax.toDouble() / lotteryType.mainCount.toDouble()
            }
            NumberStat(
                number = num,
                count = count,
                expectedCount = expectedMain,
                relativeFrequency = count.toDouble() / n.toDouble(),
                currentGap = gap,
                averageGap = avgGap,
                zScore = (count.toDouble() - expectedMain) / sdMain,
            )
        }

        val expectedBonus = if (bonusDataAvailable) {
            bonusDrawCount.toDouble() * lotteryType.bonusCount.toDouble() / lotteryType.bonusMax.toDouble()
        } else {
            0.0
        }
        val pBonus = lotteryType.bonusCount.toDouble() / lotteryType.bonusMax.toDouble()
        val sdBonus = if (bonusDataAvailable) {
            sqrt(bonusDrawCount.toDouble() * pBonus * (1.0 - pBonus)).coerceAtLeast(1e-6)
        } else {
            1.0
        }

        val bonusStats = (1..lotteryType.bonusMax).map { num ->
            val count = bonusCounts[num]
            val positions = bonusPositions[num]
            val gap = if (bonusDataAvailable) (positions.firstOrNull() ?: bonusDrawCount) else 0
            val avgGap = if (positions.size >= 2) {
                positions.zipWithNext { a, b -> b - a }.average()
            } else {
                lotteryType.bonusMax.toDouble() / lotteryType.bonusCount.toDouble()
            }
            NumberStat(
                number = num,
                count = count,
                expectedCount = expectedBonus,
                relativeFrequency = if (bonusDataAvailable) count.toDouble() / bonusDrawCount.toDouble() else 0.0,
                currentGap = gap,
                averageGap = avgGap,
                zScore = if (bonusDataAvailable) (count.toDouble() - expectedBonus) / sdBonus else 0.0,
            )
        }

        // Chi-square goodness-of-fit tests (observed vs uniform expected)
        val mainChiSq = mainStats.sumOf { stat ->
            val diff = stat.count - stat.expectedCount
            if (stat.expectedCount > 0.0) (diff * diff) / stat.expectedCount else 0.0
        }
        val mainDf = lotteryType.mainMax - 1
        val mainP = upperGammaPValue(mainDf / 2.0, mainChiSq / 2.0)

        val bonusChiSq = if (bonusDataAvailable) {
            bonusStats.sumOf { stat ->
                val diff = stat.count - stat.expectedCount
                if (stat.expectedCount > 0.0) (diff * diff) / stat.expectedCount else 0.0
            }
        } else {
            0.0
        }
        val bonusDf = lotteryType.bonusMax - 1
        val bonusP = if (bonusDataAvailable) upperGammaPValue(bonusDf / 2.0, bonusChiSq / 2.0) else 1.0

        // Expected pair co-occurrence count
        val pairProb = (lotteryType.mainCount.toDouble() / lotteryType.mainMax.toDouble()) *
            ((lotteryType.mainCount - 1).toDouble() / (lotteryType.mainMax - 1).toDouble())
        val expectedPairCount = n.toDouble() * pairProb

        val topPairs = pairCounts.entries
            .sortedWith(compareByDescending<Map.Entry<Pair<Int, Int>, Int>> { it.value }.thenBy { it.key.first }.thenBy { it.key.second })
            .take(10)
            .map { (pair, count) ->
                PairStat(
                    first = pair.first,
                    second = pair.second,
                    count = count,
                    expectedCount = expectedPairCount,
                    lift = if (expectedPairCount > 0.0) count.toDouble() / expectedPairCount else 0.0,
                )
            }

        // Decade / range buckets
        val bucketRanges = when (lotteryType) {
            LotteryType.EUROMILLIONS -> listOf(1..10, 11..20, 21..30, 31..40, 41..50)
            LotteryType.SWISS_LOTTO -> listOf(1..7, 8..14, 15..21, 22..28, 29..35, 36..42)
        }
        val totalMainHits = (n * lotteryType.mainCount).toDouble()
        val rangeBuckets = bucketRanges.map { range ->
            val count = range.sumOf { mainCounts[it] }
            val expected = totalMainHits * (range.count().toDouble() / lotteryType.mainMax.toDouble())
            RangeBucket(
                label = "${range.first}–${range.last}",
                count = count,
                expectedCount = expected,
                share = if (totalMainHits > 0.0) (count / totalMainHits).toFloat() else 0f,
            )
        }

        // Objective statistical anomaly detection
        val anomalies = mutableListOf<String>()
        if (n < 30) {
            anomalies.add("Kleine Stichprobe ($n Ziehungen): Zufallsschwankungen überlagern echte Verteilungen deutlich.")
        }
        if (mainP < 0.05) {
            anomalies.add(
                "Chi²-Test Hauptzahlen auffällig (χ²=${fmt(mainChiSq)}, p=${fmtP(mainP)} < 0,05): " +
                    "Abweichung von Gleichverteilung beobachten, aber nicht voreilig als Vorhersagesignal werten."
            )
        } else {
            anomalies.add(
                "Chi²-Test Hauptzahlen unauffällig (χ²=${fmt(mainChiSq)}, p=${fmtP(mainP)}): " +
                    "Verteilung entspricht statistisch einer fairen Gleichverteilung."
            )
        }
        val extremeMain = mainStats.filter { abs(it.zScore) >= 2.2 }.sortedByDescending { abs(it.zScore) }
        if (extremeMain.isNotEmpty()) {
            val top = extremeMain.first()
            val dir = if (top.zScore > 0) "häufiger" else "seltener"
            anomalies.add(
                "Ausreisser Zahl ${top.number}: ${top.count}× gezogen ($dir als Erwartungswert ${fmt(top.expectedCount)}, z=${fmt(top.zScore)})."
            )
        }
        if (!bonusDataAvailable) {
            anomalies.add(
                "Hinweis ${lotteryType.bonusPluralLabel}: Im aktuellen Analysefenster fehlen ${lotteryType.bonusPluralLabel} (1–${lotteryType.bonusMax}) im importierten Archiv. Es werden keine Werte erfunden."
            )
        } else if (bonusP < 0.05) {
            anomalies.add(
                "Chi²-Test ${lotteryType.bonusPluralLabel} auffällig (χ²=${fmt(bonusChiSq)}, p=${fmtP(bonusP)})."
            )
        }
        val expectedEvenShare = (1..lotteryType.mainMax).count { it % 2 == 0 }.toDouble() / lotteryType.mainMax.toDouble()
        val observedEvenShare = evenCount.toDouble() / totalMainHits
        if (abs(observedEvenShare - expectedEvenShare) > 0.05 && n >= 20) {
            anomalies.add(
                "Gerade/Ungerade verschoben: ${fmt(observedEvenShare * 100)} % gerade (Erwartung ${fmt(expectedEvenShare * 100)} %)."
            )
        }

        return StatisticalReport(
            lotteryType = lotteryType,
            drawCount = n,
            mainStats = mainStats,
            bonusStats = bonusStats,
            hottestMain = mainStats.sortedWith(compareByDescending<NumberStat> { it.count }.thenBy { it.number }).take(8),
            coldestMain = mainStats.sortedWith(compareBy<NumberStat> { it.count }.thenBy { it.number }).take(8),
            longestOverdueMain = mainStats.sortedWith(compareByDescending<NumberStat> { it.currentGap }.thenBy { it.number }).take(8),
            hottestBonus = bonusStats.sortedWith(compareByDescending<NumberStat> { it.count }.thenBy { it.number }).take(if (lotteryType == LotteryType.EUROMILLIONS) 5 else 3),
            coldestBonus = bonusStats.sortedWith(compareBy<NumberStat> { it.count }.thenBy { it.number }).take(if (lotteryType == LotteryType.EUROMILLIONS) 5 else 3),
            evenCount = evenCount,
            oddCount = oddCount,
            lowCount = lowCount,
            highCount = highCount,
            averageSum = sumTotal.toDouble() / n.toDouble(),
            minSum = if (minSum == Int.MAX_VALUE) 0 else minSum,
            maxSum = if (maxSum == Int.MIN_VALUE) 0 else maxSum,
            topPairs = topPairs,
            consecutivePairDrawRate = consecutiveDrawCount.toDouble() / n.toDouble(),
            consecutivePairCount = totalConsecutivePairs,
            avgCarryoverBetweenDraws = avgCarryover,
            maxCarryover = maxCarryover,
            rangeBuckets = rangeBuckets,
            mainChiSquare = mainChiSq,
            mainChiSquareDf = mainDf,
            mainUniformPValue = mainP,
            bonusChiSquare = bonusChiSq,
            bonusChiSquareDf = bonusDf,
            bonusUniformPValue = bonusP,
            anomalies = anomalies,
            bonusDrawCount = bonusDrawCount,
            bonusDataAvailable = bonusDataAvailable,
        )
    }

    fun auditDataQuality(
        lotteryType: LotteryType,
        allRecords: List<DrawRecord>,
        lastResearchMillis: Long?,
        sourceSummary: String,
    ): DataQualityReport {
        val scoped = allRecords.filter { it.lotteryType == lotteryType }
        val invalid = scoped.filter { !it.isHistoricallyValid() }
        val valid = scoped.filter { it.isHistoricallyValid() }
        val historicalFormatCount = valid.count { !it.isCurrentFormatEra() }
        val missingBonusCount = valid.count { !it.isBonusCompatibleWithCurrentFormat() }

        val byDate = valid.groupBy { it.drawDate }
        var duplicates = 0
        var conflicts = 0
        val issues = mutableListOf<ValidationIssue>()

        if (invalid.isNotEmpty()) {
            issues.add(
                ValidationIssue(
                    severity = IssueSeverity.ERROR,
                    title = "${invalid.size} ungültige Datensätze",
                    detail = "Zahlenbereich, Anzahl oder Datum verletzen das Format ${lotteryType.formatLabel}.",
                )
            )
        }

        byDate.forEach { (date, group) ->
            if (group.size > 1) {
                val distinctSignatures = group.map {
                    "${it.mainNumbers.sorted().joinToString(",")}|${it.bonusNumbers.sorted().joinToString(",")}"
                }.distinct()
                if (distinctSignatures.size > 1) {
                    conflicts++
                    issues.add(
                        ValidationIssue(
                            severity = IssueSeverity.ERROR,
                            title = "Widerspruch am $date",
                            detail = "${distinctSignatures.size} abweichende Gewinnzahlenreihen für dasselbe Ziehungsdatum.",
                        )
                    )
                } else {
                    duplicates += group.size - 1
                }
            }
        }

        if (duplicates > 0) {
            issues.add(
                ValidationIssue(
                    severity = IssueSeverity.WARNING,
                    title = "$duplicates doppelte Einträge bereinigt",
                    detail = "Identische Datensätze wurden für die Analyse nur einmal gezählt.",
                )
            )
        }

        val uniqueDates = byDate.keys.sortedDescending()
        val earliestDate = uniqueDates.lastOrNull()
        val latestDate = uniqueDates.firstOrNull()

        // Estimate missing scheduled draw dates between earliest and latest draw
        var missingSchedule = 0
        if (earliestDate != null && latestDate != null) {
            val iso = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val startDate = runCatching { iso.parse(earliestDate) }.getOrNull()
            val endDate = runCatching { iso.parse(latestDate) }.getOrNull()
            if (startDate != null && endDate != null && !endDate.before(startDate)) {
                val expectedDays = when (lotteryType) {
                    LotteryType.EUROMILLIONS -> setOf(Calendar.TUESDAY, Calendar.FRIDAY)
                    LotteryType.SWISS_LOTTO -> setOf(Calendar.WEDNESDAY, Calendar.SATURDAY)
                }
                val dateSet = byDate.keys
                val cal = Calendar.getInstance().apply { time = startDate }
                while (!cal.time.after(endDate)) {
                    if (cal.get(Calendar.DAY_OF_WEEK) in expectedDays && iso.format(cal.time) !in dateSet) {
                        missingSchedule++
                    }
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
            }
        }

        if (missingSchedule > 0) {
            issues.add(
                ValidationIssue(
                    severity = IssueSeverity.WARNING,
                    title = "$missingSchedule erwartete Ziehungen fehlen",
                    detail = "Im Zeitraum $earliestDate bis $latestDate fehlen reguläre Ziehungstage. Es werden keine Zahlen erfunden.",
                )
            )
        }

        val uniqueMainCompatible = valid.filter { it.isMainFormatValid() }.map { it.drawDate }.distinct().size
        val verifiedCount = uniqueMainCompatible.coerceAtMost(100)
        val archiveCount = uniqueDates.size

        if (historicalFormatCount > 0) {
            val eraDetail = when (lotteryType) {
                LotteryType.EUROMILLIONS -> "Historische Stern-Pools (1–9 bis 2011, 1–11 bis 2016) im Archiv gespeichert; Analyse nutzt das aktuelle 5/50+2/12-Format."
                LotteryType.SWISS_LOTTO -> "Historische Bereiche (1–40 / 1–42 / 1–45) im Archiv erhalten; Analyse & Tipps nutzen das aktuelle 6/42-Format ab 2013."
            }
            issues.add(
                ValidationIssue(
                    severity = IssueSeverity.INFO,
                    title = "$historicalFormatCount Ziehungen aus früheren Regelzeiträumen",
                    detail = eraDetail,
                )
            )
        }
        if (lotteryType == LotteryType.SWISS_LOTTO) {
            val modernMissingBonus = valid.count { it.drawDate >= "2013-01-12" && !it.isBonusCompatibleWithCurrentFormat() }
            if (modernMissingBonus > 0) {
                issues.add(
                    ValidationIssue(
                        severity = IssueSeverity.WARNING,
                        title = "Glückszahlen fehlen in $modernMissingBonus Ziehungen ab 2013",
                        detail = "Im übergebenen Archiv sind ab 2013-01-12 keine Glückszahlen (1–6) enthalten. Sie werden nicht erfunden.",
                    )
                )
            }
        }
        if (verifiedCount in 1..99) {
            issues.add(
                ValidationIssue(
                    severity = IssueSeverity.INFO,
                    title = "Teilbestand: $verifiedCount / 100 Ziehungen",
                    detail = "Aktuell stehen $verifiedCount verifizierte Ziehungen zur Verfügung. Fehlende Daten werden nicht künstlich ergänzt.",
                )
            )
        } else if (verifiedCount == 0) {
            issues.add(
                ValidationIssue(
                    severity = IssueSeverity.WARNING,
                    title = "Noch keine Ziehungen geladen",
                    detail = "Starte die Live-Recherche oder importiere offizielle CSV-/JSON-Daten.",
                )
            )
        }

        return DataQualityReport(
            lotteryType = lotteryType,
            targetCount = 100,
            verifiedCount = verifiedCount,
            duplicateCount = duplicates,
            conflictCount = conflicts,
            missingScheduleCount = missingSchedule,
            invalidCount = invalid.size,
            earliestDate = earliestDate,
            latestDate = latestDate,
            lastResearchMillis = lastResearchMillis,
            sourceSummary = sourceSummary,
            issues = issues,
            archiveCount = archiveCount,
            historicalFormatCount = historicalFormatCount,
            missingBonusCount = missingBonusCount,
        )
    }

    /**
     * Regularized upper incomplete gamma function Q(a, x) = 1 - P(a, x),
     * used for exact Chi-square right-tail p-value.
     */
    fun upperGammaPValue(a: Double, x: Double): Double {
        if (a <= 0.0) return 1.0
        if (x <= 0.0) return 1.0
        return if (x < a + 1.0) {
            (1.0 - gammaSeries(a, x)).coerceIn(0.0, 1.0)
        } else {
            gammaContinuedFraction(a, x).coerceIn(0.0, 1.0)
        }
    }

    private fun gammaSeries(a: Double, x: Double): Double {
        val gln = lnGamma(a)
        var ap = a
        var sum = 1.0 / a
        var del = sum
        repeat(200) {
            ap += 1.0
            del *= x / ap
            sum += del
            if (abs(del) < abs(sum) * 1e-12) {
                return sum * exp(-x + a * ln(x) - gln)
            }
        }
        return sum * exp(-x + a * ln(x) - gln)
    }

    private fun gammaContinuedFraction(a: Double, x: Double): Double {
        val gln = lnGamma(a)
        val fpMin = 1e-30
        var b = x + 1.0 - a
        var c = 1.0 / fpMin
        var d = 1.0 / b
        var h = d
        for (i in 1..200) {
            val an = -i.toDouble() * (i.toDouble() - a)
            b += 2.0
            d = an * d + b
            if (abs(d) < fpMin) d = fpMin
            c = b + an / c
            if (abs(c) < fpMin) c = fpMin
            d = 1.0 / d
            val del = d * c
            h *= del
            if (abs(del - 1.0) < 1e-12) break
        }
        return exp(-x + a * ln(x) - gln) * h
    }

    /** Lanczos approximation of ln(Gamma(z)) for z > 0. */
    private fun lnGamma(z: Double): Double {
        val coeffs = doubleArrayOf(
            76.18009172947146,
            -86.50532032941677,
            24.01409824083091,
            -1.231739572450155,
            0.001208650973866179,
            -0.000005395239384953,
        )
        var x = z
        var y = z
        var tmp = x + 5.5
        tmp -= (x + 0.5) * ln(tmp)
        var ser = 1.000000000190015
        for (c in coeffs) {
            y += 1.0
            ser += c / y
        }
        return -tmp + ln(2.5066282746310005 * ser / x)
    }

    /** Right-tail p-value for a standard normal z-score (one-sided: testing > baseline). */
    fun normalUpperTailPValue(z: Double): Double {
        return 0.5 * erfc(z / sqrt(2.0))
    }

    private fun erfc(x: Double): Double {
        val z = abs(x)
        val t = 1.0 / (1.0 + 0.5 * z)
        val r = t * exp(
            -z * z - 1.26551223 +
                t * (1.00002368 +
                    t * (0.37409196 +
                        t * (0.09678418 +
                            t * (-0.18628806 +
                                t * (0.27886807 +
                                    t * (-1.13520398 +
                                        t * (1.48851587 +
                                            t * (-0.82215223 +
                                                t * 0.17087277))))))))
        )
        return if (x >= 0.0) r else 2.0 - r
    }

    private fun fmt(v: Double): String = String.format(Locale.GERMAN, "%.2f", v)
    private fun fmtP(v: Double): String = if (v < 0.001) "< 0,001" else String.format(Locale.GERMAN, "%.3f", v)
}
