package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.IssueSeverity
import com.example.domain.model.LotteryType
import com.example.ui.components.BallStyle
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.HeroBannerCard
import com.example.ui.components.LotterySwitch
import com.example.ui.components.LottoBall
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.components.formatTimestamp
import com.example.ui.components.lotteryAccent
import com.example.ui.components.lotteryBrightAccent
import com.example.ui.theme.AlpineMint
import com.example.ui.theme.AlpineMintContainer
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.ErrorCoralContainer
import com.example.ui.theme.EuroBlue
import com.example.ui.theme.StarGold
import com.example.ui.theme.StarGoldContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarnAmber
import com.example.ui.theme.WarnAmberContainer
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.CyberLottoUiState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverviewScreen(
    state: CyberLottoUiState,
    onSelectLottery: (LotteryType) -> Unit,
    onResearchAll: () -> Unit,
    onOpenManualAdd: () -> Unit,
    onOpenImport: () -> Unit,
    onNavigateTab: (AppTab) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lottery = state.activeLottery
    val quality = state.activeQuality
    val stats = state.activeStats
    val backtest = state.activeBacktest
    val briefing = state.activeBriefing
    val latestDraw = state.activeDraws.firstOrNull()
    val accent = lotteryAccent(lottery)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            HeroBannerCard(
                lotteryType = lottery,
                verifiedCount = quality.verifiedCount,
            )
        }

        item {
            LotterySwitch(
                activeLottery = lottery,
                onSelect = onSelectLottery,
            )
        }

        state.statusBannerMessage?.let { msg ->
            item {
                FeedbackBanner(
                    message = msg,
                    isError = state.statusIsError,
                    onDismiss = onDismissBanner,
                )
            }
        }

        // Action Bar: Live Internet Research + Import + Manual
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onResearchAll,
                    enabled = !state.isResearching,
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("research_now_button"),
                ) {
                    if (state.isResearching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = TextPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Suche läuft…", maxLines = 1)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Live-Recherche", maxLines = 1)
                    }
                }
                OutlinedButton(
                    onClick = onOpenImport,
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.85f)
                        .height(48.dp)
                        .testTag("overview_import_button"),
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Import", color = TextPrimary, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenManualAdd,
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("overview_manual_add_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Ziehung erfassen", tint = TextPrimary, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Data Quality & Verification Card (Section 2 & 8F/8H)
        item {
            TelemetryCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Datenqualität & Quellenprüfung",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = quality.sourceSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    StatusBadge(
                        label = quality.statusLabel,
                        color = when {
                            quality.conflictCount > 0 -> ErrorCoral
                            quality.verifiedCount >= 100 -> AlpineMint
                            quality.verifiedCount > 0 -> WarnAmber
                            else -> TextMuted
                        },
                        containerColor = when {
                            quality.conflictCount > 0 -> ErrorCoralContainer
                            quality.verifiedCount >= 100 -> AlpineMintContainer
                            quality.verifiedCount > 0 -> WarnAmberContainer
                            else -> ElevatedCard
                        },
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { quality.completenessRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (quality.verifiedCount >= 100) AlpineMint else accent,
                    trackColor = ElevatedCard,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    QualityMetricPill("Verifiziert", "${quality.verifiedCount}/100")
                    QualityMetricPill("Duplikate", "${quality.duplicateCount}")
                    QualityMetricPill("Konflikte", "${quality.conflictCount}")
                    QualityMetricPill("Fehlend", "${quality.missingScheduleCount}")
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Archiv: ${quality.archiveCount} Ziehungen · Letzte Prüfung: ${formatTimestamp(quality.lastResearchMillis)} · Zeitraum: ${quality.earliestDate ?: "–"} bis ${quality.latestDate ?: "–"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
                quality.issues.take(3).forEach { issue ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (issue.severity == IssueSeverity.ERROR) Icons.Rounded.Warning else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = when (issue.severity) {
                                IssueSeverity.ERROR -> ErrorCoral
                                IssueSeverity.WARNING -> WarnAmber
                                IssueSeverity.INFO -> EuroBlue
                            },
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "${issue.title} – ${issue.detail}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }

        // KPI Telemetry Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KpiMiniCard(
                    label = "Chi² p-Wert",
                    value = stats?.mainUniformPValue?.let { if (it < 0.001) "<0,001" else String.format(Locale.GERMAN, "%.3f", it) } ?: "–",
                    caption = if (stats != null && stats.mainUniformPValue < 0.05) "Auffällig" else "Gleichverteilt",
                    accentColor = if (stats != null && stats.mainUniformPValue < 0.05) WarnAmber else AlpineMint,
                    modifier = Modifier.weight(1f),
                )
                KpiMiniCard(
                    label = "Bestes Modell",
                    value = backtest?.let {
                        val best = it.metrics.firstOrNull { m -> m.kind == it.bestModelKind }
                        if (best != null) String.format(Locale.GERMAN, "%+.2f", best.deltaMainVsRandom) else "–"
                    } ?: "–",
                    caption = if (backtest?.hasProvenAdvantage == true) "Signifikant" else "Kein Vorteil",
                    accentColor = if (backtest?.hasProvenAdvantage == true) AlpineMint else TextSecondary,
                    modifier = Modifier.weight(1f),
                )
                KpiMiniCard(
                    label = "Offene Tipps",
                    value = "${state.activePendingBatchCount}",
                    caption = "Lernprotokoll",
                    accentColor = StarGold,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Latest Verified Draw
        if (latestDraw != null) {
            item {
                SectionHeader(
                    title = "Letzte verifizierte Ziehung",
                    subtitle = "${latestDraw.drawDate} · Quelle: ${latestDraw.sourceName}",
                )
            }
            item {
                TelemetryCard(borderColor = accent.copy(alpha = 0.45f)) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        latestDraw.mainNumbers.forEach { n ->
                            LottoBall(
                                number = n,
                                style = if (lottery == LotteryType.EUROMILLIONS) BallStyle.EURO_MAIN else BallStyle.SWISS_MAIN,
                                size = 40.dp,
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        latestDraw.bonusNumbers.forEach { b ->
                            LottoBall(
                                number = b,
                                style = if (lottery == LotteryType.EUROMILLIONS) BallStyle.EURO_STAR else BallStyle.SWISS_LUCKY,
                                size = 40.dp,
                            )
                        }
                    }
                }
            }
        }

        // Intelligence Briefing Card
        if (briefing != null) {
            item {
                SectionHeader(
                    title = "Analyse-Briefing",
                    subtitle = briefing.engineLabel,
                )
            }
            item {
                TelemetryCard {
                    Text(
                        text = briefing.headline,
                        style = MaterialTheme.typography.titleMedium,
                        color = lotteryBrightAccent(lottery),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = briefing.observationSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = briefing.bonusSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = briefing.backtestVerdict,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    if (briefing.cloudAiNotice != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ElevatedCard,
                            border = BorderStroke(1.dp, BorderSlate),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    tint = TextMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = briefing.cloudAiNotice,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick navigation cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    onClick = { onNavigateTab(AppTab.ANALYSIS) },
                    modifier = Modifier.weight(1f).testTag("goto_analysis_card"),
                    shape = RoundedCornerShape(16.dp),
                    color = ElevatedCard,
                    border = BorderStroke(1.dp, BorderSlate),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Analytics, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                        Text("Detail-Statistik", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("Häufigkeiten, Paare & Chi²", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
                Surface(
                    onClick = { onNavigateTab(AppTab.SUGGESTIONS) },
                    modifier = Modifier.weight(1f).testTag("goto_suggestions_card"),
                    shape = RoundedCornerShape(16.dp),
                    color = ElevatedCard,
                    border = BorderStroke(1.dp, BorderSlate),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = StarGold, modifier = Modifier.size(22.dp))
                        Text("5 Kombinationen", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("Begründete Vorschläge", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
            }
        }

        item {
            DisclaimerBanner()
        }
    }
}

@Composable
private fun QualityMetricPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
    }
}

@Composable
private fun KpiMiniCard(
    label: String,
    value: String,
    caption: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = ElevatedCard,
        border = BorderStroke(1.dp, BorderSlate),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
            Text(text = value, style = MaterialTheme.typography.titleLarge, color = accentColor, maxLines = 1)
            Text(text = caption, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
        }
    }
}
