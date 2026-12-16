package app.halia.service

import android.graphics.Rect
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import app.halia.AccessibilityScreenNode
import app.halia.AppTargets
import app.halia.PrefsManager
import app.halia.detection.Bounds
import app.halia.detection.InstagramSensor
import app.halia.detection.ScreenNode
import app.halia.detection.ShortFormSensor
import app.halia.detection.YouTubeSensor
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

/** Finds what leads to endless videos and puts a cover over it. */
@ServiceScoped
class VideoCovers @Inject constructor(
    private val prefs: PrefsManager,
    private val screen: ActiveScreen,
    private val overlays: ServiceOverlays
) {

    /** The feed under the cover of the Shorts shelf: swipes on the cover are passed on to it. */
    private var shelfFeed: AccessibilityNodeInfo? = null
    private var lastExploreScanMs = 0L

    /** The feed under the cover moved: the shelf is somewhere else now. */
    var onShelfSwiped: () -> Unit = {}

    init {
        overlays.shelf.onSwipe = { forward ->
            shelfFeed?.performAction(
                if (forward) {
                    AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                } else {
                    AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                }
            )
            onShelfSwiped()
        }
        overlays.shelf.onTap = {
            overlays.tab.showHint("Shorts en pausa · Tu atención vale más")
        }
    }

    fun hideTabAndShelf() {
        overlays.tab.hide()
        overlays.shelf.hide()
    }

    fun hideExplore() = overlays.explore.hide()

    /** Covers the Reels / Shorts tab. */
    fun coverTab(pkg: String, sensor: ShortFormSensor, root: ScreenNode) {
        val tab = sensor.findTab(
            root = root,
            screen = screen.size,
            isCovered = { overlays.tab.isCovering(it.toRect()) }
        )
        if (tab == null) {
            overlays.tab.hide()
        } else {
            overlays.tab.showOver(tab.area.toRect(), pkg, tab.icon.toRect())
        }
    }

    /** Covers the Shorts shelf inside YouTube's feeds (home, subscriptions, search). */
    fun coverShelf(root: ScreenNode) {
        val shelf = YouTubeSensor.shortsShelf(root, screen.size)
        if (shelf == null) {
            overlays.shelf.hide()
            return
        }
        shelfFeed = (shelf.feed as? AccessibilityScreenNode)?.info
        overlays.shelf.showOver(
            shelf.area.toRect(),
            "Shorts en pausa",
            "Esta estantería está oculta. Desliza para seguir con tus vídeos."
        )
    }

    /**
     * Instagram Explore: cover the recommendation grid while the search bar is still empty.
     * Detection uses view ids only (search hint + grid cells + tab bar) — never the content.
     * As soon as the user types a search, the hint disappears and the panel hides.
     */
    fun coverExplore(force: Boolean) {
        if (!prefs.blockInstagramExplore || screen.isLandscape) {
            overlays.explore.hide()
            overlays.shelf.hide()
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastExploreScanMs < EXPLORE_SCAN_MS) return
        lastExploreScanMs = now

        val root = screen.rootOf(AppTargets.INSTAGRAM) ?: return
        val grid = InstagramSensor.exploreGrid(root, screen.size)
        if (grid == null) {
            overlays.explore.hide()
            overlays.shelf.hide()
            return
        }
        overlays.explore.showOver(
            grid.toRect(),
            "Explorar en pausa",
            "La cuadrícula de recomendaciones está oculta. " +
                "Usa la búsqueda de arriba para encontrar algo concreto."
        )
    }

    private fun Bounds.toRect() = Rect(left, top, right, bottom)

    private companion object {
        const val EXPLORE_SCAN_MS = 300L
    }
}
