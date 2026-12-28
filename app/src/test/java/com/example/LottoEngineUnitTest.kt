package com.example

import com.example.data.export.DataSerializer
import com.example.domain.model.DrawRecord
import com.example.domain.model.LotteryType
import com.example.domain.model.ModelKind
import com.example.domain.stats.StatisticalAnalyzer
import com.example.domain.stats.WalkForwardBacktester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
class LottoEngineUnitTest {

    private fun syntheticDraws(type: LotteryType, count: Int): List<DrawRecord> {
        val rng = Random(42L + type.ordinal)
        return (1..count).map { idx ->
            val month = ((idx - 1) % 12) + 1
            val day = ((idx - 1) % 28) + 1
            val date = String.format("2026-%02d-%02d", month, day)
            val main = (1..type.mainMax).shuffled(rng).take(type.mainCount).sorted()
            val bonus = (1..type.bonusMax).shuffled(rng).take(type.bonusCount).sorted()
            DrawRecord(
                id = "${type.name}_$idx",
                lotteryType = type,
                drawDate = date,
                mainNumbers = main,
                bonusNumbers = bonus,
                sourceName = "UnitTest",
                sourceUrl = "https://example.invalid",
                fetchedAtMillis = 1000L + idx,
                verified = true,
            )
        }
    }

    @Test
    fun euroMillionsAnalysisAndQualityAuditWork() {
        val draws = syntheticDraws(LotteryType.EUROMILLIONS, 30)
        val report = StatisticalAnalyzer.analyze(LotteryType.EUROMILLIONS, draws)
        assertNotNull(report)
        report!!
        assertEquals(30, report.drawCount)
        assertEquals(50, report.mainStats.size)
        assertEquals(12, report.bonusStats.size)
        assertEquals(30 * 5, report.evenCount + report.oddCount)
        assertEquals(30 * 5, report.lowCount + report.highCount)
        assertTrue(report.mainUniformPValue in 0.0..1.0)
        assertTrue(report.bonusUniformPValue in 0.0..1.0)

        // Add conflict draw on same date
        val conflict = draws.first().copy(
            id = "conflict_1",
            mainNumbers = listOf(1, 2, 3, 4, 5),
        )
        val quality = StatisticalAnalyzer.auditDataQuality(
            LotteryType.EUROMILLIONS,
            draws + conflict,
            System.currentTimeMillis(),
            "UnitTest",
        )
        assertTrue(quality.conflictCount >= 1)
    }

    @Test
    fun walkForwardBacktestAndFiveTicketGeneratorWorkForBothLotteries() {
        LotteryType.entries.forEach { type ->
            val draws = syntheticDraws(type, 32)
            val bt = WalkForwardBacktester.runBacktest(type, draws)
            assertNotNull(bt)
            bt!!
            assertEquals(ModelKind.entries.size, bt.metrics.size)
            assertTrue(bt.evaluatedDraws > 0)

            val tickets = WalkForwardBacktester.generateFiveSuggestions(type, draws, bt)
            assertEquals(5, tickets.size)
            val uniqueSigs = tickets.map { it.mainNumbers.joinToString("-") }.toSet()
            assertEquals(5, uniqueSigs.size)
            tickets.forEach { t ->
                assertEquals(type.mainCount, t.mainNumbers.size)
                assertEquals(type.bonusCount, t.bonusNumbers.size)
                assertTrue(t.mainNumbers.all { it in 1..type.mainMax })
                assertTrue(t.bonusNumbers.all { it in 1..type.bonusMax })
            }
        }
    }

    @Test
    fun dataSerializerExportsAndImportsValidCsvAndJson() {
        val draws = syntheticDraws(LotteryType.SWISS_LOTTO, 5)
        val csv = DataSerializer.exportDrawsCsv(draws)
        val importedCsv = DataSerializer.importDraws(csv, LotteryType.SWISS_LOTTO)
        assertEquals(5, importedCsv.validDraws.size)

        val json = DataSerializer.exportFullJson(draws, emptyList(), emptyList(), emptyList())
        val importedJson = DataSerializer.importDraws(json, LotteryType.SWISS_LOTTO)
        assertEquals(5, importedJson.validDraws.size)

        val badImport = DataSerializer.importDraws("2026-01-01,1-2-99-4-5-6,1", LotteryType.SWISS_LOTTO)
        assertEquals(0, badImport.validDraws.size)
        assertEquals(1, badImport.rejectedLines)
    }

