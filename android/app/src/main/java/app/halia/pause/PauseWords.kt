package app.halia.pause

import android.content.res.Resources
import app.halia.AppTargets
import app.halia.R
import app.halia.domain.pause.Challenge
import app.halia.domain.pause.PauseRules.Screen
import app.halia.domain.pause.Purpose
import app.halia.domain.pause.TimeOfDay
import app.halia.wait.shortFormName
import app.halia.words.clock
import app.halia.words.duration
import app.halia.words.equivalence
import app.halia.words.hidden
import java.time.LocalTime

/** The small line over the title. */
internal fun Resources.context(state: PauseState, time: TimeOfDay): String = when (state.screen) {
    Screen.FOCUS_BLOCK -> getString(R.string.blocked, state.focus?.name.orEmpty())

    Screen.HIDDEN -> hidden(shortFormName(state.app.packageName))

    Screen.QUOTA -> getString(R.string.quota_spent)

    Screen.TIME_UP -> getString(R.string.time_up)

    Screen.GREETING -> getString(
        when (time) {
            TimeOfDay.MORNING -> R.string.good_morning
            TimeOfDay.AFTERNOON, TimeOfDay.SUNSET -> R.string.good_afternoon
            TimeOfDay.NIGHT -> R.string.good_evening
        }
    )

    Screen.WAIT, Screen.QUESTION -> timeToday(state.opensToday.coerceAtLeast(1))

    Screen.CHALLENGE -> {
        val opens = getString(R.string.time_today, state.opensToday.coerceAtLeast(1))
        if (state.isNight) getString(nightHour(state.now)) + separator + opens else opens
    }
}

private val Resources.separator get() = getString(R.string.separator)

private fun nightHour(now: LocalTime): Int = when (now.hour) {
    22, 23 -> R.string.night_before
    0 -> R.string.night_after
    in 1..5 -> R.string.night_late
    else -> R.string.night_any
}

/** "Tercera vez hoy". */
private fun Resources.timeToday(opens: Int): String =
    getStringArray(R.array.times_today).getOrNull(opens - 1)
        ?: getString(R.string.time_today, opens)

internal fun Resources.title(state: PauseState): String {
    val name = state.app.name
    return when (state.screen) {
        Screen.FOCUS_BLOCK ->
            getString(R.string.blocked_title, name, clock(state.focus?.end ?: 0))

        Screen.HIDDEN -> getString(
            if (isInstagram(state)) R.string.reels_title else R.string.shorts_title
        )

        Screen.QUOTA -> getString(R.string.quota_title, state.videos)

        Screen.TIME_UP -> getString(R.string.time_up_title, name)

        Screen.GREETING -> getString(R.string.greeting, name)

        Screen.WAIT -> getString(R.string.wait_question)

        Screen.CHALLENGE -> getString(
            when (Challenge.of(state.opensToday)) {
                Challenge.WORD -> R.string.challenge_word
                Challenge.PURPOSE -> R.string.challenge_purpose
            }
        )

        // One question and then another, so that they do not become part of the furniture
        Screen.QUESTION -> getStringArray(R.array.questions).let { it[state.opensToday % it.size] }
    }
}

/** What is said under the title, in paragraphs. */
internal fun Resources.details(state: PauseState): List<String> = when (state.screen) {
    Screen.FOCUS_BLOCK -> listOf(getString(R.string.blocked_text))

    Screen.HIDDEN ->
        listOf(getString(if (isInstagram(state)) R.string.reels_text else R.string.shorts_text))

    Screen.QUOTA ->
        listOfNotNull(getString(R.string.quota_none).takeIf { state.moreVideos.isEmpty() })

    Screen.TIME_UP, Screen.WAIT -> listOfNotNull(minutesHere(state.minutesToday), limit(state))

    Screen.GREETING, Screen.QUESTION -> listOfNotNull(limit(state))

    Screen.CHALLENGE -> emptyList()
}

/** "Reels", "Shorts". */
internal fun Resources.shortForm(state: PauseState) =
    getString(shortFormName(state.app.packageName))

private fun isInstagram(state: PauseState) = state.app.packageName == AppTargets.INSTAGRAM

private fun Resources.minutesHere(minutes: Int): String? {
    if (minutes == 0) return null
    val like = equivalence(minutes)
    return if (like == null) {
        getString(R.string.wait_minutes, duration(minutes))
    } else {
        getString(R.string.wait_minutes_like, duration(minutes), like)
    }
}

private fun Resources.limit(state: PauseState): String? = when {
    state.focus != null ->
        getString(R.string.wait_focus, state.focus.name, clock(state.focus.end))

    state.isOverGoal && state.isTimed -> getString(R.string.wait_over_goal, state.app.name)

    else -> null
}

internal val Purpose.answer: Int
    get() = when (this) {
        Purpose.MESSAGE -> R.string.purpose_message
        Purpose.FRIENDS -> R.string.purpose_friends
        Purpose.SOMETHING -> R.string.purpose_something
        Purpose.NOTHING -> R.string.purpose_nothing
    }

internal val Purpose.context: Int
    get() = when (this) {
        Purpose.MESSAGE -> R.string.for_message
        Purpose.FRIENDS -> R.string.for_friends
        Purpose.SOMETHING -> R.string.for_something
        Purpose.NOTHING -> R.string.for_nothing
    }

/** "Sin Reels ni Explorar. Te aviso al acabar." */
internal fun Resources.goingIn(state: PauseState): String {
    val hidden = listOfNotNull(
        shortForm(state).takeIf { state.settings.blockShortForm },
        getString(R.string.explore).takeIf { state.settings.blockExplore }
    )
    return when (hidden.size) {
        0 -> getString(R.string.tell_you)
        1 -> getString(R.string.without_tell_you, hidden.single())
        else -> getString(R.string.without_both_tell_you, hidden[0], hidden[1])
    }
}
