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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.LotteryType
import com.example.domain.model.SuggestionStatus
import com.example.ui.components.BallStyle
import com.example.ui.components.LottoBall
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.components.formatDateShort
import com.example.ui.components.lotteryAccent
import com.example.ui.theme.AlpineMint
import com.example.ui.theme.AlpineMintContainer
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.EuroBlue
import com.example.ui.theme.EuroBlueContainer
import com.example.ui.theme.StarGold
import com.example.ui.theme.StarGoldContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarnAmber
import com.example.ui.theme.WarnAmberContainer
import com.example.ui.viewmodel.CyberLottoUiState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoryScreen(
    state: CyberLottoUiState,
    onOpenManualAdd: () -> Unit,
    onOpenImport: () -> Unit,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onDeleteDraw: (String) -> Unit,
    onDeleteBatch: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedSection by remember { mutableIntStateOf(0) }
    val sections = listOf("Ziehungen", "Tipp-Historie", "Modelle", "Lernlog")
    val displayedDraws = remember(state.allDraws) {
        state.allDraws.sortedByDescending { it.drawDate }.take(250)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionHeader(
                title = "Langzeitgedächtnis & Export",
                subtitle = "Lokale SQLite-Datenbank (Room) · ${state.allDraws.size} Ziehungen · ${state.savedBatches.size} Pakete",
            )
        }

        // Export & Import Action Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onExportJson,
                    colors = ButtonDefaults.buttonColors(containerColor = EuroBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("export_json_button"),
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("JSON", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onExportCsv,
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("export_csv_button"),
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CSV", color = TextPrimary, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenImport,
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).testTag("memory_import_button"),
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = "CSV oder JSON importieren", tint = TextPrimary, modifier = Modifier.size(18.dp))
                }
                OutlinedButton(
                    onClick = onOpenManualAdd,
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp).testTag("memory_add_draw_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Ziehung hinzufügen", tint = TextPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Section Filter Chips
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                sections.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedSection == idx,
                        onClick = { selectedSection = idx },
                        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EuroBlueContainer,
                            selectedLabelColor = TextPrimary,
                            containerColor = ElevatedCard,
                            labelColor = TextSecondary,
                        ),
                        modifier = Modifier.height(48.dp).testTag("memory_tab_$idx"),
                    )
                }
            }
        }

        when (selectedSection) {
            0 -> {
                if (state.allDraws.isEmpty()) {
                    item { EmptyMemoryCard("Keine historischen Ziehungen gespeichert.") }
                } else {
                    if (state.allDraws.size > displayedDraws.size) {
                        item {
                            Text(
                                text = "Anzeige: Neueste ${displayedDraws.size} von ${state.allDraws.size} gespeicherten Ziehungen (JSON/CSV-Export enthält alle).",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                    items(displayedDraws, key = { it.id }) { draw ->
                        TelemetryCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(draw.drawDate, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        StatusBadge(
                                            label = draw.lotteryType.shortName,
                                            color = lotteryAccent(draw.lotteryType),
                                            containerColor = ElevatedCard,
                                        )
                                    }
                                    Text(draw.sourceName, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                                IconButton(onClick = { onDeleteDraw(draw.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Ziehung löschen", tint = TextMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                draw.mainNumbers.forEach { n ->
                                    LottoBall(
                                        n,
                                        if (draw.lotteryType == LotteryType.EUROMILLIONS) BallStyle.EURO_MAIN else BallStyle.SWISS_MAIN,
                                        30.dp,
                                    )
                                }
                                draw.bonusNumbers.forEach { b ->
                                    LottoBall(
                                        b,
                                        if (draw.lotteryType == LotteryType.EUROMILLIONS) BallStyle.EURO_STAR else BallStyle.SWISS_LUCKY,
                                        30.dp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                if (state.savedBatches.isEmpty()) {
                    item { EmptyMemoryCard("Noch keine Tipp-Pakete gespeichert. Erzeuge und speichere 5 Kombinationen im Tab „Tipps“.") }
                } else {
                    items(state.savedBatches, key = { it.id }) { batch ->
                        TelemetryCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${batch.lotteryType.displayName} · ${batch.modelVersion}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text("${formatDateShort(batch.createdAtMillis)} · Basis ${batch.basedOnDrawCount} Ziehungen", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                                StatusBadge(
                                    label = batch.status.label,
                                    color = if (batch.status == SuggestionStatus.EVALUATED) AlpineMint else StarGold,
                                    containerColor = if (batch.status == SuggestionStatus.EVALUATED) AlpineMintContainer else StarGoldContainer,
                                )
                                IconButton(onClick = { onDeleteBatch(batch.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Paket löschen", tint = TextMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (batch.calibrationNote != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(batch.calibrationNote, style = MaterialTheme.typography.bodySmall, color = AlpineMint)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            batch.tickets.forEach { t ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("#${t.index} · ${t.mainNumbers.joinToString(" – ")}", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                                    Text("+ ${t.bonusNumbers.joinToString(" ")}", style = MaterialTheme.typography.labelMedium, color = StarGold)
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                if (state.modelRuns.isEmpty()) {
                    item { EmptyMemoryCard("Noch keine Backtest-Läufe gespeichert. Starte einen Test im Tab „Modelle“.") }
                } else {
                    items(state.modelRuns, key = { it.id }) { run ->
                        TelemetryCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("${run.lotteryType.shortName} · ${run.modelVersion}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                StatusBadge(
                                    label = if (run.hasProvenAdvantage) "Verbessert" else "Basis",
                                    color = if (run.hasProvenAdvantage) AlpineMint else WarnAmber,
                                    containerColor = if (run.hasProvenAdvantage) AlpineMintContainer else WarnAmberContainer,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                String.format(
                                    Locale.GERMAN,
                                    "Bestes Modell: %s · Ø %.3f vs. Zufall %.3f (Δ %+.3f) · %d Ziehungen",
                                    run.bestModelName,
                                    run.bestAvgMainHits,
                                    run.randomAvgMainHits,
                                    run.deltaVsRandom,
                                    run.evaluatedDraws,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            Text(formatDateShort(run.createdAtMillis), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }
            }
            else -> {
                if (state.learningLogs.isEmpty()) {
                    item { EmptyMemoryCard("Das Lernprotokoll ist noch leer.") }
                } else {
                    items(state.learningLogs, key = { it.id }) { entry ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = ElevatedCard,
                            border = BorderStroke(1.dp, BorderSlate),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    StatusBadge(entry.category, EuroBlue, EuroBlueContainer)
                                    Text(formatDateShort(entry.createdAtMillis), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                                Text(entry.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(entry.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyMemoryCard(text: String) {
    TelemetryCard {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}
