package it.marco.bilancio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import it.marco.bilancio.data.Budget
import it.marco.bilancio.logic.Fmt
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Modifica del budget attuale oppure creazione di un nuovo periodo. */
@Composable
fun BudgetScreen(model: AppModel, onClose: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val current = remember { model.db.currentBudget() }

    var newPeriod by remember { mutableStateOf(current == null) }
    var amount by remember { mutableStateOf(current?.let { Fmt.centsToInput(it.amountCents) } ?: "") }
    var start by remember { mutableStateOf(current?.start ?: LocalDate.now()) }
    var end by remember { mutableStateOf(current?.end ?: LocalDate.now().plusMonths(1).minusDays(1)) }
    var error by remember { mutableStateOf<String?>(null) }

    fun switchMode(toNew: Boolean) {
        newPeriod = toNew
        error = null
        if (!toNew && current != null) {
            amount = Fmt.centsToInput(current.amountCents)
            start = current.start
            end = current.end
        } else {
            amount = current?.let { Fmt.centsToInput(it.amountCents) } ?: ""
            start = LocalDate.now()
            end = start.plusMonths(1).minusDays(1)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("Budget", onBack = onClose) }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (current != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!newPeriod) {
                        Button(onClick = { switchMode(false) }, modifier = Modifier.weight(1f)) { Text("Modifica attuale") }
                        OutlinedButton(onClick = { switchMode(true) }, modifier = Modifier.weight(1f)) { Text("Nuovo periodo") }
                    } else {
                        OutlinedButton(onClick = { switchMode(false) }, modifier = Modifier.weight(1f)) { Text("Modifica attuale") }
                        Button(onClick = { switchMode(true) }, modifier = Modifier.weight(1f)) { Text("Nuovo periodo") }
                    }
                }
                Text(
                    if (newPeriod) "Il periodo attuale (${Fmt.date(current.start)} – ${Fmt.date(current.end)}) passerà in archivio."
                    else "Stai modificando il periodo ${Fmt.date(current.start)} – ${Fmt.date(current.end)}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    "Imposta l'importo e il periodo di validità del budget.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it; error = null },
                label = { Text("Importo del budget (€)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(onClick = { pickDate(context, start) { start = it; error = null } }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.DateRange, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Inizio: ${Fmt.date(start)}", modifier = Modifier.weight(1f))
            }
            OutlinedButton(onClick = { pickDate(context, end) { end = it; error = null } }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.DateRange, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Fine: ${Fmt.date(end)}", modifier = Modifier.weight(1f))
            }

            if (!end.isBefore(start)) {
                val days = ChronoUnit.DAYS.between(start, end) + 1
                val cents = Fmt.parseCents(amount)
                Text(
                    "Durata: $days giorni" + (cents?.let { " · circa ${Fmt.money(it / days)} al giorno" } ?: ""),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            Button(
                onClick = {
                    val cents = Fmt.parseCents(amount)
                    when {
                        cents == null || cents <= 0L -> error = "Inserisci un importo valido"
                        end.isBefore(start) -> error = "La data di fine deve essere uguale o successiva all'inizio"
                        else -> {
                            val id = if (newPeriod || current == null) 0L else current.id
                            model.db.saveBudget(Budget(id, cents, start, end))
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            model.changed()
                            onClose()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (newPeriod || current == null) "Crea il budget" else "Salva le modifiche") }
        }
    }
}
