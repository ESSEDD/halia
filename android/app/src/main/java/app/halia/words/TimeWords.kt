package app.halia.words

import android.content.res.Resources
import app.halia.R
import app.halia.design.Figure
import app.halia.domain.story.Equivalence
import app.halia.domain.story.Equivalence.Measure
import app.halia.domain.story.Equivalence.Precision

/** The large figure: "1 h 10 min", or "45 min". */
fun Resources.figures(minutes: Int): List<Figure> {
    val rest = Figure("${minutes % 60}", getString(R.string.unit_minutes))
    val hours = minutes / 60
    return if (hours == 0) {
        listOf(rest)
    } else {
        listOf(Figure("$hours", getString(R.string.unit_hours)), rest)
    }
}

/** In a list: "45 min", "4 h 05". */
fun Resources.duration(minutes: Int): String = if (minutes < 60) {
    getString(R.string.duration_minutes, minutes)
} else {
    getString(R.string.duration_hours, minutes / 60, minutes % 60)
}

/** For a screen reader: "1 hora 10 minutos". */
fun Resources.spokenDuration(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    val spokenHours = getQuantityString(R.plurals.spoken_hours, hours, hours)
    val spokenRest = getQuantityString(R.plurals.spoken_minutes, rest, rest)
    return when {
        hours == 0 -> spokenRest
        rest == 0 -> spokenHours
        else -> "$spokenHours $spokenRest"
    }
}

/** What [minutes] are like: "un capítulo y medio de serie". Null when they are very few. */
fun Resources.equivalence(minutes: Int): String? {
    val felt = Equivalence.of(minutes) ?: return null
    val amount = when (felt.measure) {
        Measure.EPISODE -> getStringArray(R.array.episodes)[felt.halves - 1]
        Measure.FILM -> getStringArray(R.array.films)[felt.halves - 1]
        Measure.WORKDAY -> workdays(felt.halves)
    }
    return when (felt.precision) {
        Precision.ALMOST -> getString(R.string.almost, amount)
        Precision.ABOUT -> amount
        Precision.MORE_THAN -> getString(R.string.more_than, amount)
    }
}

private fun Resources.workdays(halves: Int): String {
    val few = getStringArray(R.array.workdays)
    return when {
        halves <= few.size -> few[halves - 1]
        halves % 2 == 0 -> getString(R.string.workdays, halves / 2)
        else -> getString(R.string.workdays_and_half, halves / 2)
    }
}
