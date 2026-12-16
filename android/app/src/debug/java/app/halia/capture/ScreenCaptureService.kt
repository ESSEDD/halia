package app.halia.capture

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import app.halia.AccessibilityScreenNode
import app.halia.AppTargets
import app.halia.detection.InstagramSensor
import app.halia.detection.ScreenNode
import app.halia.detection.YouTubeSensor
import java.io.File

/**
 * Debug builds only. Saves the screen of Instagram, YouTube, TikTok or Facebook, sanitised, to the app's
 * private files, to be used as a test fixture. How to use it: "New captures" in AGENTS.md.
 *
 * For Facebook it also saves the last events, without any text (see [EventTrace]): it is not known
 * yet what it says when a video changes.
 *
 * It is a separate service so that nothing about capturing exists in Halia's own, and it only
 * acts when asked from adb: the trigger needs the DUMP permission, which apps cannot hold.
 */
class ScreenCaptureService : AccessibilityService() {

    private val events = EventTrace()

    private val trigger = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            capture(intent.getStringExtra(EXTRA_NAME).orEmpty())
        }
    }

    override fun onServiceConnected() {
        ContextCompat.registerReceiver(
            this,
            trigger,
            IntentFilter(ACTION),
            Manifest.permission.DUMP,
            null,
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    override fun onUnbind(intent: Intent?): Boolean {
        unregisterReceiver(trigger)
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.packageName == AppTargets.FACEBOOK) events.add(event)
    }

    override fun onInterrupt() = Unit

    private fun capture(name: String) {
        // Read the app itself, not a cached copy from before the last scroll
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) clearCache()
        val root = rootInActiveWindow
        val pkg = root?.packageName?.toString().orEmpty()
        val isSupported = pkg == AppTargets.INSTAGRAM ||
            pkg == AppTargets.YOUTUBE ||
            pkg == AppTargets.FACEBOOK ||
            AppTargets.isTikTok(pkg)
        if (root == null || !isSupported || !NAME.matches(name)) {
            Log.w(TAG, "Not captured: needs a supported app in front and a name like app-screen")
            return
        }
        val tabs = if (pkg == AppTargets.FACEBOOK) ScreenSanitizer.FACEBOOK_TABS else emptyList()
        val file = File(filesDir, "captures/$name.json")
        file.parentFile?.mkdirs()
        file.writeText(
            ScreenWriter(ScreenSanitizer(tabs))
                .write(AccessibilityScreenNode(root), unlisted(root, tabs))
        )
        if (pkg == AppTargets.FACEBOOK) {
            File(filesDir, "captures/$name-events.txt").writeText(events.write())
        }
        Log.i(TAG, "Captured $name")
    }

    /** See [ScreenWriter.write]. */
    private fun unlisted(root: AccessibilityNodeInfo, tabs: List<String>): List<ScreenNode> {
        fun listed(node: AccessibilityNodeInfo): List<AccessibilityNodeInfo> = listOf(node) +
            (0 until node.childCount).mapNotNull { node.getChild(it) }.flatMap(::listed)

        val found = (InstagramSensor.lookupIds + YouTubeSensor.lookupIds)
            .flatMap { root.findAccessibilityNodeInfosByViewId(it) } +
            (ScreenSanitizer.LABELS + tabs + "@").flatMap {
                root.findAccessibilityNodeInfosByText(it)
            }
        return (found.toSet() - listed(root).toSet()).map(::AccessibilityScreenNode)
    }

    private companion object {
        const val TAG = "HaliaCapture"
        const val ACTION = "app.halia.CAPTURE"
        const val EXTRA_NAME = "name"
        val NAME = Regex("[a-z0-9-]+")
    }
}
