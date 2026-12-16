package app.halia.progress

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.design.BigNumber
import app.halia.design.DataCard
import app.halia.design.Gap
import app.halia.design.Halia
import app.halia.design.HaliaCard
import app.halia.design.HaliaIcon
import app.halia.design.HaliaIconImage
import app.halia.design.HaliaType
import app.halia.design.Label
import app.halia.design.Legend
import app.halia.design.LegendRows
import app.halia.design.OutlinedPill
import app.halia.design.ScreenHeader
import app.halia.design.ScrollingScreen
import app.halia.design.Squares
import app.halia.domain.story.ShareOut
import app.halia.domain.story.WeekStory
import app.halia.domain.story.WeekStory.Change
import app.halia.words.dateRange
import app.halia.words.duration
import app.halia.words.equivalence
import app.halia.words.figures
import app.halia.words.spokenDuration
import kotlin.math.abs

/** The last seven days told as a story. */
@Composable
fun ProgressScreen(state: ProgressState, onExtendPause: (startHour: Int) -> Unit) {
    val res = LocalContext.current.resources
    ScrollingScreen {
        ScreenHeader(
            stringResource(R.string.progress_title),
            res.dateRange(state.first, state.last)
        )
        Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 24.dp)) {
            BigNumber(res.figures(state.minutes), res.spokenDuration(state.minutes))
            Gap(4.dp)
            res.equivalence(state.minutes)?.let { Text(it, color = Halia.colors.sub) }
            state.difference?.let { Text(res.difference(it), color = Halia.colors.sub) }
            val line =
                if (state.minutes ==
                    0
                ) {
                    stringResource(R.string.progress_empty)
                } else {
                    res.story(state)
                }
            if (line.isNotEmpty()) {
                Text(line, Modifier.padding(top = 6.dp), style = HaliaType.line)
            }
        }
        if (state.apps.isNotEmpty()) AppsCard(state)
        if (state.peakStart != null) PeakCard(state.peakStart, state.canExtendPause, onExtendPause)
    }
}

/** "2 h más que la semana pasada". */
fun Resources.difference(minutes: Int): String {
    val size = abs(minutes)
    if (size < 10) return getString(R.string.week_same)
    // Whole hours are enough to get the idea
    val amount =
        if (size < 60) duration(size) else getString(R.string.about_hours, (size + 30) / 60)
    return getString(if (minutes > 0) R.string.week_more else R.string.week_less, amount)
}

/** What changed the most: "YouTube casi se ha duplicado." */
fun Resources.story(state: ProgressState): String {
    val names = state.apps.associate { it.app.packageName to it.app.name }
    return state.changes.mapIndexed { i, change ->
        val name = names.getValue(change.app)
        when (change) {
            is Change.AlmostDoubled -> getString(R.string.change_almost_doubled, name)

            is Change.Doubled -> getString(R.string.change_doubled, name)

            is Change.Up -> getString(R.string.change_up, name, change.percent)

            is Change.Down -> {
                val text = if (i == 0) R.string.change_down else R.string.change_down_instead
                getString(text, name, change.percent)
            }
        }
    }.joinToString(" ")
}

@Composable
private fun AppsCard(state: ProgressState) {
    val res = LocalContext.current.resources
    val halves = ShareOut.halfHours(state.apps.associate { it.app.packageName to it.minutes })
    val total = halves.values.sum()
    val squares = state.apps.map { it.app to halves.getValue(it.app.packageName) }
    // Too little to draw: only the figures
    val title = if (total == 0) {
        stringResource(R.string.today_where)
    } else {
        res.getQuantityString(R.plurals.half_hours, total, total)
    }
    val key = if (total == 0) "" else stringResource(R.string.half_hours_key)
    DataCard(title, AnnotatedString(key)) {
        if (total > 0) {
            val each = squares.filter { it.second > 0 }
                .map { (app, count) -> stringResource(R.string.half_hours_of, count, app.name) }
            Squares(
                squares.map { (app, count) -> app.color to count },
                res.getQuantityString(
                    R.plurals.half_hours_spoken,
                    total,
                    total,
                    each.joinToString()
                )
            )
        }
        if (state.difference != null) {
            Label(stringResource(R.string.week_legend), Modifier.align(Alignment.End))
        }
        LegendRows(state.apps.map { res.legend(it) })
    }
}

private fun Resources.legend(week: AppWeek): Legend {
    val now = duration(week.minutes)
    val before = week.before ?: return Legend(week.app, now)
    val spoken = getString(
        R.string.week_legend_spoken,
        week.app.name,
        spokenDuration(before),
        spokenDuration(week.minutes)
    )
    return Legend(week.app, now, getString(R.string.week_before, duration(before)), spoken)
}

/** What to call the three hours from [start]. */
fun Resources.partOfDay(start: Int): String = getString(
    when (start) {
        in 0..4 -> R.string.part_dawn
        in 5..10 -> R.string.part_morning
        in 11..13 -> R.string.part_noon
        in 14..15 -> R.string.part_after_lunch
        in 16..18 -> R.string.part_afternoon
        else -> R.string.part_night
    }
)

@Composable
private fun PeakCard(start: Int, canExtend: Boolean, onExtend: (Int) -> Unit) = HaliaCard(
    Modifier.padding(top = 12.dp),
    PaddingValues(horizontal = 18.dp, vertical = 14.dp)
) {
    val end = start + WeekStory.PEAK_HOURS
    val part = LocalContext.current.resources.partOfDay(start)
    Row(Modifier, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        HaliaIconImage(HaliaIcon.CLOCK, null, Modifier.size(22.dp))
        Text(AnnotatedString.fromHtml(stringResource(R.string.peak, part, start, end)))
    }
    if (canExtend) {
        OutlinedPill(
            stringResource(R.string.peak_extend, start, end),
            { onExtend(start) },
            Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 10.dp)
                .width(IntrinsicSize.Max),
            minHeight = 48.dp
        )
    }
}
