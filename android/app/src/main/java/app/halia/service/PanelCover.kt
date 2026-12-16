package app.halia.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.RectShape
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import app.halia.design.HaliaColors
import app.halia.design.dp
import app.halia.design.skyShader
import kotlin.math.abs

/**
 * Over what an app recommends: Instagram's grid in Explore, the Shorts shelf in YouTube. It takes
 * every touch, so that nothing under it can be opened.
 *
 * @param minHeight with less than this, in pixels, there is nothing worth covering.
 */
class PanelCover(
    private val context: Context,
    private val colors: () -> HaliaColors,
    private val minHeight: Int = MIN_HEIGHT_PX
) {

    /** @property title only there when there is room for it. */
    class Words(val name: String, val title: String, val text: String)

    /** Forward is towards what comes next. */
    var onSwipe: (forward: Boolean) -> Unit = {}
    var onTap: () -> Unit = {}

    private val window = OverlayWindow(context)
    private var area: Rect? = null
    private var isLow = false

    fun showOver(rect: Rect, words: Words) {
        if (rect.width() < MIN_WIDTH_PX || rect.height() < minHeight) {
            hide()
            return
        }
        if (window.view != null && area?.isCloseTo(rect) == true) return
        val isLow = rect.height() < context.dp(LOW_DP)
        if (isLow != this.isLow) hide()
        this.isLow = isLow
        area = Rect(rect)

        val place: WindowManager.LayoutParams.() -> Unit = {
            x = rect.left
            y = rect.top
            width = rect.width()
            height = rect.height()
        }
        if (window.view != null) {
            if (!window.move(place)) hide()
        } else {
            val flags = WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            window.show(panel(words, isLow), flags, place = place)
            if (window.view == null) area = null
        }
    }

    fun hide() {
        area = null
        window.remove()
    }

    private fun panel(words: Words, isLow: Boolean): View = FrameLayout(context).apply {
        val colors = colors()
        background = sky(colors)
        takeTouches()
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val side = context.dp(28f)
            setPadding(side, if (isLow) 0 else context.dp(32f), side, 0)
            addView(context.overlayText(words.name, size = 15f, weight = 700, colors.sub))
            if (!isLow) {
                addBelow(6f, context.overlayText(words.title, size = 28f, weight = 700, colors.ink))
                addBelow(12f, context.overlayText(words.text, size = 17f, weight = 400, colors.sub))
            }
        }
        val gravity = if (isLow) Gravity.CENTER else Gravity.TOP
        val width = if (isLow) WRAP_CONTENT else MATCH_PARENT
        addView(content, FrameLayout.LayoutParams(width, WRAP_CONTENT, gravity))
    }

    private fun LinearLayout.addBelow(gap: Float, view: View) = addView(
        view,
        LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
            topMargin = context.dp(gap)
        }
    )

    private fun sky(colors: HaliaColors) = ShapeDrawable(RectShape()).apply {
        shaderFactory = object : ShapeDrawable.ShaderFactory() {
            override fun resize(width: Int, height: Int) = skyShader(colors, height.toFloat())
        }
    }

    /** Taps get to nothing; vertical swipes are passed on. */
    @SuppressLint("ClickableViewAccessibility")
    private fun View.takeTouches() {
        val slop = ViewConfiguration.get(context).scaledTouchSlop * 2
        var downY = 0f
        isClickable = true
        setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> downY = event.rawY

                MotionEvent.ACTION_UP -> {
                    val moved = event.rawY - downY
                    if (abs(moved) > slop) onSwipe(moved < 0) else onTap()
                }
            }
            true
        }
    }

    private companion object {
        const val MIN_WIDTH_PX = 50
        const val MIN_HEIGHT_PX = 200
        const val LOW_DP = 300f
    }
}
