package app.halia.screens

import androidx.compose.runtime.Composable
import app.halia.Samples
import app.halia.Screenshots
import app.halia.design.Sky
import app.halia.domain.history.DaySummary
import app.halia.domain.history.Tally
import app.halia.progress.ProgressScreen
import app.halia.progress.ProgressState
import app.halia.today.Stopped
import app.halia.today.TodayScreen
import app.halia.today.TodayState
import org.junit.Test

class TabsScreenshots : Screenshots() {

    private fun today(
        day: DaySummary = Samples.day,
        goals: Map<String, Int> = Samples.goalsByApp,
        stopped: Stopped? = null
    ) = TodayState.of(Samples.now, day, Samples.apps, goals, stopped)

    private fun progress(days: List<DaySummary> = Samples.weeks, isNew: Boolean = false) =
        ProgressState.of(
            days,
            if (isNew) Samples.date.minusDays(3) else Samples.date.minusDays(60),
            Samples.apps
        ) { false }

    @Composable
    private fun Today(state: TodayState) = Sky { TodayScreen(state) {} }

    @Composable
    private fun Progress(state: ProgressState) = Sky { ProgressScreen(state) {} }

    @Test
    fun `today, over the goal`() = app("today") { Today(today()) }

    @Test
    fun `today, without any goal`() = app("today-no-goals") { Today(today(goals = emptyMap())) }

    @Test
    fun `today, with nothing yet`() = app("today-empty") { Today(today(DaySummary(Samples.date))) }

    @Test
    fun `today, while Halia is stopped`() = app("today-stopped") {
        Today(today(stopped = Stopped(Samples.now.withHour(14).withMinute(20))))
    }

    @Test
    fun `today with the largest text`() = app("today-large-text", height = 2_000, fontScale = 2f) {
        Today(today(stopped = Stopped(null)))
    }

    @Test
    fun `progress of a week`() = app("progress") { Progress(progress()) }

    @Test
    fun `progress in the first week`() =
        app("progress-first-week") { Progress(progress(isNew = true)) }

    @Test
    fun `progress with only some minutes`() {
        val few = mapOf(Samples.apps.first().packageName to Tally(usageSeconds = 8 * 60))
        val days = (13L downTo 1).map { DaySummary(Samples.date.minusDays(it)) }
        app("progress-few-minutes") {
            Progress(progress(days + DaySummary(Samples.date, few), isNew = true))
        }
    }

    @Test
    fun `progress with the largest text`() =
        app("progress-large-text", height = 2_000, fontScale = 2f) { Progress(progress()) }
}
