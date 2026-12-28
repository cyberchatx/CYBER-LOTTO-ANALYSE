package com.example.domain.model

enum class LotteryType(
    val displayName: String,
    val shortName: String,
    val mainCount: Int,
    val mainMax: Int,
    val bonusCount: Int,
    val bonusMax: Int,
    val bonusLabel: String,
    val bonusPluralLabel: String,
    val lowThreshold: Int,
    val officialSource: String,
    val officialUrl: String,
) {
    EUROMILLIONS(
        displayName = "EuroMillions",
        shortName = "EuroMillions",
        mainCount = 5,
        mainMax = 50,
        bonusCount = 2,
        bonusMax = 12,
        bonusLabel = "Stern",
        bonusPluralLabel = "Sterne",
        lowThreshold = 25,
        officialSource = "euromillions.com / UK National Lottery",
        officialUrl = "https://www.euromillions.com/results",
    ),
    SWISS_LOTTO(
        displayName = "Swiss Lotto",
        shortName = "Swiss Lotto",
        mainCount = 6,
        mainMax = 42,
        bonusCount = 1,
        bonusMax = 6,
        bonusLabel = "Glückszahl",
        bonusPluralLabel = "Glückszahlen",
        lowThreshold = 21,
        officialSource = "swisslos.ch",
        officialUrl = "https://www.swisslos.ch/de/swisslotto/einzeltipps/gewinnzahlen/gewinnzahlen.html",
    );

    val expectedMainHitsRandom: Double
        get() = (mainCount.toDouble() * mainCount.toDouble()) / mainMax.toDouble()

    val expectedBonusHitsRandom: Double
        get() = (bonusCount.toDouble() * bonusCount.toDouble()) / bonusMax.toDouble()

    val mainRangeLabel: String
        get() = "$mainCount aus 1–$mainMax"

    val bonusRangeLabel: String
        get() = if (bonusCount == 1) "1 $bonusLabel (1–$bonusMax)" else "$bonusCount $bonusPluralLabel (1–$bonusMax)"

    val formatLabel: String
        get() = "$mainRangeLabel · $bonusRangeLabel"
}

enum class ModelKind(
    val displayName: String,
    val shortLabel: String,
    val description: String,
) {
    RANDOM(
        displayName = "Reine Zufallsauswahl",
        shortLabel = "Zufall",
        description = "Monte-Carlo-Zufallsbasis & analytischer Erwartungswert",
    ),
    FREQUENCY(
        displayName = "Häufigkeitsanalyse",
        shortLabel = "Häufigkeit",
        description = "Rankt Zahlen nach historischer Ziehungshäufigkeit",
    ),
    DUAL_WINDOW(
        displayName = "Langzeit- & Kurzzeit",
        shortLabel = "Lang/Kurz",
        description = "Gewichteter Mix aus Gesamtfenster (bis 100) und letzten 20 Ziehungen",
    ),
    PAIR_AFFINITY(
        displayName = "Kombinationen & Paare",
        shortLabel = "Paare",
        description = "Fördert historisch gemeinsam gezogene Zahlenpaare",
    ),
    WEIGHTED_STATS(
        displayName = "Gewichtetes Modell",
        shortLabel = "Gewichtet",
        description = "Kombiniert Häufigkeit, Gerade/Ungerade & Bereichsbalance ohne Überfälligkeits-Fehlschluss",
    ),
    ENSEMBLE(
        displayName = "Ensemble-Modell",
        shortLabel = "Ensemble",
        description = "Walk-Forward-gewichtete Kombination mehrerer Teilmodelle",
    ),
}

