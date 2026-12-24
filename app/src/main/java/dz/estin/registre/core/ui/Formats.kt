package dz.estin.registre.core.ui

import java.time.DateTimeException
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Server dates (ISO 8601) in French; text that is not a date is shown as received. */
object Formats {
    private val french = Locale.FRENCH
    private val day = DateTimeFormatter.ofPattern("EEE d MMM", french)
    private val longDay = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", french)
    private val dayTime = DateTimeFormatter.ofPattern("d MMM yyyy 'à' HH:mm", french)
    private val schoolZone = ZoneId.of("Africa/Algiers")

    fun day(iso: String): String = parse(iso) { LocalDate.parse(it).format(day).capitalized() }
    fun longDay(iso: String): String = parse(iso) { LocalDate.parse(it).format(longDay).capitalized() }
    fun dateTime(iso: String): String = parse(iso) { OffsetDateTime.parse(it).atZoneSameInstant(schoolZone).format(dayTime) }
    fun hours(value: Double): String =
        (if (value % 1.0 == 0.0) value.toLong().toString() else String.format(french, "%.1f", value)) + " h"

    private inline fun parse(iso: String, format: (String) -> String) = try {
        format(iso)
    } catch (_: DateTimeException) {
        iso
    }

    private fun String.capitalized() = replaceFirstChar { it.titlecase(french) }
}
