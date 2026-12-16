package app.halia.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager.LayoutParams
import android.widget.ImageView
import android.widget.LinearLayout
import app.halia.design.HaliaColors
import app.halia.design.HaliaIcon
import app.halia.design.IconDrawable
import app.halia.design.dp

/**
 * A short message inside another app, over its bottom bar. A toast of Android would end up behind
 * the covers.
 *
 * @param barTop where that bar starts, or -1 if it is not known.
 */
class Hint(
    private val context: Context,
    private val colors: () -> HaliaColors,
    private val barTop: () -> Int
) {

    private val window = OverlayWindow(context)
    private val handler = Handler(Looper.getMainLooper())

    fun show(text: String, icon: HaliaIcon = HaliaIcon.HIDDEN, shownMs: Long = SHOWN_MS) {
        handler.removeCallbacksAndMessages(null)
        val height = window.screenHeight
        val top = barTop().takeIf { it > 0 } ?: (height * USUAL_BAR_TOP).toInt()
        window.show(message(text, icon), LayoutParams.FLAG_NOT_TOUCHABLE) {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = height - top + context.dp(14f)
            windowAnimations = android.R.style.Animation_Toast
        }
        handler.postDelayed(window::remove, shownMs)
    }

    private fun message(text: String, icon: HaliaIcon) = LinearLayout(context).apply {
        val colors = colors()
        gravity = Gravity.CENTER_VERTICAL
        background = pill(colors.sheet, colors.line, context.dp(1f))
        setPadding(context.dp(16f), context.dp(12f), context.dp(20f), context.dp(12f))
        addView(
            ImageView(context).apply {
                setImageDrawable(IconDrawable(icon, colors.ink))
            },
            LinearLayout.LayoutParams(context.dp(20f), context.dp(20f)).apply {
                marginEnd = context.dp(10f)
            }
        )
        val words = context.overlayText(text, size = 15f, weight = 700, colors.ink)
        words.maxWidth = window.screenWidth - context.dp(AROUND_DP)
        addView(words)
    }

    private companion object {
        const val SHOWN_MS = 2_200L

        /** What is at the sides of the words, with some room to the edges of the screen. */
        const val AROUND_DP = 98f
        const val USUAL_BAR_TOP = 0.88f
    }
}