    @Test
    fun bundledHistoricalDatasetsImportAnalyzeAndBacktestCleanly() {
        val emFile = java.io.File("src/main/assets/euromillions_history.json")
        val slFile = java.io.File("src/main/assets/swisslotto_history.json")
        assertTrue("Missing euromillions_history.json", emFile.exists())
        assertTrue("Missing swisslotto_history.json", slFile.exists())

        val emImport = DataSerializer.importDraws(
            rawText = emFile.readText(Charsets.UTF_8),
            defaultLottery = LotteryType.EUROMILLIONS,
            sourceName = "EuroMillions Testarchiv",
            allowHistorical = true,
        )
        assertEquals(2010, emImport.validDraws.size)
        assertEquals(0, emImport.rejectedLines)

        val emQuality = StatisticalAnalyzer.auditDataQuality(
            LotteryType.EUROMILLIONS,
            emImport.validDraws,
            System.currentTimeMillis(),
            "Testarchiv",
        )
        assertEquals(2010, emQuality.archiveCount)
        assertEquals(100, emQuality.verifiedCount)
        assertEquals(0, emQuality.conflictCount)
        assertEquals(0, emQuality.duplicateCount)

        val emStats = StatisticalAnalyzer.analyze(LotteryType.EUROMILLIONS, emImport.validDraws)
        assertNotNull(emStats)
        assertEquals(100, emStats!!.drawCount)
        assertTrue(emStats.bonusDataAvailable)
        assertEquals(100, emStats.bonusDrawCount)

        val emBt = WalkForwardBacktester.runBacktest(LotteryType.EUROMILLIONS, emImport.validDraws)
        assertNotNull(emBt)
        assertEquals(80, emBt!!.evaluatedDraws)

        val emTickets = WalkForwardBacktester.generateFiveSuggestions(LotteryType.EUROMILLIONS, emImport.validDraws, emBt)
        assertEquals(5, emTickets.size)
        assertEquals(5, emTickets.map { it.mainNumbers.joinToString("-") }.toSet().size)

        val slImport = DataSerializer.importDraws(
            rawText = slFile.readText(Charsets.UTF_8),
            defaultLottery = LotteryType.SWISS_LOTTO,
            sourceName = "Swiss Lotto Testarchiv",
            allowHistorical = true,
        )
        assertEquals(3321, slImport.validDraws.size)
        assertEquals(0, slImport.rejectedLines)
        assertEquals(9, slImport.metadataRejectedCount)

        val slQuality = StatisticalAnalyzer.auditDataQuality(
            LotteryType.SWISS_LOTTO,
            slImport.validDraws,
            System.currentTimeMillis(),
            "Testarchiv",
        )
        assertEquals(3321, slQuality.archiveCount)
        assertEquals(100, slQuality.verifiedCount)
        assertEquals(0, slQuality.conflictCount)
        assertEquals(0, slQuality.duplicateCount)

        val slStats = StatisticalAnalyzer.analyze(LotteryType.SWISS_LOTTO, slImport.validDraws)
        assertNotNull(slStats)
        assertEquals(100, slStats!!.drawCount)
        assertTrue("Swiss Lotto 2013-2016 archive should report missing bonus numbers honestly", !slStats.bonusDataAvailable)
        assertEquals(0, slStats.bonusDrawCount)

        val slBt = WalkForwardBacktester.runBacktest(LotteryType.SWISS_LOTTO, slImport.validDraws)
        assertNotNull(slBt)
        assertEquals(80, slBt!!.evaluatedDraws)
        assertTrue(slBt.summaryStatement.contains("Glückszahlen fehlen"))

        val slTickets = WalkForwardBacktester.generateFiveSuggestions(LotteryType.SWISS_LOTTO, slImport.validDraws, slBt)
        assertEquals(5, slTickets.size)
        assertEquals(5, slTickets.map { it.mainNumbers.joinToString("-") }.toSet().size)
        slTickets.forEach { t ->
            assertEquals(6, t.mainNumbers.size)
            assertTrue(t.mainNumbers.all { it in 1..42 })
            assertEquals(1, t.bonusNumbers.size)
            assertTrue(t.bonusNumbers.all { it in 1..6 })
            assertTrue(t.rationale.contains("gleichverteilt"))
        }
    }
}
