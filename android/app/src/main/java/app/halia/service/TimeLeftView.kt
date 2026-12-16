package app.halia.service

import android.content.Context
import android.text.format.DateUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.compose.ui.graphics.toArgb
import app.halia.design.HaliaColors
import app.halia.design.dp

/** A way to show the time left. */
internal interface TimeLeftView {
    val view: View

    /** @param progress how much of the session is gone, from 0 to 1. */
    fun update(seconds: Long, progress: Float)
}

/** Fills up from left to right. */
internal class TimeLeftLine(context: Context, private val colors: HaliaColors) : TimeLeftView {

    private val window = OverlayWindow(context)
    private val fill = View(context)

    override val view = FrameLayout(context).apply {
        setBackgroundColor(colors.sheet.copy(alpha = TRACK_ALPHA).toArgb())
        addView(fill, FrameLayout.LayoutParams(0, MATCH_PARENT, Gravity.START))
    }

    override fun update(seconds: Long, progress: Float) {
        fill.setBackgroundColor(colors.ofTimeLeft(seconds))
        val width = (window.screenWidth * progress).toInt()
        if (fill.layoutParams.width != width) {
            fill.layoutParams = fill.layoutParams.apply { this.width = width }
        }
    }

    private companion object {
        const val TRACK_ALPHA = 0.6f
    }
}

/** Minutes and seconds. */
internal class TimeLeftPill(context: Context, private val colors: HaliaColors) : TimeLeftView {

    private val dot = pill(colors.solid)
    private val text = context.overlayText("", size = 15f, weight = 700, colors.ink).apply {
        includeFontPadding = false
        // So that the pill does not change its width every second
        fontFeatureSettings = "tnum"
    }

    override val view = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = pill(colors.sheet, colors.line, context.dp(1f))
        setPadding(context.dp(12f), context.dp(5f), context.dp(12f), context.dp(5f))
        addView(
            View(context).apply { background = dot },
            LinearLayout.LayoutParams(context.dp(7f), context.dp(7f)).apply {
                marginEnd = context.dp(7f)
            }
        )
        addView(text)
    }

    override fun update(seconds: Long, progress: Float) {
        text.text = DateUtils.formatElapsedTime(seconds)
        dot.setColor(colors.ofTimeLeft(seconds))
    }
}

/** The last minute stands out. */
private fun HaliaColors.ofTimeLeft(seconds: Long) =
    (if (seconds <= LAST_SECONDS) accent else solid).toArgb()

private const val LAST_SECONDS = 60L
