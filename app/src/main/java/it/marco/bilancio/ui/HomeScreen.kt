package it.marco.bilancio.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.marco.bilancio.data.Category
import it.marco.bilancio.logic.BudgetCalc
import it.marco.bilancio.logic.Fmt
import it.marco.bilancio.logic.Neon
import it.marco.bilancio.logic.PeriodState
import it.marco.bilancio.logic.Summary
import java.time.LocalDate

@Composable
fun HomeScreen(
    model: AppModel,
    onAdd: () -> Unit,
    onVoice: () -> Unit,
    onCategory: (categoryId: Long, budgetId: Long) -> Unit,
    onBudget: () -> Unit,
    onCategories: () -> Unit,
    onArchive: () -> Unit
) {
    val v = model.version
    val today = LocalDate.now()
    val categories = remember(v) { model.db.categories() }
    val budget = remember(v) { model.db.currentBudget() }
    val expenses = remember(v) { budget?.let { model.db.expensesBetween(it.start, it.end) } ?: emptyList() }
    val s = remember(v, today) { BudgetCalc.summary(budget, expenses, categories, today) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppBar("Bilancio") {
                IconButton(onClick = onBudget) { Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Budget") }
                IconButton(onClick = onCategories) { Icon(Icons.Filled.Category, contentDescription = "Categorie") }
                IconButton(onClick = onArchive) { Icon(Icons.Filled.Archive, contentDescription = "Archivio") }
            }
        },
        floatingActionButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FloatingActionButton(
                    onClick = onVoice,
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ) { Icon(Icons.Filled.Mic, contentDescription = "Spesa a voce") }
                FloatingActionButton(
                    onClick = onAdd,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) { Icon(Icons.Filled.Add, contentDescription = "Nuova spesa") }
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { StatusCard(s, onBudget) }
            item {
                Text(
                    "Spese per categoria",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                )
            }
            items(categories, key = { it.id }) { c ->
                CategoryRow(c, s.perCategory[c.id] ?: 0L) {
                    if (budget != null) onCategory(c.id, budget.id)
                }
            }
        }
    }
}

@Composable
private fun StatusCard(s: Summary, onBudget: () -> Unit) {
    val color = neonColor(s.neon)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            NeonLight(s.neon)
            when (s.state) {
                PeriodState.NO_BUDGET -> {
                    Text("Nessun budget impostato", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = onBudget) { Text("Imposta il budget") }
                }

                PeriodState.NOT_STARTED -> {
                    val b = s.budget!!
                    Text("Il budget inizia il ${Fmt.date(b.start)}", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    InfoRow("Budget", Fmt.money(b.amountCents))
                    InfoRow("Disponibile al giorno", Fmt.money(s.dailyAvailable))
                    InfoRow("Periodo", "${Fmt.shortDate(b.start)} – ${Fmt.shortDate(b.end)} (${s.daysLeft} giorni)")
                }

                PeriodState.ENDED -> {
                    val b = s.budget!!
                    Text(
                        "Periodo terminato il ${Fmt.date(b.end)}",
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    InfoRow("Budget", Fmt.money(b.amountCents))
                    InfoRow("Speso", Fmt.money(s.spent))
                    InfoRow("Residuo", Fmt.money(s.residual), if (s.residual < 0) NeonRed else null)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = onBudget) { Text("Inizia un nuovo periodo") }
                }

                PeriodState.ACTIVE -> {
                    val b = s.budget!!
                    val label = when (s.neon) {
                        Neon.GREEN -> "Nel budget"
                        Neon.ORANGE -> "Agli sgoccioli"
                        Neon.RED -> if (s.todayQuota <= 0) "Budget esaurito" else "Budget giornaliero sforato"
                        Neon.OFF -> ""
                    }
                    Text(label, color = color, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    InfoRow(
                        "Speso oggi",
                        "${Fmt.money(s.todayVariable)} su ${Fmt.money(maxOf(s.todayQuota, 0L))}",
                        color
                    )
                    if (s.todayFixed > 0) {
                        InfoRow("Spese fisse oggi (escluse dal neon)", Fmt.money(s.todayFixed))
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant)
                    InfoRow("Disponibile al giorno", Fmt.money(s.dailyAvailable), if (s.dailyAvailable < 0) NeonRed else null, big = true)
                    InfoRow("Residuo budget", "${Fmt.money(s.residual)} su ${Fmt.money(b.amountCents)}", if (s.residual < 0) NeonRed else null)
                    InfoRow(
                        "Giorni rimasti",
                        "${s.daysLeft} (fino al ${Fmt.shortDate(b.end)})"
                    )
                }
            }
        }
    }
}

@Composable
fun InfoRow(label: String, value: String, valueColor: Color? = null, big: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = if (big) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = valueColor ?: MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun CategoryRow(c: Category, total: Long, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(c.name, style = MaterialTheme.typography.bodyLarge)
                if (c.fixed) {
                    Text(
                        "Spesa fissa",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                Fmt.money(total),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (total > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
