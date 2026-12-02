package it.marco.bilancio.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.marco.bilancio.logic.Fmt

@Composable
fun ArchiveScreen(model: AppModel, onBack: () -> Unit, onOpen: (budgetId: Long) -> Unit) {
    val v = model.version
    val budgets = remember(v) { model.db.budgets() }
    val spentById = remember(v) { budgets.associate { it.id to model.db.sumBetween(it.start, it.end) } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppBar("Archivio", onBack = onBack) }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (budgets.isEmpty()) {
                item { Text("Nessun periodo di budget registrato.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(budgets, key = { it.id }) { b ->
                val spent = spentById[b.id] ?: 0L
                val residual = b.amountCents - spent
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onOpen(b.id) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${Fmt.date(b.start)} – ${Fmt.date(b.end)}",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            if (b.id == budgets.first().id) {
                                Text("attuale", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        InfoRow("Budget", Fmt.money(b.amountCents))
                        InfoRow("Speso", Fmt.money(spent))
                        InfoRow("Residuo", Fmt.money(residual), if (residual < 0) NeonRed else NeonGreen)
                    }
                }
            }
        }
    }
}

@Composable
fun ArchiveDetailScreen(
    model: AppModel,
    budgetId: Long,
    onBack: () -> Unit,
    onCategory: (categoryId: Long, budgetId: Long) -> Unit,
    onExportPdf: (budgetId: Long) -> Unit,
    onExportXlsx: (budgetId: Long) -> Unit
) {
    val v = model.version
    val budget = remember(v) { model.db.budget(budgetId) }
    val categories = remember(v) { model.db.categories() }
    val expenses = remember(v) { budget?.let { model.db.expensesBetween(it.start, it.end) } ?: emptyList() }
    val totals = remember(v) { expenses.groupBy { it.categoryId }.mapValues { e -> e.value.sumOf { it.amountCents } } }
    val spent = expenses.sumOf { it.amountCents }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppBar(budget?.let { "${Fmt.shortDate(it.start)} – ${Fmt.date(it.end)}" } ?: "Periodo", onBack = onBack) }
    ) { pad ->
        if (budget == null) {
            Text("Periodo non trovato.", modifier = Modifier.padding(pad).padding(16.dp))
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        InfoRow("Budget", Fmt.money(budget.amountCents))
                        InfoRow("Speso", Fmt.money(spent))
                        InfoRow("Residuo", Fmt.money(budget.amountCents - spent), if (budget.amountCents - spent < 0) NeonRed else NeonGreen, big = true)
                        InfoRow("Operazioni", expenses.size.toString())
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { onExportPdf(budget.id) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Esporta PDF")
                    }
                    OutlinedButton(onClick = { onExportXlsx(budget.id) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.TableChart, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Esporta Excel")
                    }
                }
            }
            item {
                Text("Spese per categoria", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            }
            items(categories, key = { it.id }) { c ->
                val t = totals[c.id] ?: 0L
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onCategory(c.id, budget.id) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(c.name, modifier = Modifier.weight(1f))
                        Text(
                            Fmt.money(t),
                            fontWeight = FontWeight.SemiBold,
                            color = if (t > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
