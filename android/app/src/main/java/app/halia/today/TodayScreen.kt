package app.halia.today

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.design.Axis
import app.halia.design.BigNumber
import app.halia.design.DataCard
import app.halia.design.DotColumns
import app.halia.design.FilledPill
import app.halia.design.Gap
import app.halia.design.Halia
import app.halia.design.HaliaCard
import app.halia.design.HaliaIcon
import app.halia.design.HaliaIconImage
import app.halia.design.HaliaType
import app.halia.design.KeyDot
import app.halia.design.Label
import app.halia.design.Legend
import app.halia.design.LegendRows
import app.halia.design.ScreenHeader
import app.halia.design.ScrollingScreen
import app.halia.design.SplitBar
import app.halia.domain.history.DaySummary
import app.halia.domain.usage.HaliaDay
import app.halia.words.clock
import app.halia.words.duration
import app.halia.words.equivalence
import app.halia.words.figures
import app.halia.words.goalLine
import app.halia.words.longDate
import app.halia.words.spokenDuration

/** The day at a glance: how much, in what and when. */
@Composable
fun TodayScreen(state: TodayState, onTurnOn: () -> Unit) {
    val res = LocalContext.current.resources
    ScrollingScreen {
        val day = res.longDate(HaliaDay.of(state.now))
        ScreenHeader(
            stringResource(R.string.today_title),
            stringResource(R.string.today_detail, day, clock(state.now))
        )
        if (state.stopped != null) StoppedCard(state.stopped, state, onTurnOn)
        Hero(state)
        if (state.apps.isNotEmpty()) WhereCard(state)
        if (state.day.any { it.isNotEmpty() }) DayCard(state)
    }
}

@Composable
private fun Hero(state: TodayState) = Column(
    Modifier.padding(start = 4.dp, end = 4.dp, top = 24.dp)
) {
    val res = LocalContext.current.resources
    BigNumber(res.figures(state.minutes), res.spokenDuration(state.minutes))
    Gap(4.dp)
    res.equivalence(state.minutes)?.let { Text(it, color = Halia.colors.sub) }
    if (state.stopped == null) {
        Text(res.goalLine(state), Modifier.padding(top = 6.dp), style = HaliaType.line)
    } else {
        Label(res.missingTime(state.stopped, state), Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun StoppedCard(stopped: Stopped, state: TodayState, onTurnOn: () -> Unit) = HaliaCard(
    Modifier.padding(top = 20.dp),
    PaddingValues(horizontal = 18.dp, vertical = 14.dp)
) {
    Row(
        Modifier.semantics(mergeDescendants = true) { heading() },
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically
    ) {
        HaliaIconImage(HaliaIcon.PAUSED, null, Modifier.size(22.dp))
        Text(
            LocalContext.current.resources.stoppedSince(stopped, state),
            style = HaliaType.button
        )
    }
    Text(stringResource(R.string.stopped_text), color = Halia.colors.sub)
    Gap(10.dp)
    FilledPill(stringResource(R.string.stopped_action), onTurnOn, minHeight = 48.dp)
    Label(
        stringResource(R.string.stopped_help),
        Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)
    )
}

@Composable
private fun WhereCard(state: TodayState) = DataCard(
    stringResource(R.string.today_where),
    AnnotatedString(
        if (state.goalMinutes == 0) {
            ""
        } else {
            stringResource(R.string.today_of_goal, state.minutesWithGoal, state.goalMinutes)
        }
    )
) {
    val res = LocalContext.current.resources
    val apps = state.apps.map {
        stringResource(R.string.app_and_time, it.app.name, res.spokenDuration(it.minutes))
    }
    val total = res.spokenDuration(state.minutes)
    SplitBar(
        state.apps.map { it.app.color to it.minutes },
        stringResource(R.string.today_where_spoken, total, apps.joinToString())
    )
    LegendRows(
        state.apps.map { (app, minutes, goal) ->
            val before = if (goal == null) {
                stringResource(R.string.today_legend_no_goal)
            } else {
                stringResource(R.string.today_legend_goal, goal)
            }
            Legend(app, res.duration(minutes), before.takeIf { state.goalMinutes > 0 })
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayCard(state: TodayState) {
    val stayedOut = state.day.sumOf { column -> column.count { !it.wentIn } }
    val res = LocalContext.current.resources
    val detail = buildAnnotatedString {
        withStyle(SpanStyle(Halia.colors.ink)) { append(res.times(stayedOut)) }
        append(" " + stringResource(R.string.today_stayed_out))
    }
    DataCard(stringResource(R.string.today_day), detail) {
        val dots = state.day.map { column -> column.map { it.app.color to it.wentIn } }
        DotColumns(dots, column(state.now.hour), res.daySpoken(state, stayedOut))
        Axis((0..DaySummary.HOURS step 6).map { clock((START + it) % DaySummary.HOURS * 60) })
        FlowRow(Modifier, Arrangement.spacedBy(20.dp), Arrangement.spacedBy(4.dp)) {
            KeyDot(true, stringResource(R.string.today_went_in))
            KeyDot(false, stringResource(R.string.today_stayed_out))
        }
    }
}

private const val START = HaliaDay.START_HOUR

private fun column(hour: Int) =
    Math.floorMod(hour - START, DaySummary.HOURS) / TodayState.COLUMN_HOURS

private fun Resources.times(count: Int) = getQuantityString(R.plurals.today_times, count, count)

private fun Resources.daySpoken(state: TodayState, stayedOut: Int): String {
    val opens = state.day.sumOf { it.size }
    val busiest = START + state.day.indices.maxBy { state.day[it].size } * TodayState.COLUMN_HOURS
    return getString(
        R.string.today_day_spoken,
        getQuantityString(R.plurals.opens, opens, opens),
        times(opens - stayedOut),
        times(stayedOut),
        busiest % DaySummary.HOURS,
        (busiest + TodayState.COLUMN_HOURS) % DaySummary.HOURS
    )
}
