package app.halia.service

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import app.halia.R
import app.halia.Recorder
import app.halia.data.settings.AppSettings
import app.halia.domain.foreground.ForegroundTracker
import app.halia.domain.history.Block
import app.halia.domain.history.HistoryEvent
import app.halia.domain.shortform.ActionCooldown
import app.halia.domain.shortform.ShortFormRules
import app.halia.words.hiddenShortForm
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

/** The ways out of a video, with one cooldown for all: they never fire in quick succession. */
@ServiceScoped
class VideoExit @Inject constructor(
    private val service: AccessibilityService,
    private val recorder: Recorder,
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
        service.getString(R.string.next_video)
    )

    /** TikTok in strict mode: out of the app, since the feed is all there is. */
    fun leaveFeed(pkg: String): Boolean = tryLeave(
        pkg,
        Block.FEED,
        AccessibilityService.GLOBAL_ACTION_HOME,
        service.getString(R.string.feed_hidden)
    )

    /** The Reels / Shorts tab was tapped before its cover appeared: back once the tap lands. */
    fun undoTabTap(pkg: String, chosen: AppSettings) {
        if (!cooldown.tryAcquire(SystemClock.elapsedRealtime(), ActionCooldown.TAB_TAP_MS)) return
        handler.postDelayed({
            if (foreground.app == pkg) {
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                overlays.hint.show(service.resources.hiddenShortForm(pkg, chosen))
            }
        }, ShortFormRules.TAB_BACK_DELAY_MS)
    }

    private fun tryLeave(pkg: String, what: Block, action: Int, hint: String): Boolean {
        if (!cooldown.tryAcquire(SystemClock.elapsedRealtime(), ActionCooldown.EXIT_MS)) {
            return false
        }
        recorder.record(pkg) { app, at -> HistoryEvent.Blocked(app, at, what) }
        service.performGlobalAction(action)
        overlays.hint.show(hint)
        return true
    }
}
