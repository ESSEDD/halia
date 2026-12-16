package app.halia.pause

import androidx.compose.runtime.Immutable
import app.halia.AppTargets
import app.halia.data.settings.AppSettings
import app.halia.data.settings.FocusSchedule
import app.halia.design.AppLook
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
    val isTimeUp: Boolean = false,
    val videos: Int = 0,
    val isBlocked: Boolean = false,
    val isHidden: Boolean = false
) {
    val isOpening: Boolean get() = !isTimeUp && !isBlocked && !isHidden
}

/**
 * Everything the pause shows.
 *
 * @property opensToday this one included, and [minutesToday] only in this app.
 * @property repeatCount opens in the last minutes, this one included.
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
    val repeatCount: Int = 1,
    val isOverGoal: Boolean = false,
    val focus: FocusSchedule? = null,
    val videos: Int = 0,
    val moreVideos: List<Int> = emptyList(),
    val rules: WaitRules = WaitRules(),
    val now: LocalTime = LocalTime.now()
) {
    val purposes: List<Purpose>
        get() = Purpose.offered(
            hasFriends = app.packageName in
                listOf(AppTargets.INSTAGRAM, AppTargets.X, AppTargets.TIKTOK_GLOBAL)
        )

    /** Going in is possible, later. */
    val hasWait: Boolean get() = screen != Screen.FOCUS_BLOCK && screen != Screen.HIDDEN

    /** The longest session on offer. */
    val minutes: Int get() = if (onlyShort) PauseRules.SHORT_MINUTES else PauseRules.LONG_MINUTES
}

/** How long the wait is in each case, for the explanation. */
@Immutable
data class WaitRules(
    val usual: Int = 2,
    val second: Int = 5,
    val third: Int = 10,
    val overGoal: Int = 8,
    /** When the night makes the wait longer, or null. */
    val night: NightHours? = null,
    val isNight: Boolean = false
)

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