data class DrawRecord(
    val id: String,
    val lotteryType: LotteryType,
    val drawDate: String, // YYYY-MM-DD
    val mainNumbers: List<Int>,
    val bonusNumbers: List<Int>,
    val sourceName: String,
    val sourceUrl: String,
    val fetchedAtMillis: Long,
    val verified: Boolean = true,
) {
    fun isFormatValid(): Boolean {
        if (mainNumbers.size != lotteryType.mainCount) return false
        if (bonusNumbers.size != lotteryType.bonusCount) return false
        if (mainNumbers.distinct().size != lotteryType.mainCount) return false
        if (bonusNumbers.distinct().size != lotteryType.bonusCount) return false
        if (mainNumbers.any { it !in 1..lotteryType.mainMax }) return false
        if (bonusNumbers.any { it !in 1..lotteryType.bonusMax }) return false
        return ISO_DATE_REGEX.matches(drawDate)
    }

    fun isMainFormatValid(): Boolean {
        if (mainNumbers.size != lotteryType.mainCount) return false
        if (mainNumbers.distinct().size != lotteryType.mainCount) return false
        if (mainNumbers.any { it !in 1..lotteryType.mainMax }) return false
        return ISO_DATE_REGEX.matches(drawDate)
    }

    fun isBonusCompatibleWithCurrentFormat(): Boolean {
        if (bonusNumbers.size != lotteryType.bonusCount) return false
        if (bonusNumbers.distinct().size != lotteryType.bonusCount) return false
        return bonusNumbers.all { it in 1..lotteryType.bonusMax }
    }

    fun isHistoricallyValid(): Boolean {
        if (!ISO_DATE_REGEX.matches(drawDate)) return false
        if (mainNumbers.size != lotteryType.mainCount) return false
        if (mainNumbers.distinct().size != lotteryType.mainCount) return false
        return when (lotteryType) {
            LotteryType.EUROMILLIONS -> {
                mainNumbers.all { it in 1..50 } &&
                    bonusNumbers.size == 2 &&
                    bonusNumbers.distinct().size == 2 &&
                    bonusNumbers.all { it in 1..12 }
            }
            LotteryType.SWISS_LOTTO -> {
                // Historical Swiss Lotto used 1..40 (1970-1979), 1..42 (1979-1985, 2013+), 1..45 (1986-2013)
                // and complementary numbers were omitted from 2013-01-12 onwards in the provided archive.
                mainNumbers.all { it in 1..45 } &&
                    bonusNumbers.size <= 1 &&
                    bonusNumbers.all { it in 1..45 }
            }
        }
    }

    fun isCurrentFormatEra(): Boolean = when (lotteryType) {
        LotteryType.EUROMILLIONS -> drawDate >= "2016-09-27" && isFormatValid()
        LotteryType.SWISS_LOTTO -> drawDate >= "2013-01-12" && isMainFormatValid()
    }

    companion object {
        private val ISO_DATE_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
    }
}

enum class IssueSeverity { INFO, WARNING, ERROR }

data class ValidationIssue(
    val severity: IssueSeverity,
    val title: String,
    val detail: String,
)

data class DataQualityReport(
    val lotteryType: LotteryType,
    val targetCount: Int = 100,
    val verifiedCount: Int,
    val duplicateCount: Int,
    val conflictCount: Int,
    val missingScheduleCount: Int,
    val invalidCount: Int,
    val earliestDate: String?,
    val latestDate: String?,
    val lastResearchMillis: Long?,
    val sourceSummary: String,
    val issues: List<ValidationIssue>,
    val archiveCount: Int = verifiedCount,
    val historicalFormatCount: Int = 0,
    val missingBonusCount: Int = 0,
) {
    val completenessRatio: Float
        get() = (verifiedCount.toFloat() / targetCount.toFloat()).coerceIn(0f, 1f)

    val statusLabel: String
        get() = when {
            verifiedCount == 0 -> "Keine Daten"
            conflictCount > 0 -> "Konflikte"
            verifiedCount >= targetCount -> "Vollständig"
            else -> "Teilbestand ($verifiedCount/$targetCount)"
        }
}

data class NumberStat(
    val number: Int,
    val count: Int,
    val expectedCount: Double,
    val relativeFrequency: Double,
    val currentGap: Int, // draws since last seen (0 = latest draw)
    val averageGap: Double,
    val zScore: Double,
)

data class PairStat(
    val first: Int,
    val second: Int,
    val count: Int,
    val expectedCount: Double,
    val lift: Double,
)

data class RangeBucket(
    val label: String,
    val count: Int,
    val expectedCount: Double,
    val share: Float,
)

