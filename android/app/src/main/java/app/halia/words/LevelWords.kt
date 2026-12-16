package app.halia.words

import app.halia.R
import app.halia.domain.pause.Level

/** "Equilibrado". */
internal val Level.title: Int
    get() = when (this) {
        Level.GENTLE -> R.string.level_gentle
        Level.BALANCED -> R.string.level_balanced
        Level.FIRM -> R.string.level_firm
    }

/** The same inside a sentence: "equilibrado". */
internal val Level.inside: Int
    get() = when (this) {
        Level.GENTLE -> R.string.level_gentle_inside
        Level.BALANCED -> R.string.level_balanced_inside
        Level.FIRM -> R.string.level_firm_inside
    }

/** What happens in it along the day. */
internal fun Level.text(hasNight: Boolean): Int = when (this) {
    Level.GENTLE -> R.string.level_gentle_text

    Level.BALANCED ->
        if (hasNight) R.string.level_balanced_text_night else R.string.level_balanced_text

    Level.FIRM -> R.string.level_firm_text
}
