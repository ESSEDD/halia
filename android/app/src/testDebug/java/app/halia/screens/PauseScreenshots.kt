package app.halia.screens

import androidx.compose.runtime.Composable
import app.halia.Samples
import app.halia.Screenshots
import app.halia.data.settings.FocusSchedule
import app.halia.design.AppLook
import app.halia.design.Sky
import app.halia.domain.pause.PauseRules.Screen
import app.halia.domain.pause.Purpose
import app.halia.domain.pause.TimeOfDay
import app.halia.pause.ChallengeContent
import app.halia.pause.GoodNight
import app.halia.pause.GoodNightScreen
import app.halia.pause.NightHours
import app.halia.pause.PauseActions
import app.halia.pause.PauseScreen
import app.halia.pause.PauseState
import java.time.LocalTime
import org.junit.Test

class PauseScreenshots : Screenshots() {

    private val schedule = FocusSchedule(
        id = "1",
        name = "Trabajo",
        days = 0b0011111,
        start = 9 * 60,
        end = 14 * 60,
        apps = setOf(Samples.instagram.packageName)
    )

    private fun state(
        screen: Screen,
        opens: Int,
        app: AppLook = Samples.instagram,
        seconds: Int = 0,
        isTimed: Boolean = true
    ) = PauseState(
        app = app,
        screen = screen,
        settings = Samples.settings.chosen(app.packageName),
        waitSeconds = seconds,
        canSkip = false,
        isTimed = isTimed,
        onlyShort = false,
        opensToday = opens,
        minutesToday = Samples.day.apps.getValue(app.packageName).usageSeconds / 60,
        moreVideos = listOf(3, 5)
    )

    private val longWait = state(Screen.WAIT, opens = 7, seconds = 12)

    @Composable
    private fun Pause(
        state: PauseState,
        time: TimeOfDay,
        leftMs: Long = 0,
        answered: Purpose? = null,
        isExplained: Boolean = false
    ) = PauseScreen(state, time, { leftMs }, PauseActions({}, {}, {}, {}), answered, isExplained)

    private fun shot(
        name: String,
        time: TimeOfDay,
        state: PauseState,
        leftMs: Long = 0,
        answered: Purpose? = null,
        isExplained: Boolean = false
    ) {
        val pause: @Composable () -> Unit = { Pause(state, time, leftMs, answered, isExplained) }
        sky("pause-$name", time, content = pause)
        sky("pause-$name-large-text", time, fontScale = 2f, content = pause)
    }

    @Test
    fun `the first open of the day`() =
        shot("1-greeting", TimeOfDay.MORNING, state(Screen.GREETING, opens = 1))

    @Test
    fun `what for`() = shot("2-question", TimeOfDay.AFTERNOON, state(Screen.QUESTION, opens = 4))

    @Test
    fun `what for, in an app without friends`() =
        sky("pause-2-question-other", TimeOfDay.AFTERNOON) {
            Pause(state(Screen.QUESTION, opens = 3, Samples.youtube), TimeOfDay.AFTERNOON)
        }

    @Test
    fun `a long wait`() = shot("4-wait", TimeOfDay.SUNSET, longWait, leftMs = 6_000)

    @Test
    fun `a long wait that can be skipped, over the goal`() =
        sky("pause-4-wait-over-goal", TimeOfDay.SUNSET) {
            val state = longWait.copy(onlyShort = true, isOverGoal = true)
            Pause(state, TimeOfDay.SUNSET, leftMs = 6_000)
        }

    @Test
    fun `a long wait in a hurry`() = sky("pause-4-wait-hurry", TimeOfDay.NIGHT) {
        Pause(longWait.copy(canSkip = true), TimeOfDay.NIGHT, leftMs = 6_000)
    }

    private fun challenge(opens: Int, at: LocalTime) =
        state(Screen.CHALLENGE, opens).copy(isNight = true, now = at, wordSeed = 0)

    @Test
    fun `a challenge at night`() {
        val word = challenge(opens = 14, LocalTime.of(23, 40))
        shot("11-word", TimeOfDay.NIGHT, word)
        shot("11-purpose", TimeOfDay.NIGHT, challenge(opens = 15, LocalTime.of(0, 20)))
        shot(
            "11-why",
            TimeOfDay.NIGHT,
            word.copy(night = NightHours(23 * 60, 6 * 60)),
            isExplained = true
        )
    }

    @Test
    fun `a challenge by day, with the keyboard open`() {
        val word = challenge(opens = 12, LocalTime.of(17, 5)).copy(isNight = false)
        sky("pause-11-typing", TimeOfDay.AFTERNOON, height = 560) {
            Sky {
                val actions = PauseActions({}, {}, {}, {})
                ChallengeContent(word, TimeOfDay.AFTERNOON, actions, {}, isTyping = true, "SEB")
            }
        }
        sky("pause-11-typed", TimeOfDay.NIGHT) {
            val purpose = challenge(opens = 15, LocalTime.of(0, 20))
            Sky {
                val actions = PauseActions({}, {}, {}, {})
                ChallengeContent(purpose, TimeOfDay.NIGHT, actions, {}, false, "escribir a")
            }
        }
    }

    @Test
    fun `the time is up`() = shot(
        "5-time-up",
        TimeOfDay.AFTERNOON,
        state(Screen.TIME_UP, opens = 4, seconds = 2),
        leftMs = 1_000
    )

    @Test
    fun `the videos ran out`() = sky("pause-6-videos", TimeOfDay.AFTERNOON) {
        Pause(
            state(Screen.QUOTA, opens = 2, Samples.tikTok).copy(videos = 10),
            TimeOfDay.AFTERNOON
        )
    }

    @Test
    fun `no way in during a schedule`() = shot(
        "7-schedule",
        TimeOfDay.MORNING,
        state(Screen.FOCUS_BLOCK, opens = 2).copy(focus = schedule)
    )

    @Test
    fun `where Reels and Shorts would open`() {
        shot("10-reels", TimeOfDay.AFTERNOON, state(Screen.HIDDEN, opens = 4))
        sky("pause-10-shorts", TimeOfDay.AFTERNOON) {
            Pause(state(Screen.HIDDEN, opens = 3, Samples.youtube), TimeOfDay.AFTERNOON)
        }
    }

    @Test
    fun `with the quota of Reels spent`() = shot(
        "10-quota",
        TimeOfDay.AFTERNOON,
        state(Screen.HIDDEN, opens = 4).let {
            it.copy(settings = it.settings.copy(shortFormQuota = true), now = LocalTime.of(17, 5))
        }
    )

    @Test
    fun `late, after deciding not to go in`() = sky("pause-8-good-night", TimeOfDay.NIGHT) {
        GoodNightScreen(GoodNight(stayedOut = 5, minutes = 65)) {}
    }

    @Test
    fun `the explanation`() = shot(
        "9-why",
        TimeOfDay.SUNSET,
        longWait.copy(night = NightHours(23 * 60, 6 * 60)),
        leftMs = 6_000,
        isExplained = true
    )

    @Test
    fun `for how long`() = LocalTime.of(17, 5).let { now ->
        shot(
            "3-going-in",
            TimeOfDay.AFTERNOON,
            state(Screen.QUESTION, opens = 4).copy(now = now),
            answered = Purpose.FRIENDS
        )
    }
}
