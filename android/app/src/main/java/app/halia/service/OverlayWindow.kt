package app.halia.service

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import app.halia.design.dp

/** One view at a time over the other apps. */
internal class OverlayWindow(private val context: Context) {

    private val windows = context.getSystemService(WindowManager::class.java)
    private var params: LayoutParams? = null

    /** What is on screen, or null. */
    var view: View? = null
        private set

    /** Accessibility overlays are trusted: they are never made translucent nor covered. */
    fun show(
        view: View,
        flags: Int,
        type: Int = LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        place: LayoutParams.() -> Unit
    ) {
        remove()
        val params = LayoutParams(
            LayoutParams.WRAP_CONTENT,
            LayoutParams.WRAP_CONTENT,
            type,
            flags or LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            params.fitInsetsTypes = 0
        }
        params.place()
        // Android can refuse while the service is stopping
        runCatching { windows.addView(view, params) }.onSuccess {
            this.view = view
            this.params = params
        }
    }

    /** Returns false if the window is gone. */
    fun move(place: LayoutParams.() -> Unit): Boolean {
        val view = view ?: return false
        val params = params ?: return false
        params.place()
        return runCatching { windows.updateViewLayout(view, params) }
            .onFailure { remove() }
            .isSuccess
    }

    fun remove() {
        val old = view ?: return
        view = null
        params = null
        // Android may have removed it already
        runCatching { windows.removeViewImmediate(old) }
    }

    val screenHeight: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windows.currentWindowMetrics.bounds.height()
        } else {
            context.resources.displayMetrics.heightPixels
        }

    val screenWidth: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windows.currentWindowMetrics.bounds.width()
        } else {
            context.resources.displayMetrics.widthPixels
        }

    /** An overlay gets no insets: its own buttons have to stay off those of the phone. */
    val navigationBarHeight: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windows.currentWindowMetrics.windowInsets
                .getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom
        } else {
            context.dp(NAVIGATION_BAR_DP)
        }

    /** The kind of window that needs the permission to draw over other apps, if it was given. */
    val appType: Int
        get() = if (Settings.canDrawOverlays(context)) {
            LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        }

    private companion object {
        const val NAVIGATION_BAR_DP = 48f
    }
}
