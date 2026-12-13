package com.antiscroll.app

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.antiscroll.app.ui.W
import com.antiscroll.app.ui.font

/**
 * Non-invasive remaining-time indicator shown while a granted session is running.
 *  - Línea sutil: a 4dp bar under the status bar that fills from left to right.
 *  - Píldora: a small floating "mm:ss" capsule centered under the status bar.
 *  - Oculta: nothing on screen (the time limit still applies).
 */
class SessionTimerOverlay(
    private val context: Context,
    private val prefs: PrefsManager
) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val density = context.resources.displayMetrics.density

    private var containerView: View? = null
    private var fillView: View? = null
    private var pillText: TextView? = null
    private var pillDot: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var activePackage: String? = null
    private var lastIsLandscape: Boolean? = null
    private var attachedStyle: Int = -1

    private val tickRunnable = object : Runnable {
        override fun run() {
            val pkg = activePackage ?: return
            val remainingSec = prefs.getRemainingSeconds(pkg)
            if (remainingSec <= 0L) {
                hide()
                return
            }
            syncPositionForOrientation()
            updateProgress(pkg, remainingSec)
            handler.postDelayed(this, 1000L)
        }
    }

    fun isShowingFor(packageName: String): Boolean =
        activePackage == packageName && (containerView != null || prefs.timerIndicatorStyle == PrefsManager.INDICATOR_HIDDEN ||
            prefs.isOpenSession(packageName))

    fun showFor(packageName: String) {
        val remainingSec = prefs.getRemainingSeconds(packageName)
        val style = prefs.timerIndicatorStyle
        if (remainingSec <= 0L) {
            hide()
            return
        }
        if (style == PrefsManager.INDICATOR_HIDDEN || prefs.isOpenSession(packageName)) {
            // No timer to show (hidden indicator or a session without time limit)
            handler.removeCallbacks(tickRunnable)
            detachView()
            activePackage = packageName
            return
        }
        if (attachedStyle != style) detachView()

        if (activePackage == packageName && containerView != null) {
            syncPositionForOrientation()
            updateProgress(packageName, remainingSec)
            return
        }

        activePackage = packageName
        ensureViewAttached(style)
        syncPositionForOrientation()
        updateProgress(packageName, remainingSec)

        handler.removeCallbacks(tickRunnable)
        handler.postDelayed(tickRunnable, 1000L)
    }

    fun onOrientationChanged() {
        val pkg = activePackage ?: return
        if (containerView == null) return
        syncPositionForOrientation()
        val remainingSec = prefs.getRemainingSeconds(pkg)
        if (remainingSec > 0L) updateProgress(pkg, remainingSec)
    }

    fun hide() {
        activePackage = null
        handler.removeCallbacks(tickRunnable)
        detachView()
    }

    private fun detachView() {
        lastIsLandscape = null
        attachedStyle = -1
        val view = containerView ?: return
        containerView = null
        fillView = null
        pillText = null
        pillDot = null
        layoutParams = null
        try {
            windowManager.removeViewImmediate(view)
        } catch (_: Exception) {
            // Ignore if already detached
        }
    }

    /**
     * Accessibility overlays are trusted windows: unlike TYPE_APPLICATION_OVERLAY they are not
     * capped at 80% opacity when touches pass through (Android 12+), so the pill stays solid.
     */
    private fun windowType(): Int = if (context is android.accessibilityservice.AccessibilityService) {
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
    } else if (Settings.canDrawOverlays(context)) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
    }

    private fun ensureViewAttached(style: Int) {
        if (containerView != null) return
        val landscape = isLandscape()
        lastIsLandscape = landscape

        val view: View
        val params: WindowManager.LayoutParams
        if (style == PrefsManager.INDICATOR_PILL) {
            val dot = View(context).apply {
                background = GradientDrawable().apply { setColor(COLOR_NORMAL); cornerRadius = 4 * density }
            }
            val label = TextView(context).apply {
                setTextColor(Color.parseColor("#E0E3DF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = context.font(W.SEMIBOLD)
                includeFontPadding = false
            }
            view = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    setColor(Color.rgb(24, 28, 26))
                    cornerRadius = 99 * density
                    setStroke((1 * density).toInt(), Color.argb(70, 78, 222, 163))
                }
                val padH = (10 * density).toInt()
                val padV = (5 * density).toInt()
                setPadding(padH, padV, padH, padV)
                addView(dot, LinearLayout.LayoutParams((7 * density).toInt(), (7 * density).toInt()).apply {
                    marginEnd = (7 * density).toInt()
                })
                addView(label)
            }
            pillText = label
            pillDot = dot
            params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                windowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = topOffset(landscape) + (4 * density).toInt()
            }
        } else {
            val barHeightPx = (4 * density).toInt().coerceAtLeast(4)
            val track = FrameLayout(context).apply { setBackgroundColor(COLOR_TRACK) }
            val fill = View(context).apply { setBackgroundColor(COLOR_NORMAL) }
            track.addView(fill, FrameLayout.LayoutParams(0, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.START))
            view = track
            fillView = fill
            params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                barHeightPx,
                windowType(),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = 0
                y = topOffset(landscape)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            params.fitInsetsTypes = 0
        }

        try {
            windowManager.addView(view, params)
            containerView = view
            layoutParams = params
            attachedStyle = style
        } catch (_: Exception) {
            containerView = null
            fillView = null
            pillText = null
            pillDot = null
            layoutParams = null
        }
    }

    private fun topOffset(landscape: Boolean) = if (landscape) 0 else getStatusBarHeight()

    private fun syncPositionForOrientation() {
        val view = containerView ?: return
        val params = layoutParams ?: return
        val landscape = isLandscape()
        if (lastIsLandscape == landscape) return

        lastIsLandscape = landscape
        params.y = topOffset(landscape) + if (attachedStyle == PrefsManager.INDICATOR_PILL) (4 * density).toInt() else 0
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
            // Ignore if detached
        }
    }

    private fun updateProgress(packageName: String, remainingSec: Long) {
        val progress = prefs.getSessionProgress(packageName)
        val color = when {
            remainingSec <= 60L -> COLOR_DANGER
            progress >= 0.75f -> COLOR_WARN
            else -> COLOR_NORMAL
        }

        pillText?.let { tv ->
            tv.text = String.format("%02d:%02d", remainingSec / 60, remainingSec % 60)
            (pillDot?.background as? GradientDrawable)?.setColor(color)
        }

        val fill = fillView ?: return
        val screenWidth = getScreenWidth()
        val targetWidth = (screenWidth * progress).toInt().coerceIn(0, screenWidth)
        val lp = fill.layoutParams
        if (lp.width != targetWidth) {
            lp.width = targetWidth
            fill.layoutParams = lp
        }
        fill.setBackgroundColor(color)
    }

    private fun isLandscape(): Boolean =
        context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    private fun getScreenWidth(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.width()
        } else {
            context.resources.displayMetrics.widthPixels
        }
    }

    private fun getStatusBarHeight(): Int {
        val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) {
            context.resources.getDimensionPixelSize(resId)
        } else {
            (32 * density).toInt()
        }
    }

    companion object {
        private val COLOR_TRACK = Color.argb(60, 134, 148, 138)
        private val COLOR_NORMAL = Color.argb(240, 78, 222, 163)  // Primary emerald #4EDEA3
        private val COLOR_WARN = Color.argb(240, 255, 185, 95)    // Tertiary amber #FFB95F
        private val COLOR_DANGER = Color.argb(245, 255, 138, 128) // Soft coral
    }
}
