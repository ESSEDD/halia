package app.halia.service

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import app.halia.AccessibilityScreenNode
import app.halia.AppTargets
import app.halia.detection.FacebookSensor
import app.halia.detection.InstagramSensor
import app.halia.detection.ScreenNode
import app.halia.detection.ShortFormSensor
import app.halia.detection.ShortFormSensor.ScrollSource
import app.halia.detection.YouTubeSensor
import app.halia.domain.foreground.ForegroundTracker
import app.halia.domain.shortform.ShortFormRules
import app.halia.domain.shortform.ShortFormViewer
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

/**
 * Keeps Reels and Shorts out of reach, always or once their quota is spent: covers their tab,
 * Instagram's recommendation grid and YouTube's shelf, and stops the scroll in a viewer opened from a message or a link.
 */
@ServiceScoped
class ShortFormGuard @Inject constructor(
    private val protections: Protections,
    private val foreground: ForegroundTracker,
    private val screen: ActiveScreen,
    private val time: ShortFormTime,
    private val covers: VideoCovers,
    private val exit: VideoExit,
    private val facebook: FacebookReels
) {

    private val handler = Handler(Looper.getMainLooper())
    private val viewer = ShortFormViewer()
    private var lastScanMs = 0L

    // Apps like YouTube slide the bottom bar away while scrolling: keep the shield glued to it
    // with a quick (throttled) rescan during scroll plus one trailing rescan after the animation.
    private var scrolledApp: String? = null
    private val trailingScan = Runnable {
        val pkg = scrolledApp ?: return@Runnable
        if (foreground.app == pkg) scan(pkg, force = true)
    }

    // YouTube says nothing when the video in the viewer changes, and no app says how the time goes
    // by: go and look, but only while the viewer is open
    private val viewerCheck = Runnable { if (viewer.isInViewer || time.isWatching) rescan() }

    /** A scroll that could be the viewer closing: it was not, if the viewer is still there. */
    private val unclearMove = Runnable {
        val pkg = foreground.app
        val root = screen.rootOf(pkg) ?: return@Runnable
        val isThere = viewer.isInViewer && sensorOf(pkg)?.isViewerVisible(root) == true
        if (isThere && exit.leaveViewer(pkg)) reset()
    }

    init {
        covers.onShelfSwiped = {
            handler.postDelayed({
                if (foreground.app == AppTargets.YOUTUBE) scan(AppTargets.YOUTUBE, force = true)
            }, SHELF_RESCAN_MS)
        }
    }

    /** Forgets the viewer: the user left it, or the app. */
    fun reset() {
        viewer.reset()
        facebook.reset()
        time.stop()
    }

    /** Ends for good, with the service. */
    fun stop() {
        time.stop()
        handler.removeCallbacksAndMessages(null)
    }

    /** Looks at the screen again, if it is the turn of any of its apps. */
    fun rescan() = scan(foreground.app, force = true)

    /** Looks at the screen of [pkg], but not too often unless [force]. */
    fun scan(pkg: String, force: Boolean) {
        if (pkg == AppTargets.INSTAGRAM) covers.coverExplore(force) else covers.hideExplore()

        val sensor = sensorOf(pkg)
        if (sensor == null || !protections.of(pkg).blockShortForm) {
            covers.hideTabAndShelf()
            reset()
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastScanMs < SCAN_MS) return
        lastScanMs = now

        val root = screen.rootOf(pkg)
        if (root == null) {
            time.stop()
        } else {
            if (!time.isHidden(pkg)) {
                covers.hideTabAndShelf()
                viewer.reset()
                if (pkg == AppTargets.FACEBOOK) facebook.onAllowed(root)
                time.look(pkg, sensor, root)
            }
            // The quota never cuts a video in progress: it is watched like one that was sent
            if (time.isHidden(pkg)) keepOut(pkg, sensor, root, now)
        }
        handler.removeCallbacks(viewerCheck)
        if (time.isWatching || (pkg == AppTargets.YOUTUBE && viewer.isInViewer)) {
            handler.postDelayed(viewerCheck, VIEWER_CHECK_MS)
        }
    }

    private fun keepOut(pkg: String, sensor: ShortFormSensor, root: ScreenNode, now: Long) {
        time.stop()
        if (pkg == AppTargets.FACEBOOK && facebook.keepOut(root)) {
            covers.hideTabAndShelf()
            return
        }
        val sheetOpen = sensor.isSheetOpen(root)
        val viewerVisible = sensor.isViewerVisible(root)

        if (viewerVisible || sheetOpen || screen.isLandscape) {
            covers.hideTabAndShelf()
        } else {
            covers.coverTab(pkg, sensor, root)
            if (pkg == AppTargets.YOUTUBE) covers.coverShelf(root)
        }

        val movedPast = viewer.onScan(viewerVisible, sheetOpen, now) { sensor.creator(root) }
        if (movedPast && exit.leaveViewer(pkg)) reset()
    }

    /** Fallback for a tap on the Reels / Shorts tab before its cover appears. */
    fun onClick(pkg: String, event: AccessibilityEvent) {
        if (time.isHidden(pkg) && isTapOnTab(pkg, event)) {
            exit.undoTabTap(pkg, protections.of(pkg))
        }
    }

    fun onScroll(pkg: String, event: AccessibilityEvent) {
        if (!protections.of(pkg).blockShortForm) return
        if (time.isHidden(pkg) && movesToNextVideo(pkg, event) && exit.leaveViewer(pkg)) reset()

        if (SystemClock.elapsedRealtime() - lastScanMs >= SCROLL_SCAN_MS) scan(pkg, force = true)
        scrolledApp = pkg
        handler.removeCallbacks(trailingScan)
        handler.postDelayed(trailingScan, TRAILING_SCAN_MS)
    }

    private fun isTapOnTab(pkg: String, event: AccessibilityEvent): Boolean {
        val source = event.source?.let(::AccessibilityScreenNode)
        val isTab = sensorOf(pkg)?.isTab(
            viewId = source?.viewId,
            description = source?.contentDescription ?: event.contentDescription?.toString(),
            text = source?.text ?: event.text.joinToString(" ")
        )
        if (isTab != true) return false
        val top = source?.bounds?.top ?: return true
        return ShortFormRules.isInBottomNav(top, screen.size.height)
    }

    private fun movesToNextVideo(pkg: String, event: AccessibilityEvent): Boolean {
        if (pkg == AppTargets.FACEBOOK) return facebook.movesToNextVideo(event)
        val sensor = sensorOf(pkg) ?: return false
        val root = screen.root

        // If the viewer isn't tracked yet, do a fast check on scroll so we never miss Shorts
        val judge = viewer.onScroll(
            viewerVisible = { root != null && sensor.isViewerVisible(root) },
            nowMs = SystemClock.elapsedRealtime(),
            fromIndex = event.fromIndex
        )
        if (!judge || (root != null && sensor.isSheetOpen(root))) return false

        val source = event.source?.let(::AccessibilityScreenNode)
        val scrollSource = sensor.scrollSource(
            source = source,
            className = source?.className ?: event.className?.toString(),
            screenHeight = screen.size.height
        )
        val moves = scrollSource != ScrollSource.OTHER &&
            viewer.isMoveToNextVideo(
                exactPager = scrollSource == ScrollSource.VIEWER_PAGER,
                deltaX = event.deltaX,
                deltaY = event.deltaY,
                scrollY = event.scrollY,
                fromIndex = event.fromIndex
            )
        // The user may be leaving: then the viewer is gone, or will be in a moment
        if (!moves || root == null || !sensor.isViewerVisible(root)) return false
        if (!viewer.isUnclear(event.deltaX, event.deltaY, event.fromIndex)) return true
        handler.removeCallbacks(unclearMove)
        handler.postDelayed(unclearMove, ShortFormViewer.CLOSING_MS)
        return false
    }

    /** Null for TikTok, which has no tab to cover (see [TikTokGuard]), and for text feeds. */
    private fun sensorOf(pkg: String): ShortFormSensor? = when (pkg) {
        AppTargets.INSTAGRAM -> InstagramSensor
        AppTargets.YOUTUBE -> YouTubeSensor
        AppTargets.FACEBOOK -> FacebookSensor
        else -> null
    }

    private companion object {
        /** The least time between two looks at the screen... */
        const val SCAN_MS = 400L

        /** ...and while scrolling. */
        const val SCROLL_SCAN_MS = 120L

        /** The last look, once the scroll and its animation end. */
        const val TRAILING_SCAN_MS = 260L
        const val SHELF_RESCAN_MS = 350L
        const val VIEWER_CHECK_MS = 1_000L
    }
}
