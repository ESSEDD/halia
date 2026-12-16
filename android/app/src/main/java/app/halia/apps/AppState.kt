package app.halia.apps

import androidx.compose.runtime.Immutable
import app.halia.AppTargets
import app.halia.data.settings.AppSettings
import app.halia.design.AppLook

/**
 * An app Halia accompanies.
 *
 * @property settings as the user left them, also while it is off.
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
    val isAdded: Boolean = false,
    val hasSession: Boolean = false
) {
    val hasShortForm: Boolean
        get() = app.packageName == AppTargets.INSTAGRAM ||
            app.packageName == AppTargets.YOUTUBE ||
            AppTargets.isTikTok(app.packageName)

    val hasExplore: Boolean get() = app.packageName == AppTargets.INSTAGRAM

    val hasQuota: Boolean get() = AppTargets.hasQuota(app.packageName)
}
