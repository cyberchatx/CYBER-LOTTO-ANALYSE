package com.example.data.repository

import android.content.Context
import com.example.data.export.DataSerializer
import com.example.data.export.ImportResult
import com.example.data.local.DrawEntity
import com.example.data.local.LearningLogEntity
import com.example.data.local.LottoDao
import com.example.data.local.ModelRunEntity
import com.example.data.local.SuggestionBatchEntity
import com.example.data.remote.OfficialDrawFetcher
import com.example.domain.model.BacktestReport
import com.example.domain.model.DrawRecord
import com.example.domain.model.LearningLogEntry
import com.example.domain.model.LotteryType
import com.example.domain.model.ModelRunLog
import com.example.domain.model.ResearchOutcome
import com.example.domain.model.SuggestedTicket
import com.example.domain.model.SuggestionBatch
import com.example.domain.model.SuggestionStatus
import com.example.domain.stats.WalkForwardBacktester
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

class LottoRepository(
    private val dao: LottoDao,
    private val fetcher: OfficialDrawFetcher = OfficialDrawFetcher(),
) {

    val allDraws: Flow<List<DrawRecord>> = dao.observeAllDraws().map { list ->
        list.mapNotNull { it.toDomain() }
    }

    val allSuggestionBatches: Flow<List<SuggestionBatch>> = dao.observeAllSuggestionBatches().map { list ->
        list.mapNotNull { it.toDomain() }
    }

    val allModelRuns: Flow<List<ModelRunLog>> = dao.observeAllModelRuns().map { list ->
        list.mapNotNull { it.toDomain() }
    }

    val allLearningLogs: Flow<List<LearningLogEntry>> = dao.observeAllLearningLogs().map { list ->
        list.mapNotNull { it.toDomain() }
    }

    suspend fun researchAndStore(lotteryType: LotteryType): ResearchOutcome {
        val outcome = fetcher.fetchLatestDraws(lotteryType)
        if (outcome.fetchedDraws.isNotEmpty()) {
            val entities = outcome.fetchedDraws.filter { it.isFormatValid() }.map { it.toEntity() }
            dao.upsertDraws(entities)
            dao.insertLearningLog(
                LearningLogEntity(
                    id = UUID.randomUUID().toString(),
                    lotteryType = lotteryType.name,
                    category = "RECHERCHE",
                    title = "${entities.size} Ziehungen geprüft & gespeichert",
                    detail = "Quelle: ${outcome.sourceName} (${outcome.sourceUrl}). ${outcome.message}",
                    createdAtMillis = outcome.timestampMillis,
                )
            )
            // Automatically check if any pending suggestion batch matches a newly fetched draw!
            evaluatePendingBatchesAgainstLatest(lotteryType)
        } else {
            dao.insertLearningLog(
                LearningLogEntity(
                    id = UUID.randomUUID().toString(),
                    lotteryType = lotteryType.name,
                    category = "RECHERCHE",
                    title = "Online-Abruf ohne neue Treffer",
                    detail = outcome.message,
                    createdAtMillis = outcome.timestampMillis,
                )
            )
        }
        return outcome
    }

    suspend fun addManualDraw(draw: DrawRecord): Result<Unit> {
        if (!draw.isFormatValid()) {
            return Result.failure(IllegalArgumentException("Ungültiges Format für ${draw.lotteryType.formatLabel}."))
        }
        dao.upsertDraw(draw.toEntity())
        dao.insertLearningLog(
            LearningLogEntity(
                id = UUID.randomUUID().toString(),
                lotteryType = draw.lotteryType.name,
                category = "EINGABE",
                title = "Offizielle Ziehung ${draw.drawDate} erfasst",
                detail = "Zahlen: ${draw.mainNumbers.joinToString(", ")} | ${draw.lotteryType.bonusLabel}: ${draw.bonusNumbers.joinToString(", ")} · Quelle: ${draw.sourceName}",
                createdAtMillis = System.currentTimeMillis(),
            )
        )
        evaluatePendingBatchesAgainstLatest(draw.lotteryType)
        return Result.success(Unit)
    }

    /**
     * Loads the user-supplied historical JSON archives bundled in app/src/main/assets/
     * once per lottery when the Room table for that lottery is still empty.
     * Never overwrites newer live-fetched or manually entered draws.
     */
    suspend fun seedBundledAssetsIfNeeded(context: Context): Map<LotteryType, ImportResult> =
        withContext(Dispatchers.IO) {
            val seeded = mutableMapOf<LotteryType, ImportResult>()
            val assetSpecs = listOf(
                Triple(
                    LotteryType.EUROMILLIONS,
                    "euromillions_history.json",
                    "Benutzerarchiv EuroMillions (multipasko.co.uk)",
                ),
                Triple(
                    LotteryType.SWISS_LOTTO,
                    "swisslotto_history.json",
                    "Benutzerarchiv Swiss Lotto (FHNW GitLab)",
                ),
            )
            assetSpecs.forEach { (type, assetFile, sourceLabel) ->
                if (dao.countDrawsForLottery(type.name) > 0) return@forEach
                val rawJson = runCatching {
                    context.assets.open(assetFile).bufferedReader(Charsets.UTF_8).use { it.readText() }
                }.getOrNull() ?: return@forEach

                val result = DataSerializer.importDraws(
                    rawText = rawJson,
                    defaultLottery = type,
                    sourceName = sourceLabel,
                    allowHistorical = true,
                )
                if (result.validDraws.isNotEmpty()) {
                    dao.upsertDraws(result.validDraws.map { it.toEntity() })
                    val earliest = result.validDraws.minOfOrNull { it.drawDate } ?: "–"
                    val latest = result.validDraws.maxOfOrNull { it.drawDate } ?: "–"
                    val rejectedNote = if (result.metadataRejectedCount > 0) {
                        " · ${result.metadataRejectedCount} abgelehnte Quellzeilen laut Metadaten."
                    } else {
                        ""
                    }
                    val eraNote = when (type) {
                        LotteryType.EUROMILLIONS -> " Sterne 1–9 (bis 2011), 1–11 (bis 2016), 1–12 (ab 2016-09-27)."
                        LotteryType.SWISS_LOTTO -> " Historische Bereiche 1–40/42/45; ab 2013-01-12 fehlen Glückszahlen (1–6) im Archiv."
                    }
                    dao.insertLearningLog(
                        LearningLogEntity(
                            id = UUID.randomUUID().toString(),
                            lotteryType = type.name,
                            category = "ARCHIV",
                            title = "${result.validDraws.size} Archiv-Ziehungen geladen ($earliest – $latest)",
                            detail = "Quelle: ${result.sourceUrl ?: sourceLabel}.$rejectedNote$eraNote",
                            createdAtMillis = System.currentTimeMillis(),
                        )
                    )
                    seeded[type] = result
                }
            }
            seeded
        }

    suspend fun importFromText(rawText: String, defaultLottery: LotteryType): ImportResult {
        val result = DataSerializer.importDraws(rawText, defaultLottery, allowHistorical = true)
        if (result.validDraws.isNotEmpty()) {
            dao.upsertDraws(result.validDraws.map { it.toEntity() })
            dao.insertLearningLog(
                LearningLogEntity(
                    id = UUID.randomUUID().toString(),
                    lotteryType = defaultLottery.name,
                    category = "IMPORT",
                    title = "${result.validDraws.size} Ziehungen importiert",
                    detail = result.summary,
                    createdAtMillis = System.currentTimeMillis(),
                )
            )
            LotteryType.entries.forEach { evaluatePendingBatchesAgainstLatest(it) }
        }
        return result
    }

    suspend fun deleteDraw(id: String) {
        dao.deleteDrawById(id)
    }

    suspend fun saveSuggestionBatch(
        lotteryType: LotteryType,
        tickets: List<SuggestedTicket>,
        basedOnDrawCount: Int,
        modelVersion: String = WalkForwardBacktester.CURRENT_MODEL_VERSION,
    ): SuggestionBatch {
        val now = System.currentTimeMillis()
        val id = "BATCH_${lotteryType.name}_$now"
        val batch = SuggestionBatch(
            id = id,
            lotteryType = lotteryType,
            modelVersion = modelVersion,
            basedOnDrawCount = basedOnDrawCount,
            createdAtMillis = now,
            targetNote = "Nächste offizielle ${lotteryType.displayName}-Ziehung (statistischer Vorschlag, keine Gewinnprognose)",
            status = SuggestionStatus.PENDING,
            tickets = tickets,
        )
        dao.upsertSuggestionBatch(batch.toEntity())
        dao.insertLearningLog(
            LearningLogEntity(
                id = UUID.randomUUID().toString(),
                lotteryType = lotteryType.name,
                category = "TIPPS",
                title = "5 Vorschläge gespeichert ($modelVersion)",
                detail = "Datenbasis: $basedOnDrawCount verifizierte Ziehungen. Status: Offen zur Auswertung nach nächster Ziehung.",
                createdAtMillis = now,
            )
        )
        return batch
    }

    suspend fun deleteSuggestionBatch(id: String) {
        dao.deleteSuggestionBatchById(id)
    }

    suspend fun evaluateBatchAgainstDraw(batchId: String, draw: DrawRecord): Result<SuggestionBatch> {
        val pending = dao.getPendingBatches(draw.lotteryType.name)
        val entity = pending.firstOrNull { it.id == batchId }
            ?: return Result.failure(IllegalStateException("Vorschlags-Paket nicht gefunden oder bereits ausgewertet."))
        val batch = entity.toDomain()
            ?: return Result.failure(IllegalStateException("Fehler beim Lesen der gespeicherten Kombinationen."))
        val evaluated = performEvaluation(batch, draw)
        dao.upsertSuggestionBatch(evaluated.toEntity())
        dao.insertLearningLog(
            LearningLogEntity(
                id = UUID.randomUUID().toString(),
                lotteryType = draw.lotteryType.name,
                category = "LERNZYKLUS",
                title = "Auswertung ggü. Ziehung ${draw.drawDate}",
                detail = evaluated.calibrationNote.orEmpty(),
                createdAtMillis = System.currentTimeMillis(),
            )
        )
        return Result.success(evaluated)
    }

    suspend fun evaluatePendingBatchesAgainstLatest(lotteryType: LotteryType): Int {
        val draws = dao.getDrawsForLottery(lotteryType.name).mapNotNull { it.toDomain() }
        if (draws.isEmpty()) return 0
        val pending = dao.getPendingBatches(lotteryType.name).mapNotNull { it.toDomain() }
        var evaluatedCount = 0

        pending.forEach { batch ->
            // Find earliest draw recorded AFTER this batch was created, or newest draw if fetched after creation
            val candidateDraw = draws
                .filter { it.fetchedAtMillis > batch.createdAtMillis }
                .minByOrNull { it.drawDate }
            if (candidateDraw != null) {
                val updated = performEvaluation(batch, candidateDraw)
                dao.upsertSuggestionBatch(updated.toEntity())
                dao.insertLearningLog(
                    LearningLogEntity(
                        id = UUID.randomUUID().toString(),
                        lotteryType = lotteryType.name,
                        category = "LERNZYKLUS",
                        title = "Automatische Auswertung (${candidateDraw.drawDate})",
                        detail = updated.calibrationNote.orEmpty(),
                        createdAtMillis = System.currentTimeMillis(),
                    )
                )
                evaluatedCount++
            }
        }
        return evaluatedCount
    }

    private fun performEvaluation(batch: SuggestionBatch, draw: DrawRecord): SuggestionBatch {
        val actualMain = draw.mainNumbers.toSet()
        val actualBonus = draw.bonusNumbers.toSet()
        val mainHitsList = batch.tickets.map { t -> t.mainNumbers.count { it in actualMain } }
        val bonusHitsList = batch.tickets.map { t -> t.bonusNumbers.count { it in actualBonus } }

        val bestMain = mainHitsList.maxOrNull() ?: 0
        val bestBonus = bonusHitsList.maxOrNull() ?: 0
        val avgMain = if (mainHitsList.isNotEmpty()) mainHitsList.average() else 0.0
        val avgBonus = if (bonusHitsList.isNotEmpty()) bonusHitsList.average() else 0.0

        val expMain = batch.lotteryType.expectedMainHitsRandom
        val expBonus = batch.lotteryType.expectedBonusHitsRandom
        val deltaMain = avgMain - expMain
        val deltaBonus = avgBonus - expBonus

        val bonusNote = if (draw.isBonusCompatibleWithCurrentFormat()) {
            String.format(Locale.GERMAN, " · Ø %.2f %s (Δ %+.2f)", avgBonus, batch.lotteryType.bonusLabel, deltaBonus)
        } else {
            " · keine ${batch.lotteryType.bonusLabel} in Ziehung vorhanden"
        }
        val calibrationNote = String.format(
            Locale.GERMAN,
            "Beste Kombi: %d Haupt / %d %s · Ø %.2f Haupt (Δ %+.2f ggü. Zufall %.2f)%s. " +
                "Einzelziehung nicht aussagekräftig — in Walk-Forward-Historie protokollieren.",
            bestMain,
            bestBonus,
            batch.lotteryType.bonusLabel,
            avgMain,
            deltaMain,
            expMain,
            bonusNote,
        )

        return batch.copy(
            status = SuggestionStatus.EVALUATED,
            evaluatedDrawDate = draw.drawDate,
            evaluatedMainNumbers = draw.mainNumbers.sorted(),
            evaluatedBonusNumbers = draw.bonusNumbers.sorted(),
            bestMainHits = bestMain,
            bestBonusHits = bestBonus,
            avgMainHits = avgMain,
            avgBonusHits = avgBonus,
            calibrationNote = calibrationNote,
        )
    }

    suspend fun saveModelRun(report: BacktestReport, drawCount: Int) {
        val best = report.metrics.firstOrNull { it.kind == report.bestModelKind } ?: return
        val run = ModelRunEntity(
            id = "RUN_${report.lotteryType.name}_${report.computedAtMillis}",
            lotteryType = report.lotteryType.name,
            modelVersion = report.modelVersion,
            drawCount = drawCount,
            evaluatedDraws = report.evaluatedDraws,
            bestModelName = best.kind.displayName,
            bestAvgMainHits = best.avgMainHits,
            randomAvgMainHits = best.randomBaselineMain,
            deltaVsRandom = best.deltaMainVsRandom,
            pValue = best.pValueVsRandom,
            hasProvenAdvantage = report.hasProvenAdvantage,
            createdAtMillis = report.computedAtMillis,
            notes = report.summaryStatement,
        )
        dao.insertModelRun(run)
        dao.insertLearningLog(
            LearningLogEntity(
                id = UUID.randomUUID().toString(),
                lotteryType = report.lotteryType.name,
                category = "BACKTEST",
                title = "Walk-Forward-Test (${report.evaluatedDraws} Ziehungen)",
                detail = report.summaryStatement,
                createdAtMillis = report.computedAtMillis,
            )
        )
    }

    // Mapping helpers
    private fun DrawEntity.toDomain(): DrawRecord? {
        val type = LotteryType.entries.firstOrNull { it.name == lotteryType } ?: return null
        val main = mainNumbersCsv.split(',').mapNotNull { it.trim().toIntOrNull() }
        val bonus = bonusNumbersCsv.split(',').mapNotNull { it.trim().toIntOrNull() }
        return DrawRecord(
            id = id,
            lotteryType = type,
            drawDate = drawDate,
            mainNumbers = main,
            bonusNumbers = bonus,
            sourceName = sourceName,
            sourceUrl = sourceUrl,
            fetchedAtMillis = fetchedAtMillis,
            verified = verified,
        )
    }

    private fun DrawRecord.toEntity(): DrawEntity = DrawEntity(
        id = id,
        lotteryType = lotteryType.name,
        drawDate = drawDate,
        mainNumbersCsv = mainNumbers.sorted().joinToString(","),
        bonusNumbersCsv = bonusNumbers.sorted().joinToString(","),
        sourceName = sourceName,
        sourceUrl = sourceUrl,
        fetchedAtMillis = fetchedAtMillis,
        verified = verified,
    )

    private fun SuggestionBatchEntity.toDomain(): SuggestionBatch? {
        val type = LotteryType.entries.firstOrNull { it.name == lotteryType } ?: return null
        val st = SuggestionStatus.entries.firstOrNull { it.name == status } ?: SuggestionStatus.PENDING
        return SuggestionBatch(
            id = id,
            lotteryType = type,
            modelVersion = modelVersion,
            basedOnDrawCount = basedOnDrawCount,
            createdAtMillis = createdAtMillis,
            targetNote = targetNote,
            status = st,
            tickets = DataSerializer.ticketsFromJson(ticketsJson),
            evaluatedDrawDate = evaluatedDrawDate,
            evaluatedMainNumbers = evaluatedMainCsv?.split(',')?.mapNotNull { it.trim().toIntOrNull() },
            evaluatedBonusNumbers = evaluatedBonusCsv?.split(',')?.mapNotNull { it.trim().toIntOrNull() },
            bestMainHits = bestMainHits,
            bestBonusHits = bestBonusHits,
            avgMainHits = avgMainHits,
            avgBonusHits = avgBonusHits,
            calibrationNote = calibrationNote,
        )
    }

    private fun SuggestionBatch.toEntity(): SuggestionBatchEntity = SuggestionBatchEntity(
        id = id,
        lotteryType = lotteryType.name,
        modelVersion = modelVersion,
        basedOnDrawCount = basedOnDrawCount,
        createdAtMillis = createdAtMillis,
        targetNote = targetNote,
        status = status.name,
        ticketsJson = DataSerializer.ticketsToJson(tickets),
        evaluatedDrawDate = evaluatedDrawDate,
        evaluatedMainCsv = evaluatedMainNumbers?.sorted()?.joinToString(","),
        evaluatedBonusCsv = evaluatedBonusNumbers?.sorted()?.joinToString(","),
        bestMainHits = bestMainHits,
        bestBonusHits = bestBonusHits,
        avgMainHits = avgMainHits,
        avgBonusHits = avgBonusHits,
        calibrationNote = calibrationNote,
    )

    private fun ModelRunEntity.toDomain(): ModelRunLog? {
        val type = LotteryType.entries.firstOrNull { it.name == lotteryType } ?: return null
        return ModelRunLog(
            id = id,
            lotteryType = type,
            modelVersion = modelVersion,
            drawCount = drawCount,
            evaluatedDraws = evaluatedDraws,
            bestModelName = bestModelName,
            bestAvgMainHits = bestAvgMainHits,
            randomAvgMainHits = randomAvgMainHits,
            deltaVsRandom = deltaVsRandom,
            pValue = pValue,
            hasProvenAdvantage = hasProvenAdvantage,
            createdAtMillis = createdAtMillis,
            notes = notes,
        )
    }

    private fun LearningLogEntity.toDomain(): LearningLogEntry? {
        val type = LotteryType.entries.firstOrNull { it.name == lotteryType } ?: return null
        return LearningLogEntry(
            id = id,
            lotteryType = type,
            category = category,
            title = title,
            detail = detail,
            createdAtMillis = createdAtMillis,
        )
    }
}
