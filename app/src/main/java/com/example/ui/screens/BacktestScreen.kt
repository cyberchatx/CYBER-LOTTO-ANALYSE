package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.LotteryType
import com.example.domain.model.ModelMetric
import com.example.ui.components.BacktestComparisonBarChart
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.LotterySwitch
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.components.lotteryAccent
import com.example.ui.theme.AlpineMint
import com.example.ui.theme.AlpineMintContainer
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarnAmber
import com.example.ui.theme.WarnAmberContainer
import com.example.ui.viewmodel.CyberLottoUiState
import java.util.Locale

@Composable
fun BacktestScreen(
    state: CyberLottoUiState,
    onSelectLottery: (LotteryType) -> Unit,
    onRunBacktest: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lottery = state.activeLottery
    val backtest = state.activeBacktest
    val accent = lotteryAccent(lottery)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Walk-Forward-Backtesting",
                subtitle = "6 Modelle streng Out-of-Sample gegen die Zufallsbasis geprüft",
            )
        }

        item {
            LotterySwitch(activeLottery = lottery, onSelect = onSelectLottery)
        }

        state.statusBannerMessage?.let { msg ->
            item {
                FeedbackBanner(message = msg, isError = state.statusIsError, onDismiss = onDismissBanner)
            }
        }

        item {
            Button(
                onClick = onRunBacktest,
                enabled = !state.isBacktesting,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("run_backtest_button"),
            ) {
                if (state.isBacktesting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = TextPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Teste alle 6 Modelle…")
                } else {
                    Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Backtest ausführen & protokollieren")
                }
            }
        }

        if (backtest == null) {
            item {
                TelemetryCard {
                    Text("Mindestens 8 verifizierte Ziehungen benötigt", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Aktuell liegen ${state.activeDraws.size} gültige ${lottery.displayName}-Ziehungen vor. " +
                            "Um Overfitting zu vermeiden, startet das Walk-Forward-Backtesting erst ab 8 Ziehungen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
            return@LazyColumn
        }

        // Honest Summary Verdict Card
        item {
            TelemetryCard(
                borderColor = if (backtest.hasProvenAdvantage) AlpineMint.copy(alpha = 0.6f) else WarnAmber.copy(alpha = 0.45f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Test-Urteil (${backtest.modelVersion})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    StatusBadge(
                        label = if (backtest.hasProvenAdvantage) "Signifikant" else "Kein Nachweis",
                        color = if (backtest.hasProvenAdvantage) AlpineMint else WarnAmber,
                        containerColor = if (backtest.hasProvenAdvantage) AlpineMintContainer else WarnAmberContainer,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(backtest.summaryStatement, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Trainingsstart: ${backtest.trainingWindow} Ziehungen · Ausgewertet: ${backtest.evaluatedDraws} zukünftige Ziehungen (ohne Daten-Leakage).",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
            }
        }

        // Bar comparison chart
        item {
            TelemetryCard {
                Text("Vergleich vs. Zufallsbasis (Ø Haupttreffer)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(12.dp))
                BacktestComparisonBarChart(metrics = backtest.metrics, accentColor = accent)
            }
        }

        items(backtest.metrics, key = { it.kind.name }) { metric ->
            ModelMetricCard(metric = metric, lotteryType = lottery)
        }

        item {
            DisclaimerBanner(
                text = "Methodik: Overfitting-Schutz durch striktes Walk-Forward-Verfahren. " +
                    "Es wird niemals eine Verbesserung behauptet, solange p ≥ 0,05 gegenüber der Zufallsbasis gilt.",
            )
        }
    }
}

@Composable
private fun ModelMetricCard(
    metric: ModelMetric,
    lotteryType: LotteryType,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ElevatedCard,
        border = BorderStroke(
            1.dp,
            if (metric.isStatisticallyBetter) AlpineMint.copy(alpha = 0.65f) else BorderSlate,
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (metric.isStatisticallyBetter) {
                        Icon(Icons.Rounded.Verified, contentDescription = null, tint = AlpineMint, modifier = Modifier.size(16.dp))
                    }
                    Text(metric.kind.displayName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                }
                Text(
                    text = String.format(Locale.GERMAN, "Δ %+.3f", metric.deltaMainVsRandom),
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        metric.isStatisticallyBetter -> AlpineMint
                        metric.deltaMainVsRandom > 0 -> WarnAmber
                        else -> TextSecondary
                    },
                )
            }
            Text(metric.kind.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = String.format(Locale.GERMAN, "Haupt Ø %.3f", metric.avgMainHits),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                )
                Text(
                    text = String.format(Locale.GERMAN, "%s Ø %.3f", lotteryType.bonusLabel, metric.avgBonusHits),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
                Text(
                    text = String.format(Locale.GERMAN, "z=%+.2f · p=%s", metric.zScoreVsRandom, if (metric.pValueVsRandom < 0.001) "<0,001" else String.format(Locale.GERMAN, "%.3f", metric.pValueVsRandom)),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
            }
            Text(metric.verdict, style = MaterialTheme.typography.labelSmall, color = if (metric.isStatisticallyBetter) AlpineMint else TextMuted)
        }
    }
}
