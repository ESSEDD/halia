package app.halia

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.Rect
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import java.time.Duration
import org.json.JSONObject
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.RealObject
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowAccessibilityNodeInfo
import org.robolectric.shadows.ShadowAccessibilityRecord
import org.robolectric.shadows.ShadowWindowManagerImpl
import org.robolectric.util.ReflectionHelpers

/**
 * The accessibility service running on a phone where the test decides what is on screen and which
 * events Android sends. Needs [FindableNode]. The stored data has to be loaded before.
 */
class FakePhone {

    private val controller = Robolectric.buildService(AntiScrollAccessibilityService::class.java)
    private val service = controller.create().get()
    private val shadow = shadowOf(service as AccessibilityService)
    private var ownScreen: ActivityController<Activity>? = null

    init {
        wait(Duration.ofMinutes(1)) // the clock starts at 0, which means "never" to the cooldowns
        ReflectionHelpers.callInstanceMethod<Unit>(service, "onServiceConnected")
        idle()
    }

    val signals: ServiceSignals get() = service.signals

    /** BACK, HOME... in order. */
    val globalActions: List<Int> get() = shadow.globalActionsPerformed

    private val overlays: List<View>
        get() {
            val windows = service.getSystemService(WindowManager::class.java)
            return Shadow.extract<ShadowWindowManagerImpl>(windows).views
        }

    val overlayCount: Int get() = overlays.size

    /** The texts of every overlay of Halia on screen. */
    val overlayTexts: List<String> get() = overlays.flatMap { it.texts() }

    /** The pause that the service opened since the last call, or null. */
    fun openedPause(): ComponentName? = openedScreen()?.component

    fun openedScreen(): Intent? = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity

    /** What TalkBack calls them. */
    val overlayLabels: List<String>
        get() = overlays.mapNotNull { it.contentDescription?.toString() }

    /** Taps the overlay that TalkBack calls [label]. */
    fun tapOverlay(label: String) {
        overlays.single { it.contentDescription == label }.performClick()
        idle()
    }

    /** Presses the button that says [text] in an overlay. */
    fun pressOverlay(text: String) {
        overlays.firstNotNullOf { it.find(text) }.performClick()
        idle()
    }

    private fun View.find(text: String): View? = when (this) {
        is TextView -> takeIf { "${it.text}" == text }
        is ViewGroup -> (0 until childCount).firstNotNullOfOrNull { getChildAt(it).find(text) }
        else -> null
    }

    /** Puts [root] on screen without any event. Null: there is no active window. */
    fun show(root: AccessibilityNodeInfo?) = shadow.setRootInActiveWindow(root)

    /** [pkg] opens: its window becomes the active one, and Android says so. */
    fun open(pkg: String, root: AccessibilityNodeInfo = emptyScreen(pkg)) {
        show(root)
        closeOwn()
        send(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, pkg)
    }

    /** One of Halia's screens opens on top, and Android does not tell the service. */
    fun openOwn() {
        show(emptyScreen(service.packageName))
        ownScreen = Robolectric.buildActivity(Activity::class.java).setup()
        idle()
    }

    private fun closeOwn() {
        ownScreen?.pause()
        ownScreen = null
    }

    fun content(pkg: String) = send(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED, pkg)

    fun send(
        type: Int,
        pkg: String,
        source: AccessibilityNodeInfo? = null,
        fill: AccessibilityEvent.() -> Unit = {}
    ) {
        val event = AccessibilityEvent.obtain(type).apply {
            packageName = pkg
            fill()
        }
        if (source != null) {
            Shadow.extract<ShadowAccessibilityRecord>(event).setSourceNode(source)
        }
        service.onAccessibilityEvent(event)
        idle()
    }

    fun scroll(pkg: String, source: AccessibilityNodeInfo, deltaY: Int, scrollY: Int) =
        send(AccessibilityEvent.TYPE_VIEW_SCROLLED, pkg, source) {
            scrollDeltaX = 0
            scrollDeltaY = deltaY
            this.scrollY = scrollY
        }

    fun wait(time: Duration) = shadowOf(Looper.getMainLooper()).idleFor(time)

    fun idle() = shadowOf(Looper.getMainLooper()).idle()

    fun stop() {
        controller.destroy()
    }

    private fun View.texts(): List<String> = when (this) {
        is TextView -> listOf(text.toString())
        is ViewGroup -> (0 until childCount).flatMap { getChildAt(it).texts() }
        else -> emptyList()
    }
}

fun emptyScreen(pkg: String): AccessibilityNodeInfo =
    AccessibilityNodeInfo.obtain().apply { packageName = pkg }

/** One of the captured screens of the `:detection` tests, as Android would hand it over. */
fun capturedScreen(
    name: String,
    pkg: String,
    change: (String) -> String = { it }
): AccessibilityNodeInfo =
    checkNotNull(FakePhone::class.java.getResourceAsStream("/screens/$name.json")) { name }
        .bufferedReader().use { node(JSONObject(change(it.readText())), pkg) }

/** The format is that of `JsonScreenNode` in `:detection`. */
fun node(json: JSONObject, pkg: String): AccessibilityNodeInfo {
    val node = emptyScreen(pkg)
    val b = json.getJSONArray("b")
    node.setBoundsInScreen(Rect(b.getInt(0), b.getInt(1), b.getInt(2), b.getInt(3)))
    node.viewIdResourceName = json.opt("id") as String?
    node.className = json.opt("class") as String?
    node.text = json.opt("text") as String?
    node.contentDescription = json.opt("desc") as String?
    node.isVisibleToUser = !json.optBoolean("hidden")
    node.isClickable = json.optBoolean("click")
    node.isSelected = json.optBoolean("selected")
    val shadow = Shadow.extract<FindableNode>(node)
    json.objects("kids").forEach { shadow.addChild(node(it, pkg)) }
    json.objects("unlisted").forEach { shadow.unlisted += node(it, pkg) }
    return node
}

private fun JSONObject.objects(name: String): List<JSONObject> =
    optJSONArray(name)?.let { all -> List(all.length(), all::getJSONObject) }.orEmpty()

/** Robolectric's nodes do not search in their children. */
@Implements(AccessibilityNodeInfo::class)
open class FindableNode : ShadowAccessibilityNodeInfo() {

    @RealObject
    private lateinit var node: AccessibilityNodeInfo

    /** Nodes that searches find but no parent lists as a child. */
    val unlisted = mutableListOf<AccessibilityNodeInfo>()

    @Implementation
    protected fun findAccessibilityNodeInfosByViewId(id: String): List<AccessibilityNodeInfo> =
        subtree().filter { it.viewIdResourceName == id }

    @Implementation
    protected fun findAccessibilityNodeInfosByText(text: String): List<AccessibilityNodeInfo> =
        subtree().filter {
            it.text?.contains(text, ignoreCase = true) == true ||
                it.contentDescription?.contains(text, ignoreCase = true) == true
        }

    private fun subtree(): List<AccessibilityNodeInfo> {
        val kids = List(node.childCount) { node.getChild(it) }
        return listOf(node) +
            (unlisted + kids).flatMap { Shadow.extract<FindableNode>(it).subtree() }
    }
}
