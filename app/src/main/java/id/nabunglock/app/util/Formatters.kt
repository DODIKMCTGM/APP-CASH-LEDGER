package id.nabunglock.app.util

import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formatters {
    private val idLocale = Locale("id", "ID")
    private val currencyFormat = NumberFormat.getInstance(idLocale)
    private val fullDateFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", idLocale)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", idLocale)

    fun rupiah(amount: Long): String = "Rp${currencyFormat.format(amount)}"

    /**
     * Membersihkan input nominal seperti "Rp10.000", "10,000", atau "10 000" menjadi Long (10000L).
     */
    fun parseRupiahInput(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val digitsOnly = raw.filter { it.isDigit() }
        return digitsOnly.toLongOrNull() ?: 0L
    }

    fun fullDate(date: LocalDate): String = date.format(fullDateFormatter)

    fun shortDate(isoDate: String): String = try {
        LocalDate.parse(isoDate).format(shortDateFormatter)
    } catch (_: Exception) {
        isoDate
    }

    fun todayIso(): String = LocalDate.now().toString()
}
