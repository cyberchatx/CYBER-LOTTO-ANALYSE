package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.LotteryType
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AddManualDrawDialog(
    initialLottery: LotteryType,
    onDismiss: () -> Unit,
    onSave: (LotteryType, String, String, String, String) -> Unit,
) {
    var selectedLottery by remember { mutableStateOf(initialLottery) }
    var dateText by remember {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
    }
    var mainText by remember { mutableStateOf("") }
    var bonusText by remember { mutableStateOf("") }
    var sourceText by remember { mutableStateOf(initialLottery.officialSource) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text(
                text = "Offizielle Ziehung erfassen",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LotterySwitch(
                    activeLottery = selectedLottery,
                    onSelect = {
                        selectedLottery = it
                        sourceText = it.officialSource
                    },
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("Ziehungsdatum (JJJJ-MM-TT)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manual_date_input"),
                )
                OutlinedTextField(
                    value = mainText,
                    onValueChange = { mainText = it },
                    label = { Text("Hauptzahlen (${selectedLottery.mainRangeLabel})") },
                    placeholder = {
                        Text(if (selectedLottery == LotteryType.EUROMILLIONS) "z.B. 5, 14, 23, 38, 49" else "z.B. 4, 12, 19, 27, 34, 41")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manual_main_input"),
                )
                OutlinedTextField(
                    value = bonusText,
                    onValueChange = { bonusText = it },
                    label = { Text(selectedLottery.bonusRangeLabel) },
                    placeholder = {
                        Text(if (selectedLottery == LotteryType.EUROMILLIONS) "z.B. 3, 9" else "z.B. 4")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manual_bonus_input"),
                )
                OutlinedTextField(
                    value = sourceText,
                    onValueChange = { sourceText = it },
                    label = { Text("Offizielle Quelle") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("manual_source_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedLottery, dateText, mainText, bonusText, sourceText) },
                colors = ButtonDefaults.buttonColors(containerColor = lotteryAccent(selectedLottery)),
                modifier = Modifier.testTag("save_manual_draw_button"),
            ) {
                Text("Verifizieren & Speichern")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen", color = TextSecondary)
            }
        },
    )
}

@Composable
fun ImportDrawsDialog(
    initialLottery: LotteryType,
    onDismiss: () -> Unit,
    onImport: (String, LotteryType) -> Unit,
) {
    var selectedLottery by remember { mutableStateOf(initialLottery) }
    var rawText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text(
                text = "CSV / JSON importieren",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Füge offizielle Ziehungsdaten als JSON oder CSV ein. " +
                        "Format-Beispiel: 2026-12-25,4-12-19-28-44,3-10",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                LotterySwitch(
                    activeLottery = selectedLottery,
                    onSelect = { selectedLottery = it },
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("CSV- oder JSON-Inhalt") },
                    minLines = 5,
                    maxLines = 9,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp)
                        .testTag("import_raw_text_input"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    Text(
                        text = "Jede Zeile wird streng gegen das offizielle Format (${selectedLottery.formatLabel}) geprüft.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(rawText, selectedLottery) },
                enabled = rawText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = lotteryAccent(selectedLottery)),
                modifier = Modifier.testTag("confirm_import_button"),
            ) {
                Text("Prüfen & Importieren")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen", color = TextSecondary)
            }
        },
    )
}
