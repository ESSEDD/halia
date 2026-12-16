package app.halia.apps

import androidx.compose.runtime.Immutable
import app.halia.AppTargets
import app.halia.data.settings.AppSettings
import app.halia.data.settings.NightSettings
import app.halia.design.AppLook
import app.halia.domain.pause.Level
import app.halia.domain.usage.Goals

/**
 * An app Halia accompanies.
 *
 * @property settings as the user left them, also while it is off.
 * @property night the hours with a challenge, if there are any.
 * @property proposal a goal to start from, for an app without one.
 * @property isAdded by the user: Halia does not know it.
 * @property hasSession the user is in the middle of a session.
 */
@Immutable
data class AppState(
    val app: AppLook,
    val minutes: Int,
    val opens: Int,
    val stayedOut: Int,
    val settings: AppSettings,
    val generalLevel: Level = Level.BALANCED,
    val night: NightSettings? = null,
    val generalGoal: GeneralGoal = GeneralGoal(),
    val proposal: Int = Goals.USUAL,
    val isAdded: Boolean = false,
    val hasSession: Boolean = false
) {
    val level: Level get() = settings.level ?: generalLevel

    val overGoal: Int get() = Goals.over(minutes, settings.goalMinutes)

    val hasShortForm: Boolean
        get() = app.packageName == AppTargets.INSTAGRAM ||
            app.packageName == AppTargets.YOUTUBE ||
            app.packageName == AppTargets.FACEBOOK ||
            AppTargets.isTikTok(app.packageName)

    val hasExplore: Boolean get() = app.packageName == AppTargets.INSTAGRAM

    val hasQuota: Boolean get() = AppTargets.hasQuota(app.packageName)
}

/** The sum of the goals of the [apps] that have one, by name. */
@Immutable
data class GeneralGoal(val minutes: Int = 0, val apps: List<String> = emptyList())
