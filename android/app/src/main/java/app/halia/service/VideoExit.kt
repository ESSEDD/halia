package app.halia.service

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import app.halia.StatsManager
import app.halia.SupervisedApps
import app.halia.domain.foreground.ForegroundTracker
import app.halia.domain.history.Block
import app.halia.domain.shortform.ActionCooldown
import app.halia.domain.shortform.ShortFormRules
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

/** The ways out of a video, with one cooldown for all: they never fire in quick succession. */
@ServiceScoped
class VideoExit @Inject constructor(
    private val service: AccessibilityService,
    private val stats: StatsManager,
    private val supervised: SupervisedApps,
    private val foreground: ForegroundTracker,
    private val overlays: ServiceOverlays
) {

    private val handler = Handler(Looper.getMainLooper())
    private val cooldown = ActionCooldown()

    /** The user moved on from the Reel or Short they were sent: back to where they came from. */
    fun leaveViewer(pkg: String): Boolean = tryLeave(
        pkg,
        Block.NEXT_VIDEO,
        AccessibilityService.GLOBAL_ACTION_BACK,
        "Scroll detenido en ${supervised.shortFormName(pkg)} · Tu atención vale más"
    )

    /** TikTok in strict mode: out of the app, since the feed is all there is. */
    fun leaveFeed(pkg: String): Boolean = tryLeave(
        pkg,
        Block.FEED,
        AccessibilityService.GLOBAL_ACTION_HOME,
        "Modo estricto · El feed de TikTok está en pausa"
    )

    /** The Reels / Shorts tab was tapped before its cover appeared: back once the tap lands. */
    fun undoTabTap(pkg: String) {
        if (!cooldown.tryAcquire(SystemClock.elapsedRealtime(), ActionCooldown.TAB_TAP_MS)) return
        handler.postDelayed({
            if (foreground.app == pkg) {
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                overlays.tab.showHint(
                    "${supervised.shortFormName(pkg)} bloqueados · Tu atención vale más"
                )
            }
        }, ShortFormRules.TAB_BACK_DELAY_MS)
    }

    private fun tryLeave(pkg: String, what: Block, action: Int, hint: String): Boolean {
        if (!cooldown.tryAcquire(SystemClock.elapsedRealtime(), ActionCooldown.EXIT_MS)) {
            return false
        }
        stats.recordBlocked(pkg, what)
        service.performGlobalAction(action)
        overlays.tab.showHint(hint)
        return true
    }
}
