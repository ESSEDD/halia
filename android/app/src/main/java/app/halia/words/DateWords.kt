package app.halia.words

import android.content.res.Resources
import app.halia.R
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.util.Locale

/** "17:05". */
fun clock(time: TemporalAccessor): String = CLOCK.format(time)

/** A day may end at 24:00, which is 0:00. */
fun clock(minuteOfDay: Int): String = clock(LocalTime.MIN.plusMinutes(minuteOfDay.toLong()))

private val CLOCK = DateTimeFormatter.ofPattern("H:mm", Locale.ROOT)

/** "domingo, 13 dic". */
fun Resources.longDate(date: LocalDate): String = dated(R.string.date_long, date)

/** "7–13 dic", or "28 nov – 4 dic". */
fun Resources.dateRange(first: LocalDate, last: LocalDate): String = if (first.month ==
    last.month
) {
    getString(R.string.dates_same_month, first.dayOfMonth, dated(R.string.date_short, last))
} else {
    val start = dated(R.string.date_short, first)
    getString(R.string.dates, start, dated(R.string.date_short, last))
}

private fun Resources.dated(pattern: Int, date: LocalDate): String {
    val locale = Locale.forLanguageTag(getString(R.string.locale))
    return DateTimeFormatter.ofPattern(getString(pattern), locale).format(date).replace(".", "")
}

/** "Instagram, TikTok y X". */
fun Resources.listing(names: List<String>): String = if (names.size < 2) {
    names.joinToString()
} else {
    getString(R.string.and, names.dropLast(1).joinToString(), names.last())
}
