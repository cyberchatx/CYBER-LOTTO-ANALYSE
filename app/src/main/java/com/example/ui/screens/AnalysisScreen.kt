package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.LotteryType
import com.example.ui.components.BallStyle
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.FrequencyDistributionChart
import com.example.ui.components.LotterySwitch
import com.example.ui.components.LottoBall
import com.example.ui.components.SectionHeader
import com.example.ui.components.TelemetryCard
import com.example.ui.components.lotteryAccent
import com.example.ui.components.lotteryBrightAccent
import com.example.ui.theme.AlpineMint
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.EuroBlue
import com.example.ui.theme.StarGold
import com.example.ui.theme.SwissCrimson
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarnAmber
import com.example.ui.viewmodel.CyberLottoUiState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalysisScreen(
    state: CyberLottoUiState,
    onSelectLottery: (LotteryType) -> Unit,
    onResearch: () -> Unit,
    onOpenImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lottery = state.activeLottery
    val stats = state.activeStats
    val accent = lotteryAccent(lottery)
    val mainBallStyle = if (lottery == LotteryType.EUROMILLIONS) BallStyle.EURO_MAIN else BallStyle.SWISS_MAIN
    val bonusBallStyle = if (lottery == LotteryType.EUROMILLIONS) BallStyle.EURO_STAR else BallStyle.SWISS_LUCKY

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Statistische Analyse",
                subtitle = "Reale Häufigkeiten, Abstände, Paare & Anomalien (keine Vorhersage)",
            )
        }

        item {
            LotterySwitch(activeLottery = lottery, onSelect = onSelectLottery)
        }

        if (stats == null) {
            item {
                TelemetryCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Analytics, contentDescription = null, tint = TextMuted, modifier = Modifier.size(40.dp))
                        Text("Noch keine ${lottery.displayName}-Ziehungen", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            "Lade verifizierte Daten über die Live-Recherche oder importiere eine offizielle CSV-/JSON-Datei.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onResearch,
                                colors = ButtonDefaults.buttonColors(containerColor = accent),
                                modifier = Modifier.testTag("analysis_research_button"),
                            ) {
                                Text("Live-Recherche")
                            }
                            Button(
                                onClick = onOpenImport,
                                colors = ButtonDefaults.buttonColors(containerColor = ElevatedCard),
                                modifier = Modifier.testTag("analysis_import_button"),
                            ) {
                                Text("CSV/JSON Import", color = TextPrimary)
                            }
                        }
                    }
                }
            }
            return@LazyColumn
        }

        // Frequency Histogram
        item {
            TelemetryCard {
                Text("Häufigkeit aller Hauptzahlen (1–${lottery.mainMax})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("Basis: ${stats.drawCount} verifizierte Ziehungen", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Spacer(modifier = Modifier.height(12.dp))
                FrequencyDistributionChart(stats = stats.mainStats, accentColor = accent)
            }
        }

        // Hot & Cold numbers
        item {
            TelemetryCard {
                Text("Am häufigsten gezogen", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    stats.hottestMain.forEach { n ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            LottoBall(number = n.number, style = mainBallStyle, size = 38.dp)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("${n.count}×", style = MaterialTheme.typography.labelSmall, color = lotteryBrightAccent(lottery))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text("Am seltensten gezogen", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    stats.coldestMain.forEach { n ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            LottoBall(number = n.number, style = BallStyle.MUTED_COLD, size = 38.dp)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("${n.count}×", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }
            }
        }

        // Overdue gaps & average spacing (with Gambler's Fallacy note!)
        item {
            TelemetryCard(borderColor = WarnAmber.copy(alpha = 0.35f)) {
                Text("Längste Ziehungsabstände (nur Beobachtung)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    "Eine lange Pause erhöht mathematisch nicht die Ziehungswahrscheinlichkeit der nächsten Runde.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarnAmber,
                )
                Spacer(modifier = Modifier.height(10.dp))
                stats.longestOverdueMain.take(6).forEach { n ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LottoBall(number = n.number, style = BallStyle.MUTED_COLD, size = 30.dp)
                            Text("Zahl ${n.number}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                        Text(
                            text = "Pause: ${n.currentGap} · Ø ${String.format(Locale.GERMAN, "%.1f", n.averageGap)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }

        // Separate Bonus Analysis (Stars / Glückszahl)
        item {
            TelemetryCard(borderColor = if (!stats.bonusDataAvailable) WarnAmber.copy(alpha = 0.45f) else BorderSlate) {
                Text("Zusatznummern-Analyse (${lottery.bonusPluralLabel} 1–${lottery.bonusMax})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                if (!stats.bonusDataAvailable) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Im übergebenen Archivzeitraum sind keine ${lottery.bonusPluralLabel} (1–${lottery.bonusMax}) enthalten. Es werden keine fehlenden Zahlen erfunden.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarnAmber,
                    )
                } else {
                    Text(
                        "Basis: ${stats.bonusDrawCount} Ziehungen · Chi²=${String.format(Locale.GERMAN, "%.2f", stats.bonusChiSquare)} · p=${if (stats.bonusUniformPValue < 0.001) "<0,001" else String.format(Locale.GERMAN, "%.3f", stats.bonusUniformPValue)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FrequencyDistributionChart(
                        stats = stats.bonusStats,
                        accentColor = if (lottery == LotteryType.EUROMILLIONS) StarGold else AlpineMint,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Häufigste", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                stats.hottestBonus.take(3).forEach { b ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        LottoBall(b.number, bonusBallStyle, 32.dp)
                                        Text("${b.count}×", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.End) {
                            Text("Seltenste", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                stats.coldestBonus.take(3).forEach { b ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        LottoBall(b.number, BallStyle.MUTED_COLD, 32.dp)
                                        Text("${b.count}×", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Balance: Even/Odd, Low/High, Sum, Consecutive, Carryover
        item {
            val totalMain = (stats.evenCount + stats.oddCount).coerceAtLeast(1).toFloat()
            TelemetryCard {
                Text("Struktur & Verteilungsbalance", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                SplitMetricBar(
                    leftLabel = "Gerade (${stats.evenCount})",
                    rightLabel = "Ungerade (${stats.oddCount})",
                    leftRatio = stats.evenCount / totalMain,
                    leftColor = accent,
                    rightColor = StarGold,
                )
                Spacer(modifier = Modifier.height(12.dp))
                SplitMetricBar(
                    leftLabel = "Niedrig 1–${lottery.lowThreshold} (${stats.lowCount})",
                    rightLabel = "Hoch ${lottery.lowThreshold + 1}–${lottery.mainMax} (${stats.highCount})",
                    leftRatio = stats.lowCount / totalMain,
                    leftColor = AlpineMint,
                    rightColor = if (lottery == LotteryType.EUROMILLIONS) EuroBlue else SwissCrimson,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    CompactStat("Ø Summe", String.format(Locale.GERMAN, "%.1f", stats.averageSum))
                    CompactStat("Spanne", "${stats.minSum}–${stats.maxSum}")
                    CompactStat("Nachbarn", "${String.format(Locale.GERMAN, "%.0f", stats.consecutivePairDrawRate * 100)} %")
                    CompactStat("Wdh. Folge", String.format(Locale.GERMAN, "%.2f", stats.avgCarryoverBetweenDraws))
                }
            }
        }

        // Range / Decade Buckets
        item {
            TelemetryCard {
                Text("Verteilung nach Zahlenbereichen", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                val maxBucket = stats.rangeBuckets.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
                stats.rangeBuckets.forEach { bucket ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = bucket.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(end = 4.dp),
                        )
                        LinearProgressIndicator(
                            progress = { (bucket.count.toFloat() / maxBucket.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .weight(1f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp)),
                            color = accent,
                            trackColor = ElevatedCard,
                        )
                        Text(
                            text = "${bucket.count} (${String.format(Locale.GERMAN, "%.0f", bucket.share * 100)}%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                        )
                    }
                }
            }
        }

        // Top Co-occurring Pairs
        item {
            TelemetryCard {
                Text("Auffälligste Zahlenpaare", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                stats.topPairs.take(8).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LottoBall(pair.first, mainBallStyle, 30.dp)
                            Text("+", color = TextMuted, style = MaterialTheme.typography.labelMedium)
                            LottoBall(pair.second, mainBallStyle, 30.dp)
                        }
                        Text(
                            text = "${pair.count}× gemeinsam · Lift ${String.format(Locale.GERMAN, "%.2f", pair.lift)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (pair.lift >= 1.8) AlpineMint else TextSecondary,
                        )
                    }
                }
            }
        }

        // Anomalies & Chi-square
        item {
            TelemetryCard(borderColor = BorderSlate) {
                Text("Statistische Auffälligkeiten & Chi²-Test", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                stats.anomalies.forEach { anomaly ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = ElevatedCard,
                        border = BorderStroke(1.dp, BorderSlate),
                    ) {
                        Text(
                            text = anomaly,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        }

        item { DisclaimerBanner() }
    }
}

@Composable
private fun SplitMetricBar(
    leftLabel: String,
    rightLabel: String,
    leftRatio: Float,
    leftColor: Color,
    rightColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(leftLabel, style = MaterialTheme.typography.labelSmall, color = leftColor)
            Text(rightLabel, style = MaterialTheme.typography.labelSmall, color = rightColor)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp)),
        ) {
            Box(
                modifier = Modifier
                    .weight(leftRatio.coerceAtLeast(0.05f))
                    .fillMaxSize()
                    .background(leftColor),
            )
            Box(
                modifier = Modifier
                    .weight((1f - leftRatio).coerceAtLeast(0.05f))
                    .fillMaxSize()
                    .background(rightColor),
            )
        }
    }
}

@Composable
private fun CompactStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
    }
}
