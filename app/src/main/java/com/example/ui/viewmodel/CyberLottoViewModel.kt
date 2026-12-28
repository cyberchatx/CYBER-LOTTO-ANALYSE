package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.export.DataSerializer
import com.example.data.local.CyberLottoDatabase
import com.example.data.repository.LottoRepository
import com.example.domain.model.BacktestReport
import com.example.domain.model.DataQualityReport
import com.example.domain.model.DrawRecord
import com.example.domain.model.IntelligenceBriefing
import com.example.domain.model.LearningLogEntry
import com.example.domain.model.LotteryType
import com.example.domain.model.ModelRunLog
import com.example.domain.model.StatisticalReport
import com.example.domain.model.SuggestedTicket
import com.example.domain.model.SuggestionBatch
import com.example.domain.model.SuggestionStatus
import com.example.domain.stats.IntelligenceBriefingProvider
import com.example.domain.stats.LocalStatisticalBriefingProvider
import com.example.domain.stats.StatisticalAnalyzer
import com.example.domain.stats.WalkForwardBacktester
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab(val label: String) {
    OVERVIEW("Übersicht"),
    ANALYSIS("Analyse"),
    SUGGESTIONS("Tipps"),
    MODELS("Modelle"),
    MEMORY("Speicher"),
}

data class ResearchMeta(
    val lastTimestampMillis: Long? = null,
    val sourceSummary: String = "Noch keine Online-Recherche durchgeführt",
    val lastMessage: String? = null,
    val lastSucceeded: Boolean? = null,
)

data class CyberLottoUiState(
    val activeTab: AppTab = AppTab.OVERVIEW,
    val activeLottery: LotteryType = LotteryType.EUROMILLIONS,
    val isResearching: Boolean = false,
    val isBacktesting: Boolean = false,
    val statusBannerMessage: String? = null,
    val statusIsError: Boolean = false,
    val allDraws: List<DrawRecord> = emptyList(),
    val activeDraws: List<DrawRecord> = emptyList(),
    val qualityByLottery: Map<LotteryType, DataQualityReport> = emptyMap(),
    val statsByLottery: Map<LotteryType, StatisticalReport?> = emptyMap(),
    val backtestByLottery: Map<LotteryType, BacktestReport?> = emptyMap(),
    val briefingByLottery: Map<LotteryType, IntelligenceBriefing> = emptyMap(),
    val draftSuggestionsByLottery: Map<LotteryType, List<SuggestedTicket>> = emptyMap(),
    val researchMetaByLottery: Map<LotteryType, ResearchMeta> = emptyMap(),
    val savedBatches: List<SuggestionBatch> = emptyList(),
    val modelRuns: List<ModelRunLog> = emptyList(),
    val learningLogs: List<LearningLogEntry> = emptyList(),
    val showManualDrawDialog: Boolean = false,
    val showImportDialog: Boolean = false,
) {
    val activeQuality: DataQualityReport
        get() = qualityByLottery[activeLottery] ?: StatisticalAnalyzer.auditDataQuality(
            activeLottery, emptyList(), null, activeLottery.officialSource,
        )

    val activeStats: StatisticalReport?
        get() = statsByLottery[activeLottery]

    val activeBacktest: BacktestReport?
        get() = backtestByLottery[activeLottery]

    val activeBriefing: IntelligenceBriefing?
        get() = briefingByLottery[activeLottery]

    val activeDraftTickets: List<SuggestedTicket>
        get() = draftSuggestionsByLottery[activeLottery].orEmpty()

    val activeResearchMeta: ResearchMeta
        get() = researchMetaByLottery[activeLottery] ?: ResearchMeta()

    val activePendingBatchCount: Int
        get() = savedBatches.count { it.lotteryType == activeLottery && it.status == SuggestionStatus.PENDING }
}

private data class LocalUiControls(
    val activeTab: AppTab = AppTab.OVERVIEW,
    val activeLottery: LotteryType = LotteryType.EUROMILLIONS,
    val isResearching: Boolean = false,
    val isBacktesting: Boolean = false,
    val statusBannerMessage: String? = null,
    val statusIsError: Boolean = false,
    val researchMetaByLottery: Map<LotteryType, ResearchMeta> = emptyMap(),
    val draftSuggestionsByLottery: Map<LotteryType, List<SuggestedTicket>> = emptyMap(),
    val cachedBacktests: Map<LotteryType, BacktestReport?> = emptyMap(),
    val showManualDrawDialog: Boolean = false,
    val showImportDialog: Boolean = false,
)

