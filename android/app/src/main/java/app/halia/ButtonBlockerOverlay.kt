package app.halia

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.util.TypedValue
import android.widget.LinearLayout
import android.widget.TextView
import app.halia.ui.W
import app.halia.ui.font

/**
 * Places a small touch-consuming overlay directly on top of the detected Reels/Shorts
 * navigation button so taps are absorbed while leaving the rest of the screen interactive.
 */
class ButtonBlockerOverlay(
    private val context: Context,
    private val stats: StatsManager,
    private val supervised: SupervisedApps
) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: FrameLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var lastRect: Rect? = null
    private var currentPackage: String = AppTargets.INSTAGRAM
    private var lastToastTimeMs: Long = 0L
    private val lastCountedMs = HashMap<String, Long>()

    private var badgeView: View? = null
    private var lastIconRect: Rect? = null

    /**
     * @param rect touch-absorbing area (the tab button, sealed down to the screen edge)
     * @param iconRect on-screen bounds of the tab's icon glyph; the badge is centred on it and
     *   sized just large enough to hide it. Null = centre on the top of [rect] (legacy fallback).
     */
    fun showOver(rect: Rect, packageName: String, iconRect: Rect? = null) {
        if (rect.width() <= 4 || rect.height() <= 4) {
            hide()
            return
        }

        currentPackage = packageName

        if (overlayView != null && lastRect != null && isCloseEnough(lastRect!!, rect) &&
            sameIcon(lastIconRect, iconRect)
        ) {
            return
        }
        lastIconRect = iconRect?.let { Rect(it) }

        val windowType = if (Settings.canDrawOverlays(context)) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        }

        val params = layoutParams ?: WindowManager.LayoutParams(
            rect.width(),
            rect.height(),
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0
            }
        }

        lastAnchorTop = rect.top
        params.x = rect.left
        params.y = rect.top
        params.width = rect.width()
        params.height = rect.height()
        layoutParams = params
        lastRect = Rect(rect)

        if (overlayView == null) {
            val density = context.resources.displayMetrics.density
            val container = FrameLayout(context).apply {
                // Fully transparent: blends with any nav bar (dark, light or translucent).
                // The whole area still absorbs touches; only the badge is visible.
                setBackgroundColor(Color.TRANSPARENT)

                // Opaque emerald shield badge, just large enough to hide the Reels/Shorts icon
                val badge = FrameLayout(context).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.rgb(14, 52, 39))
                        setStroke((1.5f * density).toInt(), Color.argb(150, 78, 222, 163))
                    }
                    elevation = 4 * density
                    addView(ImageView(context).apply {
                        setImageResource(R.drawable.ic_shield_fill)
                        imageTintList = ColorStateList.valueOf(Color.rgb(78, 222, 163))
                    })
                }
                badgeView = badge
                addView(badge)
                layoutBadge(rect, iconRect)

                isClickable = true
                setOnClickListener {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastToastTimeMs > 1800L) {
                        lastToastTimeMs = now
                        // Repeated taps count as a single blocked attempt (max once per 30 s per app)
                        val lastCounted = lastCountedMs[currentPackage] ?: 0L
                        if (now - lastCounted > 30_000L) {
                            lastCountedMs[currentPackage] = now
                            stats.recordBlocked(currentPackage, app.halia.domain.history.Block.TAB)
                        }
                        // Own hint above the nav bar: the system toast sits under the shield and gets covered
                        showHint("${supervised.shortFormName(currentPackage)} bloqueados · Tu atención vale más")
                    }
                }
            }

            try {
                windowManager.addView(container, params)
                overlayView = container
            } catch (_: Exception) {
                overlayView = null
            }
        } else {
            try {
                layoutBadge(rect, iconRect)
                overlayView?.visibility = View.VISIBLE
                windowManager.updateViewLayout(overlayView, params)
            } catch (_: Exception) {
                hide()
            }
        }
    }

    /** Centres the badge on the icon (window-relative) and sizes it to the icon plus a thin rim. */
    private fun layoutBadge(rect: Rect, iconRect: Rect?) {
        val badge = badgeView ?: return
        val density = context.resources.displayMetrics.density
        val iconSide = iconRect?.let { maxOf(it.width(), it.height()) } ?: (24 * density).toInt()
        // Icon + ~5dp rim each side covers the glyph's corners; never larger than the old 46dp badge
        val badgeSize = (iconSide + (10 * density).toInt()).coerceIn((30 * density).toInt(), (46 * density).toInt())
        val centerX = (iconRect?.centerX() ?: rect.centerX()) - rect.left
        val centerY = iconRect?.let { it.centerY() - rect.top }
            ?: (minOf(rect.height(), (64 * density).toInt()) / 2)
        badge.layoutParams = FrameLayout.LayoutParams(badgeSize, badgeSize, Gravity.TOP or Gravity.START).apply {
            leftMargin = (centerX - badgeSize / 2).coerceIn(0, (rect.width() - badgeSize).coerceAtLeast(0))
            topMargin = (centerY - badgeSize / 2).coerceAtLeast(0)
        }
        val shieldSide = (badgeSize * 0.5f).toInt()
        (badge as FrameLayout).getChildAt(0)?.layoutParams =
            FrameLayout.LayoutParams(shieldSide, shieldSide, Gravity.CENTER)
    }

    private fun sameIcon(a: Rect?, b: Rect?): Boolean {
        if (a == null || b == null) return a == b
        return isCloseEnough(a, b)
    }

    // -------------------------------------------------------------------------
    // Hint pill (replaces the system toast, which the shield would cover)
    // -------------------------------------------------------------------------

    private var hintView: View? = null
    private val hintHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val hideHintRunnable = Runnable { removeHint() }

    /** Last known top edge of the app's bottom bar, to place hints even when the shield is hidden. */
    private var lastAnchorTop: Int = -1

    /**
     * Halia's own hint pill, placed just above the app's bottom bar. Used for every message shown
     * inside supervised apps: the system toast sits under the shield/overlays and gets covered.
     */
    fun showHint(text: String) {
        removeHint()
        val density = context.resources.displayMetrics.density
        fun dp(v: Float) = (v * density).toInt()

        val pill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.rgb(28, 32, 30))
                cornerRadius = 99 * density
                setStroke(dp(1f), Color.argb(110, 78, 222, 163))
            }
            elevation = 8 * density
            setPadding(dp(14f), dp(10f), dp(18f), dp(10f))
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_shield_fill)
                imageTintList = ColorStateList.valueOf(Color.rgb(78, 222, 163))
            }, LinearLayout.LayoutParams(dp(18f), dp(18f)).apply { marginEnd = dp(10f) })
            addView(TextView(context).apply {
                this.text = text
                setTextColor(Color.rgb(224, 227, 223))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = context.font(W.MEDIUM)
                maxLines = 2
            })
        }

        val screenH = context.resources.displayMetrics.heightPixels.let { h ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) windowManager.currentWindowMetrics.bounds.height() else h
        }
        // Above the shield if it is on screen, else above where the bottom bar was, else ~bottom bar height
        val anchorTop = lastRect?.top ?: lastAnchorTop.takeIf { it > 0 } ?: (screenH * 0.88f).toInt()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            // Sit just above the app's bottom bar (the shield's top edge)
            y = (screenH - anchorTop) + dp(14f)
            windowAnimations = android.R.style.Animation_Toast
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0
            }
        }
        try {
            windowManager.addView(pill, params)
            hintView = pill
            hintHandler.postDelayed(hideHintRunnable, 2200L)
        } catch (_: Exception) {
            hintView = null
        }
    }

    private fun removeHint() {
        hintHandler.removeCallbacks(hideHintRunnable)
        val v = hintView ?: return
        hintView = null
        try {
            windowManager.removeViewImmediate(v)
        } catch (_: Exception) {
            // already detached
        }
    }

    fun hide() {
        // The hint is not removed here: it must survive the overlay hiding (e.g. right after a
        // back action) and expires on its own after a couple of seconds.
        lastRect = null
        lastIconRect = null
        val view = overlayView ?: return
        overlayView = null
        badgeView = null
        layoutParams = null
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: Exception) {
            // Ignore if already detached
        }
    }

    fun isCovering(rect: Rect): Boolean {
        val current = lastRect ?: return false
        return overlayView != null && isCloseEnough(current, rect)
    }

    private fun isCloseEnough(a: Rect, b: Rect): Boolean {
        return kotlin.math.abs(a.left - b.left) <= 6 &&
            kotlin.math.abs(a.top - b.top) <= 6 &&
            kotlin.math.abs(a.right - b.right) <= 6 &&
            kotlin.math.abs(a.bottom - b.bottom) <= 6
    }
}
