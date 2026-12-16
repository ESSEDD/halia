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
import app.halia.words.clock

/** How long the [wait] is in a case, and whether it is this one. */
private class Reason(val name: String, val wait: String, val isNow: Boolean)

/**
 * Why the pause is there and how long it is in each case. Here the filled button only closes the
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
            if (state.hasWait) {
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
    Label(
        when {
            isSchedule -> stringResource(R.string.why_where_schedule)
            state.screen == Screen.HIDDEN -> stringResource(R.string.why_where_app, state.app.name)
            else -> stringResource(R.string.why_where)
        }
    )
    Column(verticalArrangement = Arrangement.spacedBy(Halia.buttons)) {
        OutlinedPill(
            if (isSchedule) {
                stringResource(R.string.adjust_schedules)
            } else {
                stringResource(R.string.adjust_app, state.app.name)
            },
            onAdjust
        )
        FilledPill(stringResource(R.string.got_it), onClose)
    }
}

@Composable
private fun explanation(state: PauseState): AnnotatedString {
    val name = state.app.name
    return when (state.screen) {
        Screen.FOCUS_BLOCK -> styledText(R.string.why_blocked, state.focus?.name.orEmpty(), name)
        Screen.HIDDEN -> styledText(
            R.string.why_hidden,
            LocalContext.current.resources.shortForm(state),
            name
        )
        Screen.QUOTA -> styledText(R.string.why_quota, state.videos, name)
        Screen.TIME_UP -> styledText(R.string.why_time_up, name)
        else -> styledText(R.string.why_opening, state.opensToday.coerceAtLeast(1), name)
    }
}

/** The ones that can happen. The strongest of those in force has made the wait this long. */
private fun Resources.reasons(state: PauseState): List<Reason> {
    val rules = state.rules
    val now = when {
        state.focus != null -> R.string.why_focus
        state.isOverGoal -> R.string.why_over_goal
        state.repeatCount >= 2 -> R.string.why_second
        rules.isNight -> R.string.why_night
        else -> R.string.why_usual
    }
    fun reason(id: Int, wait: String, vararg names: Any) =
        Reason(getString(id, *names), wait, isNow = id == now)

    val overGoal = if (state.isTimed) R.string.why_seconds_short else R.string.why_seconds
    return listOfNotNull(
        reason(R.string.why_usual, getString(R.string.why_seconds, rules.usual)),
        rules.night?.let {
            reason(
                R.string.why_night,
                getString(R.string.why_double),
                clock(it.start),
                clock(it.end)
            )
        },
        reason(
            R.string.why_second,
            getString(R.string.why_seconds_or, rules.second, rules.third)
        ),
        reason(R.string.why_over_goal, getString(overGoal, rules.overGoal)),
        state.focus?.let {
            reason(
                R.string.why_focus,
                getString(R.string.why_focus_seconds, PauseRules.FOCUS_SECONDS),
                it.name
            )
        }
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
            Text(reason.wait, style = if (reason.isNow) HaliaType.button else HaliaType.text)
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
