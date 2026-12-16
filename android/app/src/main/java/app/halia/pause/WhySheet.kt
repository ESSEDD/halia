package app.halia.pause

import android.content.res.Resources
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.design.FilledPill
import app.halia.design.Halia
import app.halia.design.HaliaType
import app.halia.design.Label
import app.halia.design.OutlinedPill
import app.halia.design.Title
import app.halia.design.bottomPadding
import app.halia.design.styledText
import app.halia.design.topPadding
import app.halia.domain.pause.PauseRules
import app.halia.domain.pause.PauseRules.Screen
import app.halia.domain.shortform.ShortFormRules
import app.halia.domain.usage.HaliaDay
import app.halia.words.clock
import app.halia.words.inside

/** What there is ([what]) in a part of the day ([name]), and whether it is this one. */
private class Reason(val name: String, val what: String, val isNow: Boolean)

/**
 * Why the pause is there and how it grows along the day. Here the filled button only closes the
 * explanation: the way out is still underneath.
 */
@Composable
internal fun WhySheet(state: PauseState, onAdjust: () -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val colors = Halia.colors
    val title = stringResource(R.string.why_title)
    Box(
        Modifier
            .fillMaxSize()
            .background(colors.scrim)
            .pointerInput(Unit) { detectTapGestures { onClose() } }
            .padding(top = topPadding()),
        Alignment.BottomCenter
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .semantics { paneTitle = title }
                .pointerInput(Unit) { detectTapGestures {} }
                .background(colors.sheet, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = bottomPadding()),
            Arrangement.spacedBy(16.dp)
        ) {
            Box(
                Modifier
                    .size(44.dp, 5.dp)
                    .background(colors.track, CircleShape)
                    .align(Alignment.CenterHorizontally)
            )
            Title(title)
            Text(explanation(state), color = colors.sub)
            if (state.isByLevel) {
                Column(verticalArrangement = Arrangement.spacedBy(Halia.small)) {
                    LocalContext.current.resources.reasons(state).forEach { ReasonRow(it) }
                }
            }
            WhereToChange(state, onAdjust, onClose)
        }
    }
}

@Composable
private fun WhereToChange(state: PauseState, onAdjust: () -> Unit, onClose: () -> Unit) {
    val isSchedule = state.focus != null && state.screen != Screen.HIDDEN
    val name = state.app.name
    Label(
        when {
            isSchedule -> stringResource(R.string.why_where_schedule)

            state.isByLevel ->
                stringResource(R.string.why_where_level, stringResource(state.level.inside), name)

            else -> stringResource(R.string.why_where_app, name)
        }
    )
    Column(verticalArrangement = Arrangement.spacedBy(Halia.buttons)) {
        OutlinedPill(
            if (isSchedule) {
                stringResource(R.string.adjust_schedules)
            } else {
                stringResource(R.string.adjust_app, name)
            },
            onAdjust
        )
        FilledPill(stringResource(R.string.got_it), onClose)
    }
}

@Composable
private fun explanation(state: PauseState): AnnotatedString {
    val name = state.app.name
    val opens = state.opensToday.coerceAtLeast(1)
    val schedule = state.focus
    return when (state.screen) {
        Screen.FOCUS_BLOCK -> styledText(R.string.why_blocked, schedule?.name.orEmpty(), name)

        Screen.HIDDEN -> whyHidden(state)

        Screen.QUOTA -> styledText(R.string.why_quota, state.videos, name)

        Screen.TIME_UP -> styledText(R.string.why_time_up, name)

        Screen.GREETING -> styledText(R.string.why_greeting, opens, name)

        Screen.QUESTION -> styledText(R.string.why_question, opens, name)

        Screen.WAIT -> if (schedule != null) {
            styledText(R.string.why_schedule, schedule.name, PauseRules.FOCUS_SECONDS)
        } else {
            styledText(R.string.why_wait, opens, name, state.level.waitFrom ?: opens)
        }

        Screen.CHALLENGE -> if (state.isNight && state.night != null) {
            styledText(
                R.string.why_challenge_night,
                opens,
                name,
                clock(state.night.start),
                clock(state.night.end)
            )
        } else {
            styledText(R.string.why_challenge, opens, name, state.level.challengeFrom ?: opens)
        }
    }
}

@Composable
private fun whyHidden(state: PauseState): AnnotatedString {
    val shortForm = LocalContext.current.resources.shortForm(state)
    val name = state.app.name
    if (!state.settings.shortFormQuota) return styledText(R.string.why_hidden, shortForm, name)
    val back = clock(HaliaDay.START_HOUR * 60)
    return styledText(R.string.why_short_quota, ShortFormRules.QUOTA_MINUTES, shortForm, name, back)
}

private fun Resources.reasons(state: PauseState): List<Reason> = state.level.steps.map { step ->
    val to = step.to
    val opens = when {
        to == step.from -> getString(R.string.why_open, step.from)
        to == null -> getString(R.string.why_opens_from, step.from)
        else -> getString(R.string.why_opens, step.from, to)
    }
    val night = state.night.takeIf { step.screen == Screen.CHALLENGE }
    Reason(
        if (night == null) {
            opens
        } else {
            getString(R.string.why_or_night, opens, clock(night.start), clock(night.end))
        },
        getString(
            when (step.screen) {
                Screen.GREETING -> R.string.step_greeting
                Screen.QUESTION -> R.string.step_question
                Screen.WAIT -> R.string.step_wait
                else -> R.string.step_challenge
            }
        ),
        isNow = step.screen == state.screen
    )
}

@Composable
private fun ReasonRow(reason: Reason) {
    val colors = Halia.colors
    val frame = if (reason.isNow) {
        Modifier
            .border(1.5.dp, colors.ink, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 11.dp)
    } else {
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
    }
    Row(
        Modifier.fillMaxWidth().then(frame).semantics(mergeDescendants = true) {},
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Label(reason.name)
            Text(reason.what, style = if (reason.isNow) HaliaType.button else HaliaType.text)
        }
        if (reason.isNow) {
            Text(
                stringResource(R.string.why_now),
                Modifier
                    .background(colors.solid, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                colors.onSolid,
                style = HaliaType.label
            )
        }
    }
}
