package it.marco.bilancio.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.marco.bilancio.data.Category
import it.marco.bilancio.logic.BudgetCalc
import it.marco.bilancio.logic.DayBar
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
    onArchive: () -> Unit,
    onDaily: (budgetId: Long, focus: LocalDate?) -> Unit
) {
    val v = model.version
    val today = LocalDate.now()
    val categories = remember(v) { model.db.categories() }
    val budget = remember(v) { model.db.currentBudget() }
    val expenses = remember(v) { budget?.let { model.db.expensesBetween(it.start, it.end) } ?: emptyList() }
    val s = remember(v, today) { BudgetCalc.summary(budget, expenses, categories, today) }
    val week = remember(v, today) {
        val recent = model.db.expensesBetween(today.minusDays(6), today)
        val all = (expenses + recent).distinctBy { it.id }
        BudgetCalc.lastDays(budget, all, categories, today)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            AppBar("Bilancio") {
                if (budget != null) {
                    IconButton(onClick = { onDaily(budget.id, null) }) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = "Giorno per giorno")
                    }
                }
                IconButton(onClick = onBudget) { Icon(Icons.Filled.AccountBalanceWallet, contentDescription = "Budget") }
                IconButton(onClick = onCategories) { Icon(Icons.Filled.Category, contentDescription = "Categorie") }
                IconButton(onClick = onArchive) { Icon(Icons.Filled.Archive, contentDescription = "Archivio") }
            }
        },
        floatingActionButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FloatingActionButton(
                    onClick = onVoice,
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ) { Icon(Icons.Filled.Mic, contentDescription = "Spesa a voce") }
                FloatingActionButton(
                    onClick = onAdd,
                    shape = RoundedCornerShape(18.dp),
                    containerColor = NeonCyan,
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
            if (budget != null) {
                item { ChartsRow(s, categories, week) { d -> onDaily(budget.id, d) } }
            }
            item {
                Text(
                    "Spese per categoria",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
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
    Card(modifier = Modifier.fillMaxWidth(), colors = glassColors(), border = GlassBorder, shape = RoundedCornerShape(20.dp)) {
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
                    Text(
                        label,
                        style = MaterialTheme.typography.titleLarge.merge(
                            TextStyle(shadow = Shadow(color = color.copy(alpha = 0.8f), blurRadius = 18f))
                        ),
                        color = color,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    InfoRow(
                        "Speso oggi",
                        "${Fmt.money(s.todayVariable)} su ${Fmt.money(maxOf(s.todayQuota, 0L))}",
                        color
                    )
                    if (s.todayFixed > 0) {
                        InfoRow("Spese fisse oggi (escluse dal neon)", Fmt.money(s.todayFixed))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Disponibile al giorno",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AnimatedMoney(
                            s.dailyAvailable,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (s.dailyAvailable < 0) NeonRed else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Color.White.copy(alpha = 0.08f))
                    BudgetBar(s.spent, b.amountCents, s.elapsedFraction, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    InfoRow("Residuo budget", "${Fmt.money(s.residual)} su ${Fmt.money(b.amountCents)}", if (s.residual < 0) NeonRed else null)
                    InfoRow("Giorni rimasti", "${s.daysLeft} (fino al ${Fmt.shortDate(b.end)})")
                }
            }
        }
    }
}

@Composable
private fun ChartsRow(s: Summary, categories: List<Category>, week: List<DayBar>, onDayClick: (LocalDate) -> Unit) {
    val slices = categories.map { c -> CategoryStyles.of(c.icon).color to (s.perCategory[c.id] ?: 0L) }
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            colors = glassColors(),
            border = GlassBorder,
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Per categoria",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                DonutChart(slices, s.spent)
            }
        }
        Card(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            colors = glassColors(),
            border = GlassBorder,
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Text(
                    "Ultimi 7 giorni · tocca un giorno",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                WeekBars(week, onDayClick = onDayClick)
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
fun CategoryRow(c: Category, total: Long, onClick: () -> Unit) {
    val style = CategoryStyles.of(c.icon)
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = glassColors(),
        border = GlassBorder,
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryIcon(style)
            Spacer(Modifier.width(12.dp))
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
            AnimatedMoney(
                total,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (total > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
