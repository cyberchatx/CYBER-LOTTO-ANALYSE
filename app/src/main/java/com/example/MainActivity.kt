package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.AddManualDrawDialog
import com.example.ui.components.ImportDrawsDialog
import com.example.ui.screens.AnalysisScreen
import com.example.ui.screens.BacktestScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.SuggestionsScreen
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CyberLottoTheme
import com.example.ui.theme.EuroBlue
import com.example.ui.theme.EuroBlueContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.CyberLottoViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            CyberLottoTheme {
                val vm: CyberLottoViewModel = viewModel(
                    factory = CyberLottoViewModel.provideFactory(application),
                )
                CyberLottoApp(viewModel = vm)
            }
        }
    }
}

private data class NavEntry(
    val tab: AppTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val NAV_ENTRIES = listOf(
    NavEntry(AppTab.OVERVIEW, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    NavEntry(AppTab.ANALYSIS, Icons.Rounded.Analytics, Icons.Outlined.Analytics),
    NavEntry(AppTab.SUGGESTIONS, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavEntry(AppTab.MODELS, Icons.Rounded.Science, Icons.Outlined.Science),
    NavEntry(AppTab.MEMORY, Icons.Rounded.Storage, Icons.Outlined.Storage),
)

@Composable
fun CyberLottoApp(viewModel: CyberLottoViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Return to Overview tab on system back from secondary tabs
    BackHandler(enabled = state.activeTab != AppTab.OVERVIEW) {
        viewModel.selectTab(AppTab.OVERVIEW)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = CarbonSurface,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        NAV_ENTRIES.forEach { entry ->
                            val selected = state.activeTab == entry.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(entry.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) entry.selectedIcon else entry.unselectedIcon,
                                        contentDescription = entry.tab.label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = entry.tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EuroBlue,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = EuroBlueContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted,
                                ),
                                modifier = Modifier.testTag("nav_${entry.tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = CarbonSurface,
                    ) {
                        NAV_ENTRIES.forEach { entry ->
                            val selected = state.activeTab == entry.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(entry.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) entry.selectedIcon else entry.unselectedIcon,
                                        contentDescription = entry.tab.label,
                                    )
                                },
                                label = {
                                    Text(entry.tab.label, style = MaterialTheme.typography.labelSmall)
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EuroBlue,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = EuroBlueContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted,
                                ),
                                modifier = Modifier.testTag("rail_${entry.tab.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Crossfade(
                        targetState = state.activeTab,
                        animationSpec = tween(durationMillis = 220),
                        label = "tab_crossfade",
                        modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                    ) { tab ->
                        when (tab) {
                            AppTab.OVERVIEW -> OverviewScreen(
                                state = state,
                                onSelectLottery = viewModel::selectLottery,
                                onResearchAll = viewModel::researchBothLotteries,
                                onOpenManualAdd = { viewModel.setManualDrawDialogVisible(true) },
                                onOpenImport = { viewModel.setImportDialogVisible(true) },
                                onNavigateTab = viewModel::selectTab,
                                onDismissBanner = viewModel::dismissBanner,
                            )
                            AppTab.ANALYSIS -> AnalysisScreen(
                                state = state,
                                onSelectLottery = viewModel::selectLottery,
                                onResearch = viewModel::researchActiveLottery,
                                onOpenImport = { viewModel.setImportDialogVisible(true) },
                            )
                            AppTab.SUGGESTIONS -> SuggestionsScreen(
                                state = state,
                                onSelectLottery = viewModel::selectLottery,
                                onGenerate = viewModel::generateNewSuggestions,
                                onSaveBatch = viewModel::saveDraftSuggestions,
                                onEvaluatePending = viewModel::evaluatePendingBatches,
                                onDismissBanner = viewModel::dismissBanner,
                            )
                            AppTab.MODELS -> BacktestScreen(
                                state = state,
                                onSelectLottery = viewModel::selectLottery,
                                onRunBacktest = viewModel::runWalkForwardBacktest,
                                onDismissBanner = viewModel::dismissBanner,
                            )
                            AppTab.MEMORY -> MemoryScreen(
                                state = state,
                                onOpenManualAdd = { viewModel.setManualDrawDialogVisible(true) },
                                onOpenImport = { viewModel.setImportDialogVisible(true) },
                                onExportJson = { viewModel.shareExportJson(context) },
                                onExportCsv = { viewModel.shareExportCsv(context) },
                                onDeleteDraw = viewModel::deleteDraw,
                                onDeleteBatch = viewModel::deleteBatch,
                            )
                        }
                    }
                }
            }
        }

        if (state.showManualDrawDialog) {
            AddManualDrawDialog(
                initialLottery = state.activeLottery,
                onDismiss = { viewModel.setManualDrawDialogVisible(false) },
                onSave = viewModel::addManualDraw,
            )
        }

        if (state.showImportDialog) {
            ImportDrawsDialog(
                initialLottery = state.activeLottery,
                onDismiss = { viewModel.setImportDialogVisible(false) },
                onImport = viewModel::importDrawsText,
            )
        }
    }
}
