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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.LotteryType
import com.example.domain.model.SuggestedTicket
import com.example.ui.components.BallStyle
import com.example.ui.components.DisclaimerBanner
import com.example.ui.components.FeedbackBanner
import com.example.ui.components.LotterySwitch
import com.example.ui.components.LottoBall
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.components.lotteryAccent
import com.example.ui.components.lotteryBrightAccent
import com.example.ui.components.lotteryContainer
import com.example.ui.theme.AlpineMint
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.StarGold
import com.example.ui.theme.StarGoldContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.CyberLottoUiState
import java.util.Locale

@Composable
fun SuggestionsScreen(
    state: CyberLottoUiState,
    onSelectLottery: (LotteryType) -> Unit,
    onGenerate: () -> Unit,
    onSaveBatch: () -> Unit,
    onEvaluatePending: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lottery = state.activeLottery
    val tickets = state.activeDraftTickets
    val accent = lotteryAccent(lottery)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "5 Statistische Vorschläge",
                subtitle = "${lottery.displayName} · ${lottery.formatLabel} · Getrennte Zusatznummern-Auswahl",
            )
        }

        item {
            LotterySwitch(activeLottery = lottery, onSelect = onSelectLottery)
        }

        item {
            DisclaimerBanner(
                text = "Alle 5 Kombinationen sind ausdrücklich statistische Vorschläge auf Basis historischer " +
                    "Häufigkeiten & Verteilungen — keine Gewinnprognosen.",
            )
        }

        state.statusBannerMessage?.let { msg ->
            item {
                FeedbackBanner(message = msg, isError = state.statusIsError, onDismiss = onDismissBanner)
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onGenerate,
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("generate_tickets_button"),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Neu berechnen", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onSaveBatch,
                    enabled = tickets.isNotEmpty(),
                    border = BorderStroke(1.dp, AlpineMint.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("save_tickets_button"),
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = AlpineMint, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Speichern", color = AlpineMint, maxLines = 1)
                }
            }
        }

        if (state.activePendingBatchCount > 0) {
            item {
                Surface(
                    onClick = onEvaluatePending,
                    shape = RoundedCornerShape(14.dp),
                    color = StarGoldContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, StarGold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().testTag("evaluate_pending_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.FactCheck, contentDescription = null, tint = StarGold, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${state.activePendingBatchCount} offene Vorschlagspakete abgleichen",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Vergleicht gespeicherte Kombinationen getrennt nach Haupt- & Zusatztreffern.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }
        }

        if (tickets.isEmpty()) {
            item {
                TelemetryCard {
                    Text(
                        text = "Noch keine Kombinationen erzeugt",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Stelle sicher, dass verifizierte ${lottery.displayName}-Ziehungen vorhanden sind, und tippe auf „Neu berechnen“.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        } else {
            items(tickets, key = { "${lottery.name}_${it.index}_${it.mainNumbers.joinToString("-")}" }) { ticket ->
                TicketCombinationCard(lotteryType = lottery, ticket = ticket)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TicketCombinationCard(
    lotteryType: LotteryType,
    ticket: SuggestedTicket,
) {
    val mainStyle = if (lotteryType == LotteryType.EUROMILLIONS) BallStyle.EURO_MAIN else BallStyle.SWISS_MAIN
    val bonusStyle = if (lotteryType == LotteryType.EUROMILLIONS) BallStyle.EURO_STAR else BallStyle.SWISS_LUCKY

    TelemetryCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Kombination #${ticket.index}",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            StatusBadge(
                label = ticket.modelKind.shortLabel,
                color = lotteryBrightAccent(lotteryType),
                containerColor = lotteryContainer(lotteryType),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ticket.mainNumbers.forEach { num ->
                LottoBall(number = num, style = mainStyle, size = 38.dp)
            }
            Spacer(modifier = Modifier.width(6.dp))
            ticket.bonusNumbers.forEach { bonus ->
                LottoBall(number = bonus, style = bonusStyle, size = 38.dp)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = ticket.rationale,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MetricChip("Summe ${ticket.sumValue}")
            MetricChip(ticket.evenOddLabel)
            MetricChip(ticket.lowHighLabel)
            MetricChip("Paar ${String.format(Locale.GERMAN, "%.1f", ticket.pairScore)}")
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Statistischer Vorschlag — keine Gewinnprognose",
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
        )
    }
}

@Composable
private fun MetricChip(label: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = ElevatedCard,
        border = BorderStroke(1.dp, BorderSlate),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            maxLines = 1,
        )
    }
}
