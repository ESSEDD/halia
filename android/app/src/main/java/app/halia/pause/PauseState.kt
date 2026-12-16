package app.halia.pause

import androidx.compose.runtime.Immutable
import app.halia.AppTargets
import app.halia.data.settings.AppSettings
import app.halia.data.settings.FocusSchedule
import app.halia.design.AppLook
import app.halia.domain.pause.Level
import app.halia.domain.pause.PauseRules
import app.halia.domain.pause.PauseRules.Screen
import app.halia.domain.pause.Purpose
import java.time.LocalTime

/**
 * Why the service puts the pause on top of [app].
 *
 * @property videos how many were watched, when that is what stopped the user; 0 otherwise.
 * @property isBlocked a focus window lets nobody in.
 * @property isHidden the way to Reels or Shorts was tapped, and it is hidden. The app stays open.
 */
data class PauseRequest(
    val app: String,
    val videos: Int = 0,
    val isBlocked: Boolean = false,
    val isHidden: Boolean = false
) {
    val isOpening: Boolean get() = videos == 0 && !isBlocked && !isHidden
}

/**
 * Everything the pause shows.
 *
 * @property opensToday this one included, and [minutesToday] only in this app.
 * @property isNight the challenge is because of the hour, which is in [night].
 * @property focus the window in force, if any.
 * @property moreVideos the extra rounds that can still be had.
 */
@Immutable
data class PauseState(
    val app: AppLook,
    val screen: Screen,
    val settings: AppSettings,
    val waitSeconds: Int,
    val canSkip: Boolean,
    val isTimed: Boolean,
    val onlyShort: Boolean,
    val opensToday: Int,
    val minutesToday: Int,
    val level: Level = Level.BALANCED,
    /** The hours with a challenge, if this app has them. */
    val night: NightHours? = null,
    val isNight: Boolean = false,
    val isOverGoal: Boolean = false,
    val focus: FocusSchedule? = null,
    val videos: Int = 0,
    val moreVideos: List<Int> = emptyList(),
    val now: LocalTime = LocalTime.now(),
    /** Which word is asked for first, from a list that goes round. */
    val wordSeed: Int = opensToday
) {
    val purposes: List<Purpose>
        get() = Purpose.offered(
            hasFriends = app.packageName in
                listOf(
                    AppTargets.INSTAGRAM,
                    AppTargets.FACEBOOK,
                    AppTargets.X,
                    AppTargets.TIKTOK_GLOBAL
                )
        )

    /** Opening an app grows with the [level], unless a schedule decides. */
    val isByLevel: Boolean
        get() = focus == null &&
            when (screen) {
                Screen.GREETING, Screen.QUESTION, Screen.WAIT, Screen.CHALLENGE -> true
                Screen.FOCUS_BLOCK, Screen.HIDDEN, Screen.QUOTA -> false
            }

    /** The session after a challenge: the shorter one, or without a limit if the app has none. */
    val challengeMinutes: Int? get() = if (isTimed) PauseRules.SHORT_MINUTES else null

    /** The longest session on offer. */
    val minutes: Int get() = if (onlyShort) PauseRules.SHORT_MINUTES else PauseRules.LONG_MINUTES
}

/** Minutes from midnight. */
@Immutable
data class NightHours(val start: Int, val end: Int)

/** What is said to who decides not to go in late at night. */
@Immutable
data class GoodNight(val stayedOut: Int, val minutes: Int)

/** What can be done on a pause. The way out is always the last button, the filled one. */
class PauseActions(
    val onGoIn: (minutes: Int?) -> Unit,
    val onMoreVideos: (Int) -> Unit,
    val onLeave: () -> Unit,
    val onAdjust: () -> Unit
)