data class StatisticalReport(
    val lotteryType: LotteryType,
    val drawCount: Int,
    val mainStats: List<NumberStat>,
    val bonusStats: List<NumberStat>,
    val hottestMain: List<NumberStat>,
    val coldestMain: List<NumberStat>,
    val longestOverdueMain: List<NumberStat>,
    val hottestBonus: List<NumberStat>,
    val coldestBonus: List<NumberStat>,
    val evenCount: Int,
    val oddCount: Int,
    val lowCount: Int,
    val highCount: Int,
    val averageSum: Double,
    val minSum: Int,
    val maxSum: Int,
    val topPairs: List<PairStat>,
    val consecutivePairDrawRate: Double,
    val consecutivePairCount: Int,
    val avgCarryoverBetweenDraws: Double,
    val maxCarryover: Int,
    val rangeBuckets: List<RangeBucket>,
    val mainChiSquare: Double,
    val mainChiSquareDf: Int,
    val mainUniformPValue: Double,
    val bonusChiSquare: Double,
    val bonusChiSquareDf: Int,
    val bonusUniformPValue: Double,
    val anomalies: List<String>,
    val bonusDrawCount: Int = drawCount,
    val bonusDataAvailable: Boolean = true,
)

data class ModelMetric(
    val kind: ModelKind,
    val evaluatedDraws: Int,
    val avgMainHits: Double,
    val avgBonusHits: Double,
    val randomBaselineMain: Double,
    val randomBaselineBonus: Double,
    val deltaMainVsRandom: Double,
    val deltaBonusVsRandom: Double,
    val zScoreVsRandom: Double,
    val pValueVsRandom: Double,
    val hitTwoPlusRate: Double,
    val isStatisticallyBetter: Boolean,
    val verdict: String,
)

data class BacktestReport(
    val lotteryType: LotteryType,
    val modelVersion: String,
    val trainingWindow: Int,
    val evaluatedDraws: Int,
    val computedAtMillis: Long,
    val metrics: List<ModelMetric>,
    val bestModelKind: ModelKind,
    val hasProvenAdvantage: Boolean,
    val summaryStatement: String,
)

data class SuggestedTicket(
    val index: Int,
    val mainNumbers: List<Int>,
    val bonusNumbers: List<Int>,
    val modelKind: ModelKind,
    val rationale: String,
    val evenOddLabel: String,
    val lowHighLabel: String,
    val sumValue: Int,
    val pairScore: Double,
)

enum class SuggestionStatus(val label: String) {
    PENDING("Offen"),
    EVALUATED("Ausgewertet"),
}

data class SuggestionBatch(
    val id: String,
    val lotteryType: LotteryType,
    val modelVersion: String,
    val basedOnDrawCount: Int,
    val createdAtMillis: Long,
    val targetNote: String,
    val status: SuggestionStatus,
    val tickets: List<SuggestedTicket>,
    val evaluatedDrawDate: String? = null,
    val evaluatedMainNumbers: List<Int>? = null,
    val evaluatedBonusNumbers: List<Int>? = null,
    val bestMainHits: Int? = null,
    val bestBonusHits: Int? = null,
    val avgMainHits: Double? = null,
    val avgBonusHits: Double? = null,
    val calibrationNote: String? = null,
)

data class ModelRunLog(
    val id: String,
    val lotteryType: LotteryType,
    val modelVersion: String,
    val drawCount: Int,
    val evaluatedDraws: Int,
    val bestModelName: String,
    val bestAvgMainHits: Double,
    val randomAvgMainHits: Double,
    val deltaVsRandom: Double,
    val pValue: Double,
    val hasProvenAdvantage: Boolean,
    val createdAtMillis: Long,
    val notes: String,
)

data class LearningLogEntry(
    val id: String,
    val lotteryType: LotteryType,
    val category: String,
    val title: String,
    val detail: String,
    val createdAtMillis: Long,
)

data class ResearchOutcome(
    val lotteryType: LotteryType,
    val fetchedDraws: List<DrawRecord>,
    val sourceName: String,
    val sourceUrl: String,
    val timestampMillis: Long,
    val message: String,
    val succeeded: Boolean,
)

data class IntelligenceBriefing(
    val lotteryType: LotteryType,
    val generatedAtMillis: Long,
    val engineLabel: String,
    val headline: String,
    val observationSummary: String,
    val bonusSummary: String,
    val backtestVerdict: String,
    val methodologicalWarning: String,
    val dataQualityNote: String,
    val cloudAiNotice: String?,
)
