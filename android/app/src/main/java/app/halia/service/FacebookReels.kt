package app.halia.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import app.halia.AccessibilityScreenNode
import app.halia.AppTargets
import app.halia.Recorder
import app.halia.detection.FacebookSensor
import app.halia.detection.ScreenNode
import app.halia.domain.history.Block
import app.halia.domain.history.HistoryEvent
import app.halia.domain.shortform.FirstVideo
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

/**
 * What only Facebook needs. It can open on its Reels tab, which a cover does not prevent, and its
 * viewer says which of its videos are on screen.
 */
@ServiceScoped
class FacebookReels @Inject constructor(
    private val service: AccessibilityService,
    private val screen: ActiveScreen,
    private val pause: PauseOpener,
    private val recorder: Recorder
) {

    private val first = FirstVideo()

    /** The quota ran out with the tab open: the video in progress is not cut. */
    private var isLastVideo = false

    fun reset() {
        first.openViewer()
        isLastVideo = false
    }

    /** There is quota left: any of its videos can be the last one. */
    fun onAllowed(root: ScreenNode) {
        first.reset()
        isLastVideo = FacebookSensor.openTab(root) != null
    }

    /** Leaves the Reels tab if it is open. Returns false when it is not. */
    fun keepOut(root: ScreenNode): Boolean {
        val tab = FacebookSensor.openTab(root)
        when {
            tab == null -> {
                isLastVideo = false
                // In the middle of a swipe the viewer is not always told, so it is not enough to miss it
                if (FacebookSensor.hasTabs(root)) first.openViewer()
            }

            !isLastVideo -> leave(tab)
        }
        return tab != null
    }

    /** The video that was opened has given way to another one. */
    fun movesToNextVideo(event: AccessibilityEvent): Boolean {
        val source = event.source?.let(::AccessibilityScreenNode)
        val root = screen.rootOf(AppTargets.FACEBOOK)
        if (source == null || root == null || !FacebookSensor.isVideoPager(source)) return false
        val tab = FacebookSensor.openTab(root)
        // Nobody opened the first video of the tab: it counts only when it is the last one
        if (tab != null && !isLastVideo) return false
        if (!first.isGone(event.fromIndex, event.toIndex, event.deltaY)) return false
        if (tab != null) leave(tab)
        return tab == null
    }

    /** To the home of Facebook, and says why. From there it does not come back on its own. */
    private fun leave(tab: ScreenNode) = pause.openHiddenAfter(AppTargets.FACEBOOK) {
        reset()
        val home = FacebookSensor.homeTab(tab) as? AccessibilityScreenNode
        if (home?.info?.performAction(AccessibilityNodeInfo.ACTION_CLICK) != true) {
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        }
        recorder.record(AppTargets.FACEBOOK) { app, at ->
            HistoryEvent.Blocked(app, at, Block.TAB)
        }
    }
}
