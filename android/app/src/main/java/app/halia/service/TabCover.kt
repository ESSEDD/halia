package app.halia.service

import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager.LayoutParams
import android.widget.FrameLayout
import android.widget.ImageView
import app.halia.AppTargets
import app.halia.R
import app.halia.Recorder
import app.halia.design.HaliaColors
import app.halia.design.HaliaIcon
import app.halia.design.IconDrawable
import app.halia.design.dp
import app.halia.domain.history.Block
import app.halia.domain.history.HistoryEvent
import app.halia.wait.shortFormName

/**
 * Over the Reels / Shorts button of the app: takes its taps and leaves the rest of the screen
 * alone. Only a round badge that hides the icon can be seen, whatever the colour of the bar.
 */
class TabCover(
    private val context: Context,
    private val recorder: Recorder,
    private val colors: () -> HaliaColors
) {

    /** The button was tapped, in this app. */
    var onTap: (app: String) -> Unit = {}

    private val window = OverlayWindow(context)
    private var badge: View? = null
    private var app = AppTargets.INSTAGRAM
    private var area: Rect? = null
    private var icon: Rect? = null
    private var lastTapMs = 0L
    private val lastCountedMs = HashMap<String, Long>()

    /** Where the bar of the app starts, or started the last time; -1 if it was never seen. */
    var top = -1
        private set

    /**
     * @param rect the button, down to the edge of the screen.
     * @param icon what the badge has to hide.
     */
    fun showOver(rect: Rect, app: String, icon: Rect) {
        if (rect.width() <= MIN_PX || rect.height() <= MIN_PX) {
            hide()
            return
        }
        this.app = app
        if (isCovering(rect) && this.icon?.isCloseTo(icon) == true) return
        top = rect.top
        area = Rect(rect)
        this.icon = Rect(icon)

        val place: LayoutParams.() -> Unit = {
            x = rect.left
            y = rect.top
            width = rect.width()
            height = rect.height()
        }
        if (window.view == null) {
            window.show(cover(), LayoutParams.FLAG_LAYOUT_NO_LIMITS, window.appType, place)
            placeBadge(rect, icon)
        } else {
            placeBadge(rect, icon)
            if (!window.move(place)) hide()
        }
    }

    fun isCovering(rect: Rect): Boolean = window.view != null && area?.isCloseTo(rect) == true

    fun hide() {
        area = null
        icon = null
        badge = null
        window.remove()
    }

    private fun cover() = FrameLayout(context).apply {
        setBackgroundColor(Color.TRANSPARENT)
        val colors = colors()
        val badge = FrameLayout(context).apply {
            background = pill(colors.solid, colors.onSolid, context.dp(1.5f))
            addView(
                ImageView(context).apply {
                    setImageDrawable(IconDrawable(HaliaIcon.HIDDEN, colors.onSolid))
                }
            )
        }
        addView(badge)
        this@TabCover.badge = badge
        contentDescription =
            context.getString(R.string.hidden, context.getString(shortFormName(app)))
        setOnClickListener { onClick() }
    }

    /** Centred on the icon and just larger than it. */
    private fun placeBadge(rect: Rect, icon: Rect) {
        val badge = badge as? FrameLayout ?: return
        val side = (maxOf(icon.width(), icon.height()) + context.dp(10f))
            .coerceIn(context.dp(30f), context.dp(46f))
        badge.layoutParams = FrameLayout.LayoutParams(side, side, Gravity.TOP or Gravity.START)
            .apply {
                leftMargin = (icon.centerX() - rect.left - side / 2)
                    .coerceIn(0, (rect.width() - side).coerceAtLeast(0))
                topMargin = (icon.centerY() - rect.top - side / 2).coerceAtLeast(0)
            }
        badge.getChildAt(0).layoutParams =
            FrameLayout.LayoutParams(side * 5 / 8, side * 5 / 8, Gravity.CENTER)
    }

    private fun onClick() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastTapMs <= TAP_MS) return
        lastTapMs = now
        // Tapping again and again is one attempt
        if (now - (lastCountedMs[app] ?: 0L) > COUNT_MS) {
            lastCountedMs[app] = now
            recorder.record(app) { key, at -> HistoryEvent.Blocked(key, at, Block.TAB) }
        }
        onTap(app)
    }

    private companion object {
        const val MIN_PX = 4
        const val TAP_MS = 1_800L
        const val COUNT_MS = 30_000L
    }
}
