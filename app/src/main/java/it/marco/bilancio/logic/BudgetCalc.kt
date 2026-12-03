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
    val perCategory: Map<Long, Long>,
    /** Frazione del periodo già trascorsa (0..1), oggi compreso. */
    val elapsedFraction: Float = 0f
)

/** Spesa variabile di un giorno e colore del neon di quel giorno. */
data class DayBar(
    val date: LocalDate,
    val variable: Long,
    val neon: Neon,
    /** Quota di quel giorno calcolata a inizio giornata (0 se fuori periodo). */
    val quota: Long = 0L,
    /** Spese fisse di quel giorno. */
    val fixed: Long = 0L
)

object BudgetCalc {

    /** Soglia dell'arancione: 80% della quota giornaliera. */
    private const val ORANGE_PERCENT = 80

    fun summary(budget: Budget?, expenses: List<Expense>, categories: List<Category>, today: LocalDate): Summary {
        if (budget == null) {
            return Summary(null, PeriodState.NO_BUDGET, 0L, 0L, 0L, 0L, 0L, 0L, 0L, Neon.OFF, emptyMap(), 0f)
        }
        val fixedIds = categories.filter { it.fixed }.map { it.id }.toSet()
        val inPeriod = expenses.filter { !it.date.isBefore(budget.start) && !it.date.isAfter(budget.end) }
        val spent = inPeriod.sumOf { it.amountCents }
        val residual = budget.amountCents - spent
        val perCategory = inPeriod.groupBy { it.categoryId }.mapValues { entry -> entry.value.sumOf { it.amountCents } }

        if (today.isBefore(budget.start)) {
            val days = ChronoUnit.DAYS.between(budget.start, budget.end) + 1
            return Summary(budget, PeriodState.NOT_STARTED, spent, residual, days, residual / days, 0L, 0L, 0L, Neon.OFF, perCategory, 0f)
        }
        if (today.isAfter(budget.end)) {
            return Summary(budget, PeriodState.ENDED, spent, residual, 0L, 0L, 0L, 0L, 0L, Neon.OFF, perCategory, 1f)
        }

        val days = ChronoUnit.DAYS.between(today, budget.end) + 1
        val todayList = inPeriod.filter { it.date == today }
        val todayFixed = todayList.filter { it.categoryId in fixedIds }.sumOf { it.amountCents }
        val todayVariable = todayList.filter { it.categoryId !in fixedIds }.sumOf { it.amountCents }
        val spentBefore = inPeriod.filter { it.date.isBefore(today) }.sumOf { it.amountCents }
        val quota = (budget.amountCents - spentBefore - todayFixed) / days

        val neon = neonFor(quota, todayVariable)
        val totalDays = ChronoUnit.DAYS.between(budget.start, budget.end) + 1
        val elapsed = ChronoUnit.DAYS.between(budget.start, today) + 1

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
            perCategory = perCategory,
            elapsedFraction = elapsed.toFloat() / totalDays.toFloat()
        )
    }

    private fun neonFor(quota: Long, variable: Long): Neon = when {
        quota <= 0L -> Neon.RED
        variable > quota -> Neon.RED
        variable * 100 >= quota * ORANGE_PERCENT -> Neon.ORANGE
        else -> Neon.GREEN
    }

    /** Gli ultimi [n] giorni fino a oggi, con la spesa variabile e il colore del neon di ciascun giorno. */
    fun lastDays(budget: Budget?, expenses: List<Expense>, categories: List<Category>, today: LocalDate, n: Int = 7): List<DayBar> =
        days(budget, expenses, categories, today.minusDays((n - 1).toLong()), today)

    /** Un DayBar per ogni giorno da [from] a [to] (ordine crescente). */
    fun days(budget: Budget?, expenses: List<Expense>, categories: List<Category>, from: LocalDate, to: LocalDate): List<DayBar> {
        val fixedIds = categories.filter { it.fixed }.map { it.id }.toSet()
        val byDay = expenses.groupBy { it.date }
        val result = ArrayList<DayBar>()
        var d = from
        while (!d.isAfter(to)) {
            val ofDay = byDay[d] ?: emptyList()
            val variable = ofDay.filter { it.categoryId !in fixedIds }.sumOf { it.amountCents }
            val fixed = ofDay.filter { it.categoryId in fixedIds }.sumOf { it.amountCents }
            if (budget == null || d.isBefore(budget.start) || d.isAfter(budget.end)) {
                result.add(DayBar(d, variable, Neon.OFF, 0L, fixed))
            } else {
                val spentBefore = expenses
                    .filter { !it.date.isBefore(budget.start) && it.date.isBefore(d) }
                    .sumOf { it.amountCents }
                val daysLeft = ChronoUnit.DAYS.between(d, budget.end) + 1
                val quota = (budget.amountCents - spentBefore - fixed) / daysLeft
                result.add(DayBar(d, variable, neonFor(quota, variable), quota, fixed))
            }
            d = d.plusDays(1)
        }
        return result
    }
}
