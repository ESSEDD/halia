package app.halia.service

import android.accessibilityservice.AccessibilityService
import app.halia.Recorder
import app.halia.data.HaliaData
import app.halia.design.dp
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

/** Everything Halia draws over other apps. */
@ServiceScoped
class ServiceOverlays @Inject constructor(
    service: AccessibilityService,
    data: HaliaData,
    recorder: Recorder
) {

    private val colors = { service.overlayColors(data) }

    /** Over the Reels / Shorts tab. */
    val tab = TabCover(service, recorder, colors)

    /** Over Instagram's recommendation grid. */
    val explore = PanelCover(service, colors)

    /** Over the Shorts shelf in YouTube's feeds. */
    val shelf = PanelCover(service, colors, minHeight = service.dp(MIN_SHELF_HEIGHT_DP))

    /** Short messages. */
    val hint = Hint(service, colors, barTop = { tab.top })

    /** The time left in the session. */
    val timer = TimeLeft(service, data, colors)

    /** The time of the session is over. */
    val timeUp = TimeUpNotice(service, colors, barTop = { tab.top })

    /** Hides everything but the time left. */
    fun hideBlockers() {
        tab.hide()
        explore.hide()
        shelf.hide()
    }

    fun hideAll() {
        hideBlockers()
        timer.hide()
        timeUp.hide()
    }

    private companion object {
        const val MIN_SHELF_HEIGHT_DP = 36f
    }
}
