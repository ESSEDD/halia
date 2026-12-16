package app.halia.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import app.halia.AppTargets
import app.halia.SupervisedApps
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

/**
 * Battery optimisation: outside Instagram / YouTube / TikTok, and Facebook when its Reels are
 * hidden, we only listen to window changes (a handful per minute). Content, scroll and click
 * events — which fire constantly in every app — are subscribed to only while one of them is on
 * screen.
 */
@ServiceScoped
class EventStream @Inject constructor(
    private val service: AccessibilityService,
    private val supervised: SupervisedApps,
    private val protections: Protections
) {

    /** As `accessibility_service_config.xml` leaves it. */
    private var hearsEverything = true

    fun onlyWindows() = hear(everything = false)

    /** Hears what [pkg], the app on screen, needs. */
    fun follow(pkg: String) = hear(
        everything = pkg in supervised &&
            !supervised.isTextFeed(pkg) &&
            (pkg != AppTargets.FACEBOOK || protections.of(pkg).blockShortForm)
    )

    private fun hear(everything: Boolean) {
        if (hearsEverything == everything) return
        val info = service.serviceInfo ?: return
        info.eventTypes = if (everything) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_SCROLLED or
                AccessibilityEvent.TYPE_VIEW_CLICKED
        } else {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        }
        service.serviceInfo = info
        hearsEverything = everything
    }
}
