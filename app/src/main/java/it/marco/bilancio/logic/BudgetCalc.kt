package it.marco.bilancio.logic

import it.marco.bilancio.data.Budget
import it.marco.bilancio.data.Category
import it.marco.bilancio.data.Expense
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class Neon { GREEN, ORANGE, RED, OFF }

enum class PeriodState { NO_BUDGET, NOT_STARTED, ACTIVE, ENDED }

data class Summary(
    val budget: Budget?,
    val state: PeriodState,
    /** Totale speso nel periodo (tutte le categorie). */
    val spent: Long,
    /** Budget meno speso. */
    val residual: Long,
    /** Giorni rimasti, oggi compreso. */
    val daysLeft: Long,
    /** Residuo diviso i giorni rimasti: si aggiorna a ogni spesa. */
    val dailyAvailable: Long,
    /** Quota di oggi calcolata a inizio giornata (al netto delle spese fisse di oggi). */
    val todayQuota: Long,
    /** Spese variabili di oggi: sono quelle che accendono il neon. */
    val todayVariable: Long,
    /** Spese fisse di oggi: riducono il budget ma non accendono il neon. */
    val todayFixed: Long,
    val neon: Neon,
    val perCategory: Map<Long, Long>
)

object BudgetCalc {

    /** Soglia dell'arancione: 80% della quota giornaliera. */
    private const val ORANGE_PERCENT = 80

    fun summary(budget: Budget?, expenses: List<Expense>, categories: List<Category>, today: LocalDate): Summary {
        if (budget == null) {
            return Summary(null, PeriodState.NO_BUDGET, 0L, 0L, 0L, 0L, 0L, 0L, 0L, Neon.OFF, emptyMap())
        }
        val fixedIds = categories.filter { it.fixed }.map { it.id }.toSet()
        val inPeriod = expenses.filter { !it.date.isBefore(budget.start) && !it.date.isAfter(budget.end) }
        val spent = inPeriod.sumOf { it.amountCents }
        val residual = budget.amountCents - spent
        val perCategory = inPeriod.groupBy { it.categoryId }.mapValues { entry -> entry.value.sumOf { it.amountCents } }

        if (today.isBefore(budget.start)) {
            val days = ChronoUnit.DAYS.between(budget.start, budget.end) + 1
            return Summary(budget, PeriodState.NOT_STARTED, spent, residual, days, residual / days, 0L, 0L, 0L, Neon.OFF, perCategory)
        }
        if (today.isAfter(budget.end)) {
            return Summary(budget, PeriodState.ENDED, spent, residual, 0L, 0L, 0L, 0L, 0L, Neon.OFF, perCategory)
        }

        val days = ChronoUnit.DAYS.between(today, budget.end) + 1
        val todayList = inPeriod.filter { it.date == today }
        val todayFixed = todayList.filter { it.categoryId in fixedIds }.sumOf { it.amountCents }
        val todayVariable = todayList.filter { it.categoryId !in fixedIds }.sumOf { it.amountCents }
        val spentBefore = inPeriod.filter { it.date.isBefore(today) }.sumOf { it.amountCents }
        val quota = (budget.amountCents - spentBefore - todayFixed) / days

        val neon = when {
            quota <= 0L -> Neon.RED
            todayVariable > quota -> Neon.RED
            todayVariable * 100 >= quota * ORANGE_PERCENT -> Neon.ORANGE
            else -> Neon.GREEN
        }

        return Summary(
            budget = budget,
            state = PeriodState.ACTIVE,
            spent = spent,
            residual = residual,
            daysLeft = days,
            dailyAvailable = residual / days,
            todayQuota = quota,
            todayVariable = todayVariable,
            todayFixed = todayFixed,
            neon = neon,
            perCategory = perCategory
        )
    }
}
