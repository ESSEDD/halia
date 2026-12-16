package app.halia.pause

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.design.Announcement
import app.halia.design.AppLook
import app.halia.design.BigNumber
import app.halia.design.Figure
import app.halia.design.Halia
import app.halia.design.HaliaIcon
import app.halia.design.HaliaIconImage
import app.halia.design.HaliaType
import app.halia.design.Label
import app.halia.design.OutlinedPill
import app.halia.design.Title
import app.halia.design.button
import app.halia.domain.pause.PauseRules
import app.halia.domain.pause.PauseRules.Screen
import app.halia.words.duration
import app.halia.words.equivalence

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PauseChips(app: AppLook, time: String?, onWhy: () -> Unit) = FlowRow(
    Modifier.fillMaxWidth(),
    Arrangement.SpaceBetween,
    Arrangement.spacedBy(Halia.small),
    itemVerticalAlignment = Alignment.CenterVertically
) {
    Chip(Modifier) {
        HaliaIconImage(app.outline, null, Modifier.size(20.dp))
        Text(app.name, style = HaliaType.label)
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (time != null) Label(time)
        val why = stringResource(R.string.why_title)
        Chip(Modifier.button(CircleShape, onWhy).semantics { contentDescription = why }) {
            HaliaIconImage(HaliaIcon.INFO, null, Modifier.size(20.dp))
            Text(stringResource(R.string.why), style = HaliaType.label)
        }
    }
}

@Composable
private fun Chip(modifier: Modifier, content: @Composable RowScope.() -> Unit) = Row(
    modifier
        .background(Halia.colors.chip, CircleShape)
        .heightIn(min = 48.dp)
        .padding(start = 12.dp, end = 16.dp),
    Arrangement.spacedBy(8.dp),
    Alignment.CenterVertically,
    content
)

/** Cannot be pressed until the wait is over; meanwhile it says how long is left. */
@Composable
internal fun WaitingPill(
    text: String,
    wait: Wait,
    waiting: Int = R.string.go_in_waiting,
    onClick: () -> Unit
) {
    val seconds by remember(wait) { derivedStateOf { wait.secondsLeft } }
    // For a real hurry. Over the rest, so that nothing moves when it goes away
    if (wait.canSkip && wait.seconds >= SECONDS_WORTH_SKIPPING && seconds > 0) {
        OutlinedPill(stringResource(R.string.go_in_now), wait.onSkip)
    }
    OutlinedPill(
        if (seconds > 0) stringResource(waiting, seconds) else text,
        onClick,
        left = if (wait.seconds == 0) 0f else wait.leftMs() / (wait.seconds * 1_000f)
    )
}

/** Tells TalkBack how the wait goes: at the start, near the end and at the end. */
@Composable
internal fun WaitAnnouncement(wait: Wait) {
    val seconds by remember(wait) { derivedStateOf { wait.secondsLeft } }
    Announcement(
        when {
            seconds == 0 -> stringResource(R.string.spoken_wait_over)
            seconds <= 5 && wait.seconds > 5 -> stringResource(R.string.spoken_five_left)
            else -> stringResource(R.string.spoken_waiting, wait.seconds)
        }
    )
}

/** Cannot be pressed until the wait is over either, but the button beside it says so. */
@Composable
internal fun AfterWaitPill(text: String, wait: Wait, onClick: () -> Unit) {
    val isWaiting by remember(wait) { derivedStateOf { wait.leftMs() > 0 } }
    OutlinedPill(text, onClick, enabled = !isWaiting)
}

@Composable
internal fun EnterButtons(state: PauseState, wait: Wait, onGoIn: (Int?) -> Unit) {
    when {
        state.screen == Screen.TIME_UP -> {
            val minutes = if (state.isTimed) PauseRules.SHORT_MINUTES else null
            val text = if (state.isTimed) R.string.time_up_more else R.string.time_up_go_on
            WaitingPill(stringResource(text), wait, R.string.go_on_waiting) { onGoIn(minutes) }
        }

        !state.isTimed -> WaitingPill(stringResource(R.string.go_in), wait) { onGoIn(null) }

        state.screen == Screen.GREETING ->
            WaitingPill(stringResource(R.string.go_in), wait) { onGoIn(state.minutes) }

        else -> {
            val text = stringResource(R.string.go_in_minutes, state.minutes)
            WaitingPill(text, wait) { onGoIn(state.minutes) }
            if (!state.onlyShort) {
                AfterWaitPill(stringResource(R.string.only_short), wait) {
                    onGoIn(PauseRules.SHORT_MINUTES)
                }
            }
        }
    }
}

@Composable
internal fun MoreVideosButtons(rounds: List<Int>, wait: Wait, onMore: (Int) -> Unit) {
    rounds.forEachIndexed { i, videos ->
        val text = stringResource(R.string.quota_more, videos)
        if (i == 0) {
            WaitingPill(text, wait, R.string.go_on_waiting) { onMore(videos) }
        } else {
            AfterWaitPill(text, wait) { onMore(videos) }
        }
    }
}

/** The hero is what the user has decided; the time is a detail. */
@Composable
internal fun GoodNightText(night: GoodNight) = Column(
    Modifier.padding(start = 4.dp, end = 4.dp, top = 150.dp)
) {
    val res = LocalContext.current.resources
    Title(stringResource(R.string.good_night))
    Text(
        stringResource(R.string.good_night_text),
        Modifier.padding(top = Halia.small),
        Halia.colors.sub,
        style = HaliaType.line
    )
    val unit = pluralStringResource(R.plurals.good_night_times, night.stayedOut)
    BigNumber(
        listOf(Figure("${night.stayedOut}", unit)),
        "${night.stayedOut} $unit",
        Modifier.padding(top = Halia.header)
    )
    Text(
        stringResource(R.string.good_night_stayed_out),
        Modifier.padding(top = 12.dp),
        Halia.colors.sub
    )
    if (night.minutes > 0) {
        val time = res.duration(night.minutes)
        val like = res.equivalence(night.minutes)
        Text(
            if (like == null) {
                stringResource(R.string.good_night_time, time)
            } else {
                stringResource(R.string.good_night_time_like, time, like)
            },
            Modifier.padding(top = Halia.block),
            Halia.colors.sub
        )
    }
}

/** With less than this it would be gone before it could be pressed. */
private const val SECONDS_WORTH_SKIPPING = 4
