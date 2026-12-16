package app.halia.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager.LayoutParams
import app.halia.AppTargets
import app.halia.data.HaliaData
import app.halia.design.HaliaColors
import app.halia.design.dp

/**
 * The time left in a session, under the clock of the phone: a thin line that fills up, a small
 * pill with the minutes and seconds, or nothing, as chosen in the settings.
 */
class TimeLeft(
    private val context: Context,
    private val data: HaliaData,
    private val colors: () -> HaliaColors
) {

    private val sessions = data.sessions
    private val window = OverlayWindow(context)
    private val handler = Handler(Looper.getMainLooper())

    private var app: String? = null
    private var shown: TimeLeftView? = null
    private var style = LINE
    private var isLandscape = false

    private val tick = object : Runnable {
        override fun run() {
            val app = app ?: return
            if (secondsLeft(app) <= 0) {
                hide()
                return
            }
            place()
            update(app)
            handler.postDelayed(this, TICK_MS)
        }
    }

    fun isShowingFor(app: String): Boolean =
        this.app == app && (window.view != null || hasNothingToShow(app))

    fun showFor(app: String) {
        if (secondsLeft(app) <= 0) {
            hide()
            return
        }
        handler.removeCallbacks(tick)
        this.app = app
        val style = data.settings.value.timerIndicator
        if (this.style != style || hasNothingToShow(app)) remove()
        if (hasNothingToShow(app)) return
        if (window.view == null) add(style) else place()
        update(app)
        handler.postDelayed(tick, TICK_MS)
    }

    fun onOrientationChanged() {
        val app = app ?: return
        if (window.view == null) return
        place()
        if (secondsLeft(app) > 0) update(app)
    }

    fun hide() {
        app = null
        handler.removeCallbacks(tick)
        remove()
    }

    private fun remove() {
        shown = null
        window.remove()
    }

    /** Hidden by choice, or a session without an end. */
    private fun hasNothingToShow(app: String) = data.settings.value.timerIndicator == HIDDEN ||
        sessions.isOpen(AppTargets.canonicalKey(app))

    private fun add(style: Int) {
        val shown = when (style) {
            PILL -> TimeLeftPill(context, colors())
            else -> TimeLeftLine(context, colors())
        }
        this.style = style
        isLandscape = context.isLandscape()
        window.show(shown.view, LayoutParams.FLAG_NOT_TOUCHABLE) {
            y = context.top(style)
            if (style == PILL) {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            } else {
                width = LayoutParams.MATCH_PARENT
                height = context.dp(LINE_DP)
            }
        }
        this.shown = shown.takeIf { window.view != null }
    }

    /** Follows the screen when it turns: there is no bar with the clock in landscape. */
    private fun place() {
        if (shown == null || isLandscape == context.isLandscape()) return
        isLandscape = context.isLandscape()
        window.move { y = context.top(style) }
    }

    private fun secondsLeft(app: String) = sessions.remainingSeconds(AppTargets.canonicalKey(app))

    private fun update(app: String) {
        shown?.update(secondsLeft(app), sessions.progress(AppTargets.canonicalKey(app)))
    }

    private companion object {
        const val TICK_MS = 1_000L
        const val LINE_DP = 4f
    }
}

// The values of `Settings.timerIndicator`
private const val LINE = 0
private const val PILL = 1
private const val HIDDEN = 2

private fun Context.isLandscape() =
    resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

private fun Context.top(style: Int) =
    (if (isLandscape()) 0 else statusBarHeight()) + if (style == PILL) dp(4f) else 0

/** An overlay gets no insets to measure it. */
@SuppressLint("InternalInsetResource", "DiscouragedApi")
private fun Context.statusBarHeight(): Int {
    val id = resources.getIdentifier("status_bar_height", "dimen", "android")
    return if (id > 0) resources.getDimensionPixelSize(id) else dp(32f)
}
