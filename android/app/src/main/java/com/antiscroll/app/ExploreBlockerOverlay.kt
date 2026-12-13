package com.antiscroll.app

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.antiscroll.app.ui.W
import com.antiscroll.app.ui.font

/**
 * Opaque panel that covers a recommendation grid (Instagram Explore) while leaving the
 * search bar usable. It absorbs touches so the grid can't be opened from underneath.
 */
class ExploreBlockerOverlay(
    private val context: Context,
    /** Below this height the panel hides (Explore needs a big area; the Shorts shelf can be partial). */
    private val minHeightPx: Int = 200
) {
    /** Vertical swipe on the panel (true = towards newer content / scroll forward). */
    var onSwipe: ((Boolean) -> Unit)? = null
    var onTap: (() -> Unit)? = null
    private var compact = false

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val density = context.resources.displayMetrics.density
    private var view: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var lastRect: Rect? = null

    val isShowing: Boolean get() = view != null

    fun showOver(rect: Rect, title: String, subtitle: String) {
        if (rect.width() < 50 || rect.height() < minHeightPx) {
            hide()
            return
        }
        val current = lastRect
        if (view != null && current != null && close(current, rect)) return
        val wantCompact = rect.height() < (300 * density).toInt()
        if (view != null && wantCompact != compact) hide()
        compact = wantCompact

        val p = params ?: WindowManager.LayoutParams(
            rect.width(), rect.height(),
            // Trusted accessibility overlay: stays fully opaque and above the app
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0
            }
        }
        p.x = rect.left
        p.y = rect.top
        p.width = rect.width()
        p.height = rect.height()
        params = p
        lastRect = Rect(rect)

        val existing = view
        if (existing == null) {
            val panel = buildPanel(title, subtitle, compact)
            try {
                windowManager.addView(panel, p)
                view = panel
            } catch (_: Exception) {
                view = null
                params = null
                lastRect = null
            }
        } else {
            try {
                windowManager.updateViewLayout(existing, p)
            } catch (_: Exception) {
                hide()
            }
        }
    }

    fun hide() {
        lastRect = null
        val v = view ?: return
        view = null
        params = null
        try {
            windowManager.removeViewImmediate(v)
        } catch (_: Exception) {
            // already detached
        }
    }

    private fun buildPanel(title: String, subtitle: String, compact: Boolean): View {
        fun dp(v: Float) = (v * density).toInt()
        if (compact) {
            // Partial shelf at the screen edge: one calm line
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_shield_fill)
                    imageTintList = ColorStateList.valueOf(Color.rgb(78, 222, 163))
                }, LinearLayout.LayoutParams(dp(18f), dp(18f)).apply { marginEnd = dp(8f) })
                addView(TextView(context).apply {
                    text = title
                    setTextColor(Color.rgb(187, 202, 191))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    typeface = context.font(W.MEDIUM)
                })
            }
            return FrameLayout(context).apply {
                setBackgroundColor(Color.rgb(16, 20, 18))
                attachTouch(this)
                addView(row, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
            }
        }
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val badge = FrameLayout(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(60, 16, 185, 129))
                    setStroke(dp(1.5f), Color.argb(150, 78, 222, 163))
                }
                addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_shield_fill)
                    imageTintList = ColorStateList.valueOf(Color.rgb(78, 222, 163))
                }, FrameLayout.LayoutParams(dp(30f), dp(30f), Gravity.CENTER))
            }
            addView(badge, LinearLayout.LayoutParams(dp(64f), dp(64f)))
            addView(TextView(context).apply {
                text = title
                setTextColor(Color.rgb(224, 227, 223))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                typeface = context.font(W.SEMIBOLD)
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(18f)
            })
            addView(TextView(context).apply {
                text = subtitle
                setTextColor(Color.rgb(187, 202, 191))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = context.font(W.REGULAR)
                gravity = Gravity.CENTER
                setLineSpacing(dp(4f).toFloat(), 1f)
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8f)
            })
            setPadding(dp(36f), 0, dp(36f), dp(40f))
        }
        return FrameLayout(context).apply {
            setBackgroundColor(Color.rgb(16, 20, 18)) // Serene Forest Obsidian surface
            attachTouch(this) // absorb taps on the hidden grid, forward swipes
            addView(content, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER
            ))
        }
    }

    /** Taps are swallowed (the hidden items can't be opened); vertical swipes are reported. */
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun attachTouch(v: View) {
        val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop * 2
        var downY = 0f
        v.isClickable = true
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> downY = e.rawY
                android.view.MotionEvent.ACTION_UP -> {
                    val dy = e.rawY - downY
                    if (kotlin.math.abs(dy) > slop) onSwipe?.invoke(dy < 0) else onTap?.invoke()
                }
            }
            true
        }
    }

    private fun close(a: Rect, b: Rect) =
        kotlin.math.abs(a.top - b.top) <= 6 && kotlin.math.abs(a.bottom - b.bottom) <= 6 &&
            kotlin.math.abs(a.left - b.left) <= 6 && kotlin.math.abs(a.right - b.right) <= 6
}
