package app.halia.words

import android.content.res.Resources
import app.halia.R
import app.halia.data.settings.FocusSchedule
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

private const val EVERY_DAY = 0b1111111
private const val WORKDAYS = 0b0011111
private const val WEEKEND = 0b1100000

/** "De lunes a viernes, de 9:00 a 14:00". */
fun Resources.hours(schedule: FocusSchedule): String =
    getString(R.string.schedule_when, days(schedule), clock(schedule.start), clock(schedule.end))

private fun Resources.days(schedule: FocusSchedule): String = when (schedule.days) {
    EVERY_DAY -> getString(R.string.schedule_every_day)
    WORKDAYS -> getString(R.string.schedule_workdays)
    WEEKEND -> getString(R.string.schedule_weekend)
    else -> listing(
        DayOfWeek.entries.filter { schedule.hasDay(it.ordinal) }.map { dayName(it, TextStyle.FULL) }
    ).replaceFirstChar { it.uppercase() }
}

/** "lunes" or, in [TextStyle.NARROW], "L". */
fun Resources.dayName(day: DayOfWeek, style: TextStyle): String =
    day.getDisplayName(style, Locale.forLanguageTag(getString(R.string.locale)))
