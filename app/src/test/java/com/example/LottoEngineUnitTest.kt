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
}
