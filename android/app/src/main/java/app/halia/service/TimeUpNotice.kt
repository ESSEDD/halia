package app.halia.service

import android.content.Context
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager.LayoutParams
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.ViewCompat
import app.halia.R
import app.halia.design.HaliaColors
import app.halia.design.HaliaIcon
import app.halia.design.IconDrawable
import app.halia.design.dp
import app.halia.design.outfit
import app.halia.design.weight

/**
 * Says that the time chosen is over without stopping anything: first a card and, after a few
 * seconds, a small chip that stays. The rest of the screen still belongs to the app.
 *
 * @param barTop where the bottom bar of the app starts, or -1 if it is not known.
 */
class TimeUpNotice(
    private val context: Context,
    private val colors: () -> HaliaColors,
    private val barTop: () -> Int
) {

    var onMore: () -> Unit = {}
    var onLeave: () -> Unit = {}

    private val window = OverlayWindow(context)
    private val handler = Handler(Looper.getMainLooper())

    val isShowing: Boolean get() = window.view != null

    /**
     * In landscape there is hardly room for it, and whatever fills the screen is a video: the chip.
     *
     * @param minutes the ones that are over, or null if there is no point in saying it.
     */
    fun showCard(name: String, minutes: Int?) {
        if (isLandscape) {
            showChip(name)
            return
        }
        handler.removeCallbacksAndMessages(null)
        val title = if (minutes == null) {
            context.getString(R.string.time_up_title, name)
        } else {
            context.resources.getQuantityString(R.plurals.time_up_minutes, minutes, minutes, name)
        }
        window.show(card(title, name), flags = 0) {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            width = minOf(window.screenWidth - context.dp(32f), context.dp(CARD_WIDTH_DP))
            y = window.navigationBarHeight + context.dp(16f)
            windowAnimations = android.R.style.Animation_InputMethod
        }
        handler.postDelayed({ showChip(name) }, context.readingTime())
    }

    /** Over the bottom bar of the app, so that its buttons can still be pressed. */
    fun showChip(name: String) {
        handler.removeCallbacksAndMessages(null)
        val height = window.screenHeight
        val top = barTop().takeIf { it > 0 } ?: (height * USUAL_BAR_TOP).toInt()
        window.show(chip(name), flags = 0) {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = if (isLandscape) {
                window.navigationBarHeight + context.dp(16f)
            } else {
                height - top + context.dp(14f)
            }
        }
    }

    /** The card was measured for the other orientation, and the chip is enough. */
    fun onOrientationChanged(name: String) {
        if (isShowing) showChip(name)
    }

    fun hide() {
        handler.removeCallbacksAndMessages(null)
        window.remove()
    }

    private val isLandscape: Boolean
        get() = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    private fun card(title: String, name: String): View {
        val colors = colors()
        val words = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(24f), context.dp(24f), context.dp(24f), context.dp(24f))
        }
        fun add(view: View, top: Float) = words.addView(
            view,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = context.dp(top) }
        )
        val heading = context.overlayText(title, size = 20f, weight = 600, colors.ink)
        ViewCompat.setAccessibilityHeading(heading, true)
        add(heading, top = 0f)
        val calm = context.getString(R.string.time_up_calm)
        add(context.overlayText(calm, size = 17f, weight = 400, colors.sub), top = 10f)
        add(button(context.getString(R.string.time_up_more), colors, false) { onMore() }, top = 18f)
        val leave = context.getString(R.string.leave_app, name)
        add(button(leave, colors, true) { onLeave() }, top = 12f)
        return ScrollView(context).apply {
            background = GradientDrawable().apply {
                setColor(colors.sheet.toArgb())
                cornerRadius = context.dp(30f).toFloat()
                if (colors.isDark) setStroke(context.dp(1f), colors.track.toArgb())
            }
            addView(words)
            ViewCompat.setAccessibilityPaneTitle(this, title)
        }
    }

    private fun chip(name: String) = LinearLayout(context).apply {
        val colors = colors()
        gravity = Gravity.CENTER_VERTICAL
        background = pill(colors.sheet, colors.line, context.dp(1f))
        setPadding(context.dp(18f), context.dp(4f), context.dp(4f), context.dp(4f))
        addView(
            ImageView(context).apply {
                setImageDrawable(IconDrawable(HaliaIcon.CLOCK, colors.ink))
            },
            LinearLayout.LayoutParams(context.dp(20f), context.dp(20f))
        )
        val text = context.getString(R.string.time_up)
        val words = context.overlayText(text, size = 15f, weight = 700, colors.ink)
        words.setPadding(context.dp(12f), 0, context.dp(12f), 0)
        addView(words, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val leave = button(context.getString(R.string.time_up_leave), colors, true) { onLeave() }
        leave.contentDescription = context.getString(R.string.leave_app, name)
        leave.minHeight = context.dp(48f)
        addView(leave)
        ViewCompat.setAccessibilityPaneTitle(this, text)
    }

    private fun button(words: String, colors: HaliaColors, isFilled: Boolean, onClick: () -> Unit) =
        object : TextView(context) {
            override fun getAccessibilityClassName(): CharSequence = Button::class.java.name
        }.apply {
            text = words
            textSize = 17f
            typeface = context.outfit
            fontVariationSettings = weight(700)
            gravity = Gravity.CENTER
            minHeight = context.dp(58f)
            setPadding(context.dp(20f), context.dp(8f), context.dp(20f), context.dp(8f))
            setTextColor((if (isFilled) colors.onSolid else colors.ink).toArgb())
            background = if (isFilled) {
                pill(colors.solid)
            } else {
                pill(colors.surface, colors.line, context.dp(1.5f))
            }
            setOnClickListener { onClick() }
        }

    private companion object {
        const val CARD_WIDTH_DP = 480f
        const val USUAL_BAR_TOP = 0.88f
    }
}

/** A few seconds, or longer for whoever has asked Android for it. */
private fun Context.readingTime(): Long {
    val usual = 8_000
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return usual.toLong()
    val needs = AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS
    return getSystemService(AccessibilityManager::class.java)
        .getRecommendedTimeoutMillis(usual, needs).toLong()
}