class CyberLottoViewModel(
    private val repository: LottoRepository,
    private val briefingProvider: IntelligenceBriefingProvider = LocalStatisticalBriefingProvider(),
    private val appContext: Context? = null,
) : ViewModel() {

    private val controls = MutableStateFlow(LocalUiControls())
    private var initialResearchTriggered = false

    val uiState: StateFlow<CyberLottoUiState> = combine(
        repository.allDraws,
        repository.allSuggestionBatches,
        repository.allModelRuns,
        repository.allLearningLogs,
        controls,
    ) { draws, batches, modelRuns, logs, ctrl ->
        val statsMap = mutableMapOf<LotteryType, StatisticalReport?>()
        val qualityMap = mutableMapOf<LotteryType, DataQualityReport>()
        val backtestMap = mutableMapOf<LotteryType, BacktestReport?>()
        val briefingMap = mutableMapOf<LotteryType, IntelligenceBriefing>()

        LotteryType.entries.forEach { type ->
            val typeDraws = draws.filter { it.lotteryType == type }
            val meta = ctrl.researchMetaByLottery[type] ?: ResearchMeta(
                lastTimestampMillis = typeDraws.maxOfOrNull { it.fetchedAtMillis },
                sourceSummary = typeDraws.firstOrNull()?.sourceName ?: type.officialSource,
            )
            val stats = StatisticalAnalyzer.analyze(type, typeDraws)
            val quality = StatisticalAnalyzer.auditDataQuality(
                lotteryType = type,
                allRecords = draws,
                lastResearchMillis = meta.lastTimestampMillis,
                sourceSummary = meta.sourceSummary,
            )
            val backtest = ctrl.cachedBacktests[type]
            statsMap[type] = stats
            qualityMap[type] = quality
            backtestMap[type] = backtest
            briefingMap[type] = briefingProvider.buildBriefing(type, stats, quality, backtest)
        }

        val activeDraws = draws
            .filter { it.lotteryType == ctrl.activeLottery && it.isMainFormatValid() }
            .sortedByDescending { it.drawDate }

        CyberLottoUiState(
            activeTab = ctrl.activeTab,
            activeLottery = ctrl.activeLottery,
            isResearching = ctrl.isResearching,
            isBacktesting = ctrl.isBacktesting,
            statusBannerMessage = ctrl.statusBannerMessage,
            statusIsError = ctrl.statusIsError,
            allDraws = draws,
            activeDraws = activeDraws,
            qualityByLottery = qualityMap,
            statsByLottery = statsMap,
            backtestByLottery = backtestMap,
            briefingByLottery = briefingMap,
            draftSuggestionsByLottery = ctrl.draftSuggestionsByLottery,
            researchMetaByLottery = ctrl.researchMetaByLottery,
            savedBatches = batches,
            modelRuns = modelRuns,
            learningLogs = logs,
            showManualDrawDialog = ctrl.showManualDrawDialog,
            showImportDialog = ctrl.showImportDialog,
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = CyberLottoUiState(),
    )

    init {
        viewModelScope.launch {
            val seeded = if (appContext != null) {
                repository.seedBundledAssetsIfNeeded(appContext)
            } else {
                emptyMap()
            }
            if (seeded.isNotEmpty()) {
                val emCount = seeded[LotteryType.EUROMILLIONS]?.validDraws?.size ?: 0
                val slCount = seeded[LotteryType.SWISS_LOTTO]?.validDraws?.size ?: 0
                val summary = buildString {
                    append("Archivdaten geladen: ")
                    if (emCount > 0) append("EuroMillions $emCount")
                    if (emCount > 0 && slCount > 0) append(" · ")
                    if (slCount > 0) append("Swiss Lotto $slCount")
                }
                controls.update { prev ->
                    val updatedMeta = prev.researchMetaByLottery.toMutableMap()
                    seeded.forEach { (type, res) ->
                        updatedMeta[type] = ResearchMeta(
                            lastTimestampMillis = System.currentTimeMillis(),
                            sourceSummary = when (type) {
                                LotteryType.EUROMILLIONS -> "Benutzerarchiv (multipasko.co.uk)"
                                LotteryType.SWISS_LOTTO -> "Benutzerarchiv (FHNW GitLab)"
                            },
                            lastMessage = res.summary,
                            lastSucceeded = true,
                        )
                    }
                    prev.copy(
                        researchMetaByLottery = updatedMeta,
                        statusBannerMessage = summary,
                        statusIsError = false,
                    )
                }
            }
            repository.allDraws.collect { draws ->
                if (!initialResearchTriggered) {
                    initialResearchTriggered = true
                    if (draws.isEmpty()) {
                        researchBothLotteries()
                    } else {
                        recomputeAnalytics(draws, persistRuns = false)
                    }
                } else {
                    recomputeAnalytics(draws, persistRuns = false)
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        controls.update { it.copy(activeTab = tab) }
    }

    fun selectLottery(lotteryType: LotteryType) {
        controls.update { it.copy(activeLottery = lotteryType, statusBannerMessage = null) }
    }

    fun dismissBanner() {
        controls.update { it.copy(statusBannerMessage = null, statusIsError = false) }
    }

    fun setManualDrawDialogVisible(visible: Boolean) {
        controls.update { it.copy(showManualDrawDialog = visible) }
    }

    fun setImportDialogVisible(visible: Boolean) {
        controls.update { it.copy(showImportDialog = visible) }
    }

    fun researchBothLotteries() {
        if (controls.value.isResearching) return
        viewModelScope.launch {
            controls.update {
                it.copy(
                    isResearching = true,
                    statusBannerMessage = "Recherchiere offizielle Ziehungen für EuroMillions & Swiss Lotto…",
                    statusIsError = false,
                )
            }
            try {
                val emOutcome = repository.researchAndStore(LotteryType.EUROMILLIONS)
                val slOutcome = repository.researchAndStore(LotteryType.SWISS_LOTTO)

                val metaUpdate = mapOf(
                    LotteryType.EUROMILLIONS to ResearchMeta(
                        lastTimestampMillis = emOutcome.timestampMillis,
                        sourceSummary = emOutcome.sourceName,
                        lastMessage = emOutcome.message,
                        lastSucceeded = emOutcome.succeeded,
                    ),
                    LotteryType.SWISS_LOTTO to ResearchMeta(
                        lastTimestampMillis = slOutcome.timestampMillis,
                        sourceSummary = slOutcome.sourceName,
                        lastMessage = slOutcome.message,
                        lastSucceeded = slOutcome.succeeded,
                    ),
                )
                val combined = buildString {
                    append("EuroMillions: ")
                    append(if (emOutcome.succeeded) "${emOutcome.fetchedDraws.size} verifiziert" else "Abruf nicht möglich")
                    append(" · Swiss Lotto: ")
                    append(if (slOutcome.succeeded) "${slOutcome.fetchedDraws.size} verifiziert" else "Archiv-Import empfohlen")
                }
                controls.update {
                    it.copy(
                        isResearching = false,
                        researchMetaByLottery = metaUpdate,
                        statusBannerMessage = combined,
                        statusIsError = !emOutcome.succeeded && !slOutcome.succeeded,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                controls.update {
                    it.copy(
                        isResearching = false,
                        statusBannerMessage = "Fehler bei der Online-Recherche: ${e.localizedMessage ?: "Unbekannt"}",
                        statusIsError = true,
                    )
                }
            }
        }
    }

    fun researchActiveLottery() {
        if (controls.value.isResearching) return
        val type = controls.value.activeLottery
        viewModelScope.launch {
            controls.update {
                it.copy(
                    isResearching = true,
                    statusBannerMessage = "Suche aktuelle ${type.displayName}-Ziehungen…",
                    statusIsError = false,
                )
            }
            try {
                val outcome = repository.researchAndStore(type)
                controls.update { prev ->
                    val newMeta = prev.researchMetaByLottery.toMutableMap()
                    newMeta[type] = ResearchMeta(
                        lastTimestampMillis = outcome.timestampMillis,
                        sourceSummary = outcome.sourceName,
                        lastMessage = outcome.message,
                        lastSucceeded = outcome.succeeded,
                    )
                    prev.copy(
                        isResearching = false,
                        researchMetaByLottery = newMeta,
                        statusBannerMessage = outcome.message,
                        statusIsError = !outcome.succeeded,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                controls.update {
                    it.copy(
                        isResearching = false,
                        statusBannerMessage = "Recherche fehlgeschlagen: ${e.localizedMessage ?: "Unbekannt"}",
                        statusIsError = true,
                    )
                }
            }
        }
    }

    fun runWalkForwardBacktest() {
        if (controls.value.isBacktesting) return
        val draws = uiState.value.allDraws
        val active = controls.value.activeLottery
        viewModelScope.launch {
            controls.update { it.copy(isBacktesting = true) }
            try {
                val report = withContext(Dispatchers.Default) {
                    WalkForwardBacktester.runBacktest(active, draws)
                }
                if (report == null) {
                    controls.update {
                        it.copy(
                            isBacktesting = false,
                            statusBannerMessage = "Mindestens 8 verifizierte ${active.displayName}-Ziehungen für Walk-Forward-Backtesting nötig.",
                            statusIsError = true,
                        )
                    }
                } else {
                    val count = draws.count { it.lotteryType == active }
                    repository.saveModelRun(report, count)
                    controls.update { prev ->
                        val updated = prev.cachedBacktests.toMutableMap()
                        updated[active] = report
                        prev.copy(
                            isBacktesting = false,
                            cachedBacktests = updated,
                            statusBannerMessage = "Walk-Forward-Backtest gespeichert (${report.evaluatedDraws} Ziehungen ausgewertet).",
                            statusIsError = false,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                controls.update {
                    it.copy(
                        isBacktesting = false,
                        statusBannerMessage = "Backtest-Fehler: ${e.localizedMessage ?: "Unbekannt"}",
                        statusIsError = true,
                    )
                }
            }
        }
    }

    fun generateNewSuggestions() {
        val type = controls.value.activeLottery
        val draws = uiState.value.activeDraws
        val backtest = uiState.value.activeBacktest
        if (draws.isEmpty()) {
            controls.update {
                it.copy(
                    statusBannerMessage = "Erst verifizierte ${type.displayName}-Ziehungen laden oder importieren.",
                    statusIsError = true,
                )
            }
            return
        }
        viewModelScope.launch {
            val tickets = withContext(Dispatchers.Default) {
                WalkForwardBacktester.generateFiveSuggestions(type, draws, backtest)
            }
            controls.update { prev ->
                val map = prev.draftSuggestionsByLottery.toMutableMap()
                map[type] = tickets
                prev.copy(
                    draftSuggestionsByLottery = map,
                    statusBannerMessage = "5 neue statistische Vorschläge für ${type.displayName} erzeugt (keine Gewinnprognose).",
                    statusIsError = false,
                )
            }
        }
    }

    fun saveDraftSuggestions() {
        val type = controls.value.activeLottery
        val tickets = uiState.value.activeDraftTickets
        val drawCount = uiState.value.activeDraws.size
        if (tickets.isEmpty()) {
            controls.update {
                it.copy(statusBannerMessage = "Erzeuge zuerst 5 Zahlenkombinationen.", statusIsError = true)
            }
            return
        }
        viewModelScope.launch {
            repository.saveSuggestionBatch(type, tickets, drawCount)
            controls.update {
                it.copy(
                    statusBannerMessage = "5 Kombinationen im Langzeitgedächtnis gespeichert (Status: Offen).",
                    statusIsError = false,
                )
            }
        }
    }

    fun evaluatePendingBatches() {
        val type = controls.value.activeLottery
        viewModelScope.launch {
            val latest = uiState.value.activeDraws.firstOrNull()
            if (latest == null) {
                controls.update {
                    it.copy(statusBannerMessage = "Keine Ziehung zum Abgleich vorhanden.", statusIsError = true)
                }
                return@launch
            }
            val pending = uiState.value.savedBatches.filter {
                it.lotteryType == type && it.status == SuggestionStatus.PENDING
            }
            if (pending.isEmpty()) {
                controls.update {
                    it.copy(statusBannerMessage = "Keine offenen Tipp-Pakete für ${type.displayName}.", statusIsError = false)
                }
                return@launch
            }
            var count = 0
            pending.forEach { batch ->
                val res = repository.evaluateBatchAgainstDraw(batch.id, latest)
                if (res.isSuccess) count++
            }
            controls.update {
                it.copy(
                    statusBannerMessage = "$count Tipp-Paket(e) gegen Ziehung ${latest.drawDate} ausgewertet und protokolliert.",
                    statusIsError = false,
                )
            }
        }
    }

    fun addManualDraw(
        lotteryType: LotteryType,
        dateIso: String,
        mainCsv: String,
        bonusCsv: String,
        sourceName: String,
    ) {
        val main = mainCsv.split(",", " ", "-", ";").mapNotNull { it.trim().toIntOrNull() }.sorted()
        val bonus = bonusCsv.split(",", " ", "-", ";").mapNotNull { it.trim().toIntOrNull() }.sorted()
        val record = DrawRecord(
            id = "${if (lotteryType == LotteryType.EUROMILLIONS) "EM" else "SL"}_${dateIso.trim()}",
            lotteryType = lotteryType,
            drawDate = dateIso.trim(),
            mainNumbers = main,
            bonusNumbers = bonus,
            sourceName = sourceName.trim().ifBlank { lotteryType.officialSource },
            sourceUrl = lotteryType.officialUrl,
            fetchedAtMillis = System.currentTimeMillis(),
            verified = true,
        )
        viewModelScope.launch {
            val res = repository.addManualDraw(record)
            if (res.isSuccess) {
                controls.update {
                    it.copy(
                        showManualDrawDialog = false,
                        statusBannerMessage = "Ziehung ${record.drawDate} verifiziert & gespeichert.",
                        statusIsError = false,
                    )
                }
            } else {
                controls.update {
                    it.copy(
                        statusBannerMessage = res.exceptionOrNull()?.message ?: "Ungültige Eingabe.",
                        statusIsError = true,
                    )
                }
            }
        }
    }

    fun importDrawsText(rawText: String, targetLottery: LotteryType) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                repository.importFromText(rawText, targetLottery)
            }
            controls.update {
                it.copy(
                    showImportDialog = false,
                    statusBannerMessage = result.summary,
                    statusIsError = result.validDraws.isEmpty(),
                )
            }
        }
    }

    fun deleteDraw(id: String) {
        viewModelScope.launch {
            repository.deleteDraw(id)
        }
    }

    fun deleteBatch(id: String) {
        viewModelScope.launch {
            repository.deleteSuggestionBatch(id)
        }
    }

    fun shareExportJson(context: Context) {
        val state = uiState.value
        val payload = DataSerializer.exportFullJson(
            draws = state.allDraws,
            batches = state.savedBatches,
            modelRuns = state.modelRuns,
            logs = state.learningLogs,
        )
        shareText(context, "Cyber Lotto AI – JSON Export", payload, "application/json")
    }

    fun shareExportCsv(context: Context) {
        val state = uiState.value
        val csv = DataSerializer.exportDrawsCsv(state.allDraws)
        shareText(context, "Cyber Lotto AI – Ziehungen CSV", csv, "text/csv")
    }

    private fun shareText(context: Context, title: String, content: String, mimeType: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, content)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    private suspend fun recomputeAnalytics(draws: List<DrawRecord>, persistRuns: Boolean) {
        val computedBacktests = mutableMapOf<LotteryType, BacktestReport?>()
        val generatedDrafts = mutableMapOf<LotteryType, List<SuggestedTicket>>()
        withContext(Dispatchers.Default) {
            LotteryType.entries.forEach { type ->
                val bt = WalkForwardBacktester.runBacktest(type, draws)
                computedBacktests[type] = bt
                if (controls.value.draftSuggestionsByLottery[type].isNullOrEmpty() && draws.any { it.lotteryType == type }) {
                    generatedDrafts[type] = WalkForwardBacktester.generateFiveSuggestions(type, draws, bt)
                }
            }
        }
        if (persistRuns) {
            computedBacktests.forEach { (type, report) ->
                if (report != null) {
                    repository.saveModelRun(report, draws.count { it.lotteryType == type })
                }
            }
        }
        controls.update { prev ->
            val mergedDrafts = prev.draftSuggestionsByLottery.toMutableMap()
            generatedDrafts.forEach { (k, v) -> if (mergedDrafts[k].isNullOrEmpty()) mergedDrafts[k] = v }
            prev.copy(
                cachedBacktests = computedBacktests,
                draftSuggestionsByLottery = mergedDrafts,
            )
        }
    }

    companion object {
        fun provideFactory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val db = CyberLottoDatabase.getInstance(application)
                    val repo = LottoRepository(db.lottoDao())
                    return CyberLottoViewModel(repo, appContext = application.applicationContext) as T
                }
            }
    }
}
