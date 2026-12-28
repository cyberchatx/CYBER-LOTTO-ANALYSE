package com.example.domain.stats

import com.example.domain.model.BacktestReport
import com.example.domain.model.DataQualityReport
import com.example.domain.model.IntelligenceBriefing
import com.example.domain.model.LotteryType
import com.example.domain.model.StatisticalReport
import java.util.Locale

interface IntelligenceBriefingProvider {
    fun buildBriefing(
        lotteryType: LotteryType,
        stats: StatisticalReport?,
        quality: DataQualityReport,
        backtest: BacktestReport?,
    ): IntelligenceBriefing
}

class LocalStatisticalBriefingProvider : IntelligenceBriefingProvider {

    override fun buildBriefing(
        lotteryType: LotteryType,
        stats: StatisticalReport?,
        quality: DataQualityReport,
        backtest: BacktestReport?,
    ): IntelligenceBriefing {
        val now = System.currentTimeMillis()
        val cloudNotice = "Cloud-KI (Firebase AI Logic) derzeit inaktiv: Die Backend-Bereitstellung meldete " +
            "fehlende Berechtigungen im Projekt. Alle Kennzahlen, Tests und Berichte unten werden " +
            "deterministisch und vollständig lokal aus den verifizierten Ziehungsdaten berechnet."

        if (stats == null || quality.verifiedCount == 0) {
            return IntelligenceBriefing(
                lotteryType = lotteryType,
                generatedAtMillis = now,
                engineLabel = "Deterministische Analyse-Engine (Lokal)",
                headline = "Warte auf verifizierte ${lotteryType.displayName}-Daten",
                observationSummary = "Es liegen noch keine geprüften historischen Ziehungen vor. " +
                    "Starte die Live-Recherche oder importiere offizielle CSV-/JSON-Daten.",
                bonusSummary = "Für ${lotteryType.bonusPluralLabel} (1–${lotteryType.bonusMax}) " +
                    "wurde noch keine Stichprobe ausgewertet.",
                backtestVerdict = "Walk-Forward-Backtesting startet automatisch ab mindestens 8 verifizierten Ziehungen.",
                methodologicalWarning = "Ohne reale, verifizierte Datenbasis erzeugt das System keinerlei " +
                    "Zahlenvorschläge und erfindet niemals fehlende Ziehungen.",
                dataQualityNote = "Bestand: 0 / 100 verifizierte Ziehungen.",
                cloudAiNotice = cloudNotice,
            )
        }

        val hotList = stats.hottestMain.take(4).joinToString(", ") { "${it.number} (${it.count}×)" }
        val coldList = stats.coldestMain.take(4).joinToString(", ") { "${it.number} (${it.count}×)" }
        val topPair = stats.topPairs.firstOrNull()?.let {
            "Paar ${it.first} & ${it.second} (${it.count}× gemeinsam, Lift ${fmt(it.lift)})"
        } ?: "noch kein dominantes Paar"

        val uniformityText = if (stats.mainUniformPValue < 0.05) {
            "Der Chi²-Anpassungstest zeigt eine Abweichung von der Gleichverteilung (p=${fmtP(stats.mainUniformPValue)}). " +
                "Das ist bei endlichen Stichproben dennoch häufig zufallsbedingt."
        } else {
            "Der Chi²-Test (χ²=${fmt(stats.mainChiSquare)}, p=${fmtP(stats.mainUniformPValue)}) ist unauffällig: " +
                "die beobachteten Häufigkeiten sind mit einer fairen Zufallsziehung vereinbar."
        }

        val hotBonus = stats.hottestBonus.take(2).joinToString(", ") { "${it.number} (${it.count}×)" }
        val coldBonus = stats.coldestBonus.take(2).joinToString(", ") { "${it.number} (${it.count}×)" }

        val backtestText = if (backtest == null) {
            "Noch zu wenig historische Ziehungen (${stats.drawCount}) für aussagekräftiges Walk-Forward-Backtesting."
        } else {
            backtest.summaryStatement
        }

        val bonusSummaryText = if (stats.bonusDataAvailable) {
            "Getrennte ${lotteryType.bonusLabel}-Analyse (1–${lotteryType.bonusMax}, ${stats.bonusDrawCount} Ziehungen): " +
                "Häufigste: $hotBonus · Seltenste: $coldBonus · Chi² p=${fmtP(stats.bonusUniformPValue)}."
        } else {
            "${lotteryType.bonusLabel}-Analyse (1–${lotteryType.bonusMax}): Im importierten Archivzeitraum fehlen " +
                "aktuelle ${lotteryType.bonusPluralLabel}. Es werden keine fehlenden Werte erfunden."
        }

        val archiveSuffix = if (quality.archiveCount > stats.drawCount) {
            " · Gesamtarchiv: ${quality.archiveCount} Ziehungen"
        } else {
            ""
        }

        return IntelligenceBriefing(
            lotteryType = lotteryType,
            generatedAtMillis = now,
            engineLabel = "Deterministische Analyse-Engine (Lokal)",
            headline = "${lotteryType.displayName}: Auswertung der letzten ${stats.drawCount} Ziehungen",
            observationSummary = "Statistische Beobachtung (keine Vorhersage): " +
                "Am häufigsten gezogen: $hotList. Am seltensten: $coldList. " +
                "Auffälligstes Paar: $topPair. $uniformityText " +
                "Gerade/Ungerade: ${stats.evenCount}/${stats.oddCount}, Ø Summe ${fmt(stats.averageSum)}.",
            bonusSummary = bonusSummaryText,
            backtestVerdict = backtestText,
            methodologicalWarning = "Spielerfehlschluss-Schutz (Gambler’s Fallacy): " +
                "Lange nicht gezogene Zahlen werden nicht automatisch wahrscheinlicher. " +
                "Alle erstellten Kombinationen sind rein statistische Vorschläge, niemals Gewinnprognosen.",
            dataQualityNote = "Qualitätsstatus: ${quality.statusLabel}$archiveSuffix · Zeitraum: " +
                "${quality.earliestDate ?: "–"} bis ${quality.latestDate ?: "–"} · " +
                "Duplikate: ${quality.duplicateCount} · Konflikte: ${quality.conflictCount} · " +
                "Fehlende Termine: ${quality.missingScheduleCount}.",
            cloudAiNotice = cloudNotice,
        )
    }

    private fun fmt(v: Double): String = String.format(Locale.GERMAN, "%.2f", v)
    private fun fmtP(v: Double): String = if (v < 0.001) "< 0,001" else String.format(Locale.GERMAN, "%.3f", v)
}
