package it.marco.bilancio.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import it.marco.bilancio.data.Expense
import it.marco.bilancio.logic.Fmt
import it.marco.bilancio.logic.Prefill
import java.time.LocalDate

/** Inserimento o modifica di una spesa (usata anche per confermare l'input vocale). */
@Composable
fun ExpenseEditScreen(
    model: AppModel,
    expenseId: Long?,
    prefill: Prefill?,
    presetCategory: Long?,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val categories = remember(model.version) { model.db.categories() }
    val existing = remember(expenseId) { expenseId?.let { model.db.expense(it) } }

    var amount by remember {
        mutableStateOf(
            existing?.let { Fmt.centsToInput(it.amountCents) }
                ?: prefill?.amountCents?.let { Fmt.centsToInput(it) }
                ?: ""
        )
    }
    var categoryId by remember { mutableStateOf(existing?.categoryId ?: prefill?.categoryId ?: presetCategory) }
    var date by remember { mutableStateOf(existing?.date ?: prefill?.date ?: LocalDate.now()) }
    var description by remember { mutableStateOf(existing?.description ?: prefill?.description ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar(if (existing != null) "Modifica spesa" else "Nuova spesa", onBack = onClose) }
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
            if (prefill != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Ho capito:", style = MaterialTheme.typography.labelMedium)
                        Text("“${prefill.heard}”", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Controlla i dati e premi Salva.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it; error = null },
                label = { Text("Importo (€)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )

            Box {
                OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                    categories.firstOrNull { it.id == categoryId }?.let {
                        CategoryIcon(CategoryStyles.of(it.icon), size = 26.dp)
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        categories.firstOrNull { it.id == categoryId }?.name ?: "Scegli la categoria",
                        modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    categories.forEach { c ->
                        DropdownMenuItem(
                            text = { Text(c.name) },
                            leadingIcon = { CategoryIcon(CategoryStyles.of(c.icon), size = 28.dp) },
                            onClick = { categoryId = c.id; menuOpen = false; error = null }
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { pickDate(context, date) { date = it } },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.DateRange, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Data: ${Fmt.dayDate(date)}", modifier = Modifier.weight(1f))
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Descrizione (facoltativa)") },
                modifier = Modifier.fillMaxWidth()
            )

            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            Button(
                onClick = {
                    val cents = Fmt.parseCents(amount)
                    val cid = categoryId
                    when {
                        cents == null || cents <= 0L -> error = "Inserisci un importo valido (es. 12,50)"
                        cid == null -> error = "Scegli una categoria"
                        else -> {
                            model.db.saveExpense(Expense(existing?.id ?: 0L, cents, cid, date, description.trim()))
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            model.changed()
                            onClose()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Salva") }

            if (existing != null) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Elimina spesa")
                }
            }
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Eliminare la spesa?") },
            text = { Text("${Fmt.money(existing.amountCents)} del ${Fmt.date(existing.date)}. L'operazione non si può annullare.") },
            confirmButton = {
                TextButton(onClick = {
                    model.db.deleteExpense(existing.id)
                    model.changed()
                    confirmDelete = false
                    onClose()
                }) { Text("Elimina") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annulla") } }
        )
    }
}

/** Elenco delle spese di una categoria in un periodo di budget. */
@Composable
fun CategoryDetailScreen(
    model: AppModel,
    categoryId: Long,
    budgetId: Long,
    onBack: () -> Unit,
    onEdit: (expenseId: Long) -> Unit,
    onAdd: (categoryId: Long) -> Unit
) {
    val v = model.version
    val budget = remember(v) { model.db.budget(budgetId) }
    val category = remember(v) { model.db.categories().firstOrNull { it.id == categoryId } }
    val list = remember(v) { budget?.let { model.db.expensesBetween(it.start, it.end, categoryId) } ?: emptyList() }
    val total = list.sumOf { it.amountCents }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar(category?.name ?: "Categoria", onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onAdd(categoryId) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) { Icon(Icons.Filled.Add, contentDescription = "Nuova spesa") }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = glassColors(),
                    border = GlassBorder
                ) {
                    Column(Modifier.padding(16.dp)) {
                        if (budget != null) {
                            InfoRow("Periodo", "${Fmt.date(budget.start)} – ${Fmt.date(budget.end)}")
                        }
                        InfoRow("Operazioni", list.size.toString())
                        InfoRow("Totale", Fmt.money(total), big = true)
                    }
                }
            }
            if (list.isEmpty()) {
                item {
                    Text(
                        "Nessuna spesa in questo periodo.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            } else {
                item {
                    Text(
                        "Tocca una spesa per modificarla o eliminarla.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(list, key = { it.id }) { e ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onEdit(e.id) },
                    colors = glassColors(),
                    border = GlassBorder
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(Fmt.dayDate(e.date), style = MaterialTheme.typography.bodyLarge)
                            if (e.description.isNotBlank()) {
                                Text(
                                    e.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(Fmt.money(e.amountCents), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
