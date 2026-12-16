package app.halia.pause

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.design.AskScreen
import app.halia.design.BigNumber
import app.halia.design.FilledPill
import app.halia.design.Gap
import app.halia.design.Halia
import app.halia.design.HaliaField
import app.halia.design.OutlinedPill
import app.halia.design.Say
import app.halia.design.Sky
import app.halia.domain.pause.PauseRules
import app.halia.domain.pause.PauseRules.Screen
import app.halia.domain.pause.Purpose
import app.halia.domain.pause.TimeOfDay
import app.halia.words.clock
import app.halia.words.figures
import app.halia.words.spokenDuration

/**
 * The pause, whatever its reason.
 *
 * @param leftMs what is left of the wait: read only where it is shown, because it changes on
 *   every frame.
 * @param answered the answer to start from, [isExplained] with the explanation open: for images.
 */
@Composable
fun PauseScreen(
    state: PauseState,
    time: TimeOfDay,
    leftMs: () -> Long,
    actions: PauseActions,
    answered: Purpose? = null,
    isExplained: Boolean = false
) {
    var purpose by rememberSaveable { mutableStateOf(answered) }
    var isAskingWhy by rememberSaveable { mutableStateOf(isExplained) }
    var isSkipped by rememberSaveable { mutableStateOf(false) }
    val wait = remember(state, leftMs) {
        Wait(state.waitSeconds, { if (isSkipped) 0L else leftMs() }, state.canSkip) {
            isSkipped = true
        }
    }
    Sky {
        // Behind the explanation nothing can be touched, so TalkBack does not go there either
        Box(if (isAskingWhy) Modifier.clearAndSetSemantics {} else Modifier) {
            val onWhy = { isAskingWhy = true }
            val answer = purpose
            when {
                state.screen == Screen.CHALLENGE -> ChallengeContent(state, time, actions, onWhy)
                answer == null -> Asking(state, time, wait, actions, onWhy) { purpose = it }
                else -> GoingIn(state, answer, wait, actions, onWhy)
            }
            if (state.waitSeconds > 0) WaitAnnouncement(wait)
        }
        if (isAskingWhy) WhySheet(state, actions.onAdjust) { isAskingWhy = false }
    }
}

@Composable
private fun Asking(
    state: PauseState,
    time: TimeOfDay,
    wait: Wait,
    actions: PauseActions,
    onWhy: () -> Unit,
    onPurpose: (Purpose) -> Unit
) {
    val res = LocalContext.current.resources
    PauseLayout(state, onWhy, buttons = {
        when {
            state.screen == Screen.FOCUS_BLOCK -> Unit

            state.screen == Screen.HIDDEN ->
                OutlinedPill(stringResource(R.string.adjust_app, state.app.name), actions.onAdjust)

            state.screen == Screen.QUOTA ->
                MoreVideosButtons(state.moreVideos, wait, actions.onMoreVideos)

            state.screen == Screen.QUESTION && state.isTimed ->
                state.purposes.forEach { purpose ->
                    OutlinedPill(stringResource(purpose.answer), { onPurpose(purpose) })
                }

            else -> EnterButtons(state, wait, actions.onGoIn)
        }
        FilledPill(wayOut(state), actions.onLeave)
    }) {
        Say(res.context(state, time), res.title(state))
        res.details(state).forEach {
            Text(it, Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp), Halia.colors.sub)
        }
        if (state.screen == Screen.WAIT) {
            // It is for the user to think: Halia does not keep it
            var looking by rememberSaveable { mutableStateOf("") }
            HaliaField(
                stringResource(R.string.wait_field),
                looking,
                { looking = it },
                Modifier.padding(top = Halia.block),
                stringResource(R.string.wait_placeholder)
            )
        }
    }
}

@Composable
private fun wayOut(state: PauseState) = when (state.screen) {
    Screen.GREETING -> stringResource(R.string.greeting_out)

    Screen.QUESTION, Screen.WAIT, Screen.CHALLENGE -> stringResource(R.string.stay_out)

    Screen.HIDDEN -> stringResource(
        R.string.leave_app,
        LocalContext.current.resources.shortForm(state)
    )

    Screen.FOCUS_BLOCK, Screen.QUOTA, Screen.TIME_UP ->
        stringResource(R.string.leave_app, state.app.name)
}

/** After the answer: for how long. */
@Composable
private fun GoingIn(
    state: PauseState,
    purpose: Purpose,
    wait: Wait,
    actions: PauseActions,
    onWhy: () -> Unit
) {
    val res = LocalContext.current.resources
    val minutes = minOf(purpose.minutes, state.minutes)
    PauseLayout(state, onWhy, buttons = {
        WaitingPill(stringResource(R.string.go_in), wait) { actions.onGoIn(minutes) }
        if (minutes > PauseRules.SHORT_MINUTES) {
            AfterWaitPill(stringResource(R.string.only_short), wait) {
                actions.onGoIn(PauseRules.SHORT_MINUTES)
            }
        }
        FilledPill(stringResource(R.string.stay_out), actions.onLeave)
    }) {
        Say(stringResource(purpose.context), res.goingIn(state))
        Column(Modifier.padding(start = 4.dp, end = 4.dp, top = Halia.block)) {
            BigNumber(res.figures(minutes), res.spokenDuration(minutes))
            Text(
                stringResource(R.string.until_time, clock(state.now.plusMinutes(minutes.toLong()))),
                Modifier.padding(top = 12.dp),
                Halia.colors.sub
            )
        }
    }
}

/** Always the same places: the app and the explanation at the top, the buttons at the bottom. */
@Composable
internal fun PauseLayout(
    state: PauseState,
    onWhy: () -> Unit,
    buttons: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) = AskScreen(buttons, Modifier.imePadding()) {
    PauseChips(state.app, clock(state.now).takeIf { state.isNight }, onWhy)
    Gap(Halia.header)
    content()
}

/** After deciding not to go in, late at night. */
@Composable
fun GoodNightScreen(night: GoodNight, onClose: () -> Unit) = Sky {
    AskScreen({ FilledPill(stringResource(R.string.close), onClose) }) { GoodNightText(night) }
}
