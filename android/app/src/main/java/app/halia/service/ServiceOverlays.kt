package app.halia.service

import android.accessibilityservice.AccessibilityService
import app.halia.ButtonBlockerOverlay
import app.halia.ExploreBlockerOverlay
import app.halia.PrefsManager
import app.halia.SessionTimerOverlay
import app.halia.StatsManager
import app.halia.SupervisedApps
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

/** Everything Halia draws over other apps. */
@ServiceScoped
class ServiceOverlays @Inject constructor(
    service: AccessibilityService,
    prefs: PrefsManager,
    stats: StatsManager,
    supervised: SupervisedApps
) {

    /** Over the Reels / Shorts tab. Also shows the short messages. */
    val tab = ButtonBlockerOverlay(service, stats, supervised)

    /** Over Instagram's recommendation grid. */
    val explore = ExploreBlockerOverlay(service)

    /** Over the Shorts shelf in YouTube's feeds. */
    val shelf = ExploreBlockerOverlay(
        service,
        minHeightPx = (MIN_SHELF_HEIGHT_DP * service.resources.displayMetrics.density).toInt()
    )

    /** The time left in the session. */
    val timer = SessionTimerOverlay(service, prefs)

    /** Hides everything but the time left. */
    fun hideBlockers() {
        tab.hide()
        explore.hide()
        shelf.hide()
    }

    fun hideAll() {
        hideBlockers()
        timer.hide()
    }

    private companion object {
        const val MIN_SHELF_HEIGHT_DP = 36
    }
}
