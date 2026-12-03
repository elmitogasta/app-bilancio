package it.marco.bilancio.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.marco.bilancio.data.Category
import it.marco.bilancio.data.Expense
import it.marco.bilancio.logic.BudgetCalc
import it.marco.bilancio.logic.DayBar
import it.marco.bilancio.logic.Fmt
import it.marco.bilancio.logic.Neon
import java.time.LocalDate
import java.util.Locale

/** Elenco continuo dei giorni del periodo, dal più recente, con le spese raggruppate per categoria. */
@Composable
fun DailyScreen(
    model: AppModel,
    budgetId: Long,
    focusDate: LocalDate?,
    onBack: () -> Unit,
    onEdit: (expenseId: Long) -> Unit
) {
    val v = model.version
    val today = LocalDate.now()
    val budget = remember(v) { model.db.budget(budgetId) }
    val categories = remember(v) { model.db.categories() }
    val expenses = remember(v) { budget?.let { model.db.expensesBetween(it.start, it.end) } ?: emptyList() }
    val days = remember(v) {
        if (budget == null) {
            emptyList()
        } else {
            val inPeriod = !today.isBefore(budget.start) && !today.isAfter(budget.end)
            val last = if (inPeriod) maxOf(today, expenses.maxOfOrNull { it.date } ?: today) else budget.end
            BudgetCalc.days(budget, expenses, categories, budget.start, last).reversed()
        }
    }
    val byDay = remember(v) { expenses.groupBy { it.date } }
    val catById = remember(v) { categories.associateBy { it.id } }
    val listState = rememberLazyListState()

    LaunchedEffect(focusDate, days) {
        if (focusDate != null) {
            val idx = days.indexOfFirst { it.date == focusDate }
            if (idx >= 0) listState.scrollToItem(idx + 1) // +1 per la scheda di riepilogo in cima
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppBar("Giorno per giorno", onBack = onBack) }
    ) { pad ->
        if (budget == null) {
            Text("Nessun budget impostato.", modifier = Modifier.padding(pad).padding(16.dp))
            return@Scaffold
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = glassColors(),
                    border = GlassBorder,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        InfoRow("Periodo", "${Fmt.date(budget.start)} – ${Fmt.date(budget.end)}")
                        InfoRow("Totale speso", Fmt.money(expenses.sumOf { it.amountCents }), big = true)
                        InfoRow("Giorni con spese", "${byDay.size} su ${days.size}")
                        Text(
                            "Tocca una spesa per modificarla o eliminarla.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
            items(days, key = { it.date.toString() }) { day ->
                DayCard(day, byDay[day.date] ?: emptyList(), categories, catById, day.date == today, onEdit)
            }
        }
    }
}

@Composable
private fun NeonDot(neon: Neon) {
    val color = neonColor(neon)
    Spacer(
        Modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(if (neon == Neon.OFF) Color.White.copy(alpha = 0.25f) else color)
    )
}

private fun dayLabel(d: LocalDate, isToday: Boolean): String {
    val s = Fmt.dayDate(d).replaceFirstChar { it.titlecase(Locale.ITALY) }
    return if (isToday) "Oggi · $s" else s
}

@Composable
private fun DayCard(
    day: DayBar,
    list: List<Expense>,
    categories: List<Category>,
    catById: Map<Long, Category>,
    isToday: Boolean,
    onEdit: (Long) -> Unit
) {
    val total = list.sumOf { it.amountCents }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = glassColors(),
        border = GlassBorder,
        shape = RoundedCornerShape(16.dp)
    ) {
        // Intestazione del giorno
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NeonDot(day.neon)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    dayLabel(day.date, isToday),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isToday) NeonCyan else MaterialTheme.colorScheme.onSurface
                )
                if (list.isEmpty()) {
                    Text(
                        "Nessuna spesa",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val parts = ArrayList<String>()
                    if (day.neon != Neon.OFF) {
                        parts.add("variabili ${Fmt.money(day.variable)} su ${Fmt.money(maxOf(day.quota, 0L))}")
                    } else {
                        parts.add("variabili ${Fmt.money(day.variable)}")
                    }
                    if (day.fixed > 0) parts.add("fisse ${Fmt.money(day.fixed)}")
                    Text(
                        parts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (list.isNotEmpty()) {
                Text(Fmt.money(total), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }

        if (list.isNotEmpty()) {
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            // Gruppi per categoria, nell'ordine delle categorie
            val groups = list.groupBy { it.categoryId }
            val ordered = categories.filter { groups.containsKey(it.id) }.map { it.id } +
                groups.keys.filter { it !in catById }
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp)) {
                ordered.forEach { catId ->
                    val items = groups[catId] ?: emptyList()
                    val cat = catById[catId]
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryIcon(CategoryStyles.of(cat?.icon ?: ""), size = 28.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            cat?.name ?: "Senza categoria",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            Fmt.money(items.sumOf { it.amountCents }),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    items.forEach { e ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onEdit(e.id) }
                                .padding(start = 38.dp, top = 5.dp, bottom = 5.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                e.description.ifBlank { "Senza descrizione" },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (e.description.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                Fmt.money(e.amountCents),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}
