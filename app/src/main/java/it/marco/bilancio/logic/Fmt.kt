package it.marco.bilancio.logic

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object Fmt {
    private val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ITALY)
    private val SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM", Locale.ITALY)
    private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE dd/MM/yyyy", Locale.ITALY)

    fun money(cents: Long): String =
        NumberFormat.getCurrencyInstance(Locale.ITALY).format(BigDecimal.valueOf(cents, 2))

    fun date(d: LocalDate): String = d.format(DATE)

    fun shortDate(d: LocalDate): String = d.format(SHORT)

    fun dayDate(d: LocalDate): String = d.format(DAY)

    /** 1250 -> "12,50" */
    fun centsToInput(cents: Long): String = BigDecimal.valueOf(cents, 2).toPlainString().replace('.', ',')

    /** "12,50" / "12.50" / "1.200,00" -> centesimi; null se non valido. */
    fun parseCents(input: String): Long? {
        var t = input.trim().replace("€", "").replace(" ", "")
        if (t.isEmpty()) return null
        if (t.contains(',')) t = t.replace(".", "").replace(',', '.')
        return try {
            BigDecimal(t).setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()
        } catch (e: Exception) {
            null
        }
    }
}
