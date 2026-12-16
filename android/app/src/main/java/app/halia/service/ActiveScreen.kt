package app.halia.service

import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.os.Build
import android.view.WindowManager
import app.halia.AccessibilityScreenNode
import app.halia.detection.ScreenNode
import app.halia.detection.ScreenSize
import javax.inject.Inject

/** What is on screen, read only when somebody asks. */
class ActiveScreen @Inject constructor(private val service: AccessibilityService) {

    /** The package of the active window, or null when there is none. */
    val app: String? get() = service.rootInActiveWindow?.packageName?.toString()

    val root: ScreenNode? get() = service.rootInActiveWindow?.let(::AccessibilityScreenNode)

    val isLandscape: Boolean
        get() = service.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val size: ScreenSize
        get() {
            val metrics = service.resources.displayMetrics
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val windows = service.getSystemService(WindowManager::class.java)
                val bounds = windows.currentWindowMetrics.bounds
                ScreenSize(bounds.width(), bounds.height(), metrics.density)
            } else {
                ScreenSize(metrics.widthPixels, metrics.heightPixels, metrics.density)
            }
        }

    /** The screen of [pkg], or null when another app is in the foreground. */
    fun rootOf(pkg: String): ScreenNode? = service.rootInActiveWindow
        ?.takeIf { it.packageName?.toString() == pkg }
        ?.let(::AccessibilityScreenNode)
}
