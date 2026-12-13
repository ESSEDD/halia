package com.antiscroll.app

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.antiscroll.app.screens.HomeScreen
import com.antiscroll.app.screens.ProtectionScreen
import com.antiscroll.app.screens.Screen
import com.antiscroll.app.screens.SettingsScreen
import com.antiscroll.app.screens.StatsScreen
import com.antiscroll.app.ui.MATCH
import com.antiscroll.app.ui.Palette
import com.antiscroll.app.ui.Ui
import com.antiscroll.app.ui.W
import com.antiscroll.app.ui.WRAP
import com.antiscroll.app.ui.font
import com.antiscroll.app.ui.lp
import com.antiscroll.app.ui.onTap
import com.antiscroll.app.ui.rounded
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class MainActivity : AppCompatActivity() {

    lateinit var prefs: PrefsManager
        private set
    lateinit var stats: StatsManager
        private set
    lateinit var ui: Ui
        private set

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var screens: List<Screen>
    private lateinit var scrolls: List<ScrollView>
    private lateinit var navItems: List<LinearLayout>
    private lateinit var avatarText: TextView
    private var currentTab = TAB_HOME
    private var topInset = 0
    private var bottomInset = 0

    private var notificationCallback: ((Boolean) -> Unit)? = null
    private val notificationLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
            notificationCallback?.invoke(granted)
            notificationCallback = null
        }

    fun requestNotifications(callback: (Boolean) -> Unit) {
        if (Perms.notificationsGranted(this) || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
            callback(true)
            return
        }
        notificationCallback = callback
        notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    // --- Candado consciente -------------------------------------------------
    private var pendingDisable: (() -> Unit)? = null
    private val lockLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) pendingDisable?.invoke()
            pendingDisable = null
            refreshAll()
        }

    /**
     * Lowering a protection goes through the mindful lock (30 s breathing + confirmation).
     * The switch snaps back immediately; [apply] only runs if the user confirms.
     */
    fun guardDisable(what: String, apply: () -> Unit) {
        if (!prefs.protectionLock) {
            apply()
            refreshAll()
            return
        }
        pendingDisable = apply
        lockLauncher.launch(Intent(this, ProtectionLockActivity::class.java).putExtra(ProtectionLockActivity.EXTRA_WHAT, what))
        refreshAll()
    }

    private val ticker = object : Runnable {
        override fun run() {
            screens.getOrNull(currentTab)?.onTick()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PrefsManager(this)
        stats = StatsManager(this)
        ui = Ui(this)

        if (!prefs.onboardingCompleted) {
            startActivity(Intent(this, OnboardingActivity::class.java))
            finish()
            return
        }

        WindowCompat.setDecorFitsSystemWindows(window, false)
        screens = listOf(HomeScreen(this), ProtectionScreen(this), StatsScreen(this), SettingsScreen(this))
        setContentView(buildRoot())

        currentTab = savedInstanceState?.getInt(STATE_TAB) ?: intent.getIntExtra(EXTRA_TAB, TAB_HOME)
        selectTab(currentTab, animate = false)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (currentTab != TAB_HOME) selectTab(TAB_HOME) else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasExtra(EXTRA_TAB)) selectTab(intent.getIntExtra(EXTRA_TAB, TAB_HOME))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_TAB, currentTab)
    }

    override fun onResume() {
        super.onResume()
        if (!::screens.isInitialized) return
        NightSummary.schedule(this)
        WeeklySummary.schedule(this)
        HaliaGuard.schedule(this)
        HaliaGuard.check(this)
        HaliaWidget.updateAll(this)
        refreshAvatar()
        renderCurrent()
        handler.post(ticker)
    }

    override fun onPause() {
        handler.removeCallbacks(ticker)
        super.onPause()
    }

    // ---------------------------------------------------------------------
    // Navigation
    // ---------------------------------------------------------------------

    fun selectTab(index: Int, animate: Boolean = true) {
        currentTab = index.coerceIn(0, screens.size - 1)
        scrolls.forEachIndexed { i, s -> s.visibility = if (i == currentTab) View.VISIBLE else View.GONE }
        navItems.forEachIndexed { i, item -> styleNavItem(item, i == currentTab) }
        renderCurrent()
        val content = (scrolls[currentTab].getChildAt(0) as? ViewGroup) ?: return
        if (animate) {
            content.alpha = 0f
            content.translationY = ui.dp(10).toFloat()
            content.animate().alpha(1f).translationY(0f).setDuration(260L)
                .setInterpolator(DecelerateInterpolator()).start()
        }
    }

    /** Re-renders the visible screen (cheap: screens rebuild their own content). */
    fun renderCurrent() {
        val scroll = scrolls[currentTab]
        val container = scroll.getChildAt(0) as LinearLayout
        screens[currentTab].render(container)
        // Content may have shrunk: clamp the scroll position so the screen never shows blank space
        scroll.post {
            val max = (container.height - scroll.height).coerceAtLeast(0)
            if (scroll.scrollY > max) scroll.scrollTo(0, max)
        }
    }

    /** Posted so it is safe to call from inside a view's own click/check listener. */
    fun refreshAll() {
        scrolls[currentTab].post { renderCurrent() }
    }

    // ---------------------------------------------------------------------
    // Layout
    // ---------------------------------------------------------------------

    private fun buildRoot(): View {
        val root = FrameLayout(this).apply { setBackgroundColor(Palette.SURFACE) }

        scrolls = screens.map {
            ScrollView(this).apply {
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                clipToPadding = false
                addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(ui.dp(20), 0, ui.dp(20), 0)
                }, FrameLayout.LayoutParams(MATCH, WRAP))
            }
        }
        scrolls.forEach { root.addView(it, FrameLayout.LayoutParams(MATCH, MATCH)) }

        val header = buildHeader()
        root.addView(header, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP))

        val nav = buildNav()
        root.addView(nav, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM))

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topInset = bars.top
            bottomInset = bars.bottom
            header.setPadding(ui.dp(16), bars.top + ui.dp(8), ui.dp(16), ui.dp(10))
            nav.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), bars.bottom + ui.dp(8))
            header.post {
                nav.post {
                    scrolls.forEach { s ->
                        val c = s.getChildAt(0)
                        c.setPadding(c.paddingLeft, header.height + ui.dp(4), c.paddingRight, nav.height + ui.dp(28))
                    }
                }
            }
            insets
        }
        return root
    }

    private fun buildHeader(): View = ui.hbox {
        setBackgroundColor(Palette.SURFACE)
        elevation = ui.dp(2).toFloat()
        val logo = android.widget.ImageView(this@MainActivity).apply {
            setImageResource(R.drawable.ic_app_emblem)
            layoutParams = LinearLayout.LayoutParams(ui.dp(38), ui.dp(38))
            contentDescription = "Halia"
        }
        addView(logo)
        addView(ui.vbox {
            addView(ui.text("HALIA", 11f, Palette.PRIMARY, W.SEMIBOLD, letterSpacing = 0.18f))
            addView(ui.text("Tu Espacio", 18f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(WRAP, WRAP, top = ui.dp(2)) })
        }.apply { lp(0, WRAP, 1f, start = ui.dp(10)) })

        avatarText = ui.text("", 14f, Palette.ON_PRIMARY, W.BOLD, gravity = Gravity.CENTER)
        val avatar = FrameLayout(this@MainActivity).apply {
            background = rounded(Palette.PRIMARY, ui.dp(17).toFloat())
            addView(avatarText, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(ui.icon(R.drawable.ic_person, Palette.ON_PRIMARY, 18).apply {
                layoutParams = FrameLayout.LayoutParams(ui.dp(18), ui.dp(18), Gravity.CENTER)
                tag = "avatar_icon"
            })
            onTap { editName() }
            contentDescription = "Tu perfil"
        }
        addView(avatar, LinearLayout.LayoutParams(ui.dp(34), ui.dp(34)))
    }

    private fun refreshAvatar() {
        val name = prefs.userName
        avatarText.text = name.firstOrNull()?.uppercase() ?: ""
        (avatarText.parent as ViewGroup).findViewWithTag<View>("avatar_icon")?.visibility =
            if (name.isBlank()) View.VISIBLE else View.GONE
    }

    fun editName() {
        val input = EditText(this).apply {
            setText(prefs.userName)
            hint = "Tu nombre (opcional)"
            setSingleLine()
            setTextColor(Palette.ON_SURFACE)
            setHintTextColor(Palette.OUTLINE)
        }
        val wrap = FrameLayout(this).apply {
            setPadding(ui.dp(22), ui.dp(8), ui.dp(22), 0)
            addView(input)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Cómo quieres que te llamemos?")
            .setMessage("Se guarda solo en tu móvil.")
            .setView(wrap)
            .setPositiveButton("Guardar") { _, _ ->
                prefs.userName = input.text?.toString().orEmpty()
                refreshAvatar()
                renderCurrent()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private data class NavSpec(val label: String, val icon: Int)

    private fun buildNav(): View {
        val specs = listOf(
            NavSpec("Tu Espacio", R.drawable.ic_spa),
            NavSpec("Protección", R.drawable.ic_shield),
            NavSpec("Estadísticas", R.drawable.ic_query_stats),
            NavSpec("Ajustes", R.drawable.ic_settings)
        )
        val bar = ui.hbox(Gravity.CENTER) {
            background = rounded(Palette.SURFACE_LOW, 0f)
            elevation = ui.dp(12).toFloat()
        }
        navItems = specs.mapIndexed { i, spec ->
            ui.vbox(Gravity.CENTER_HORIZONTAL) {
                setPadding(ui.dp(4), ui.dp(8), ui.dp(4), ui.dp(8))
                addView(ui.icon(spec.icon, Palette.ON_VARIANT, 24).apply { tag = "icon" })
                addView(ui.text(spec.label, 12f, Palette.ON_VARIANT, W.MEDIUM, gravity = Gravity.CENTER, maxLines = 1).apply {
                    tag = "label"
                    lp(WRAP, WRAP, top = ui.dp(4))
                })
                onTap { selectTab(i) }
            }.also { bar.addView(it, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = ui.dp(4); marginEnd = ui.dp(4) }) }
        }
        return bar
    }

    private fun styleNavItem(item: LinearLayout, selected: Boolean) {
        val color = if (selected) Palette.PRIMARY else Palette.ON_VARIANT
        item.background = if (selected) rounded(Palette.alpha(Palette.PRIMARY, 0.10f), ui.dp(18).toFloat()) else null
        (item.findViewWithTag<View>("icon") as android.widget.ImageView).imageTintList =
            android.content.res.ColorStateList.valueOf(color)
        (item.findViewWithTag<View>("label") as TextView).apply {
            setTextColor(color)
            typeface = context.font(if (selected) W.SEMIBOLD else W.MEDIUM)
        }
    }

    companion object {
        const val EXTRA_TAB = "extra_tab"
        private const val STATE_TAB = "state_tab"
        const val TAB_HOME = 0
        const val TAB_PROTECTION = 1
        const val TAB_STATS = 2
        const val TAB_SETTINGS = 3
    }
}
