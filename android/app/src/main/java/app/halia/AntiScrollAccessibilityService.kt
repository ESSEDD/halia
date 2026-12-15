package app.halia

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import app.halia.domain.quota.FeedVideoCounter
import app.halia.domain.quota.VideoQuota
import app.halia.domain.schedule.FocusRules
import app.halia.domain.session.SessionRules
import app.halia.domain.session.TimeGate
import app.halia.domain.usage.UsageMeter
import kotlin.math.abs

class AntiScrollAccessibilityService : AccessibilityService() {

    private lateinit var prefs: PrefsManager
    private lateinit var buttonOverlay: ButtonBlockerOverlay
    private lateinit var exploreOverlay: ExploreBlockerOverlay
    private lateinit var shelfOverlay: ExploreBlockerOverlay
    private var ytFeedNode: AccessibilityNodeInfo? = null
    private var lastExploreScanMs: Long = 0L
    private lateinit var sessionTimerOverlay: SessionTimerOverlay
    private val mainHandler = Handler(Looper.getMainLooper())

    private var currentPackage: String = ""
    private var lastPromptLaunchMs: Long = 0L
    private var lastTreeScanMs: Long = 0L
    private var consecutiveButtonMisses: Int = 0

    // Short-form viewer (Reels / Shorts opened via DM or link) state
    private var inShortFormViewer: Boolean = false
    private var viewerEnteredMs: Long = 0L
    private var initialScrollIndex: Int = -1
    private var initialCreatorSignature: String? = null
    private var lastBackActionMs: Long = 0L

    // Real foreground-time measurement for statistics
    private var usagePkg: String? = null
    private var usageStartMs: Long = 0L
    private var ownUiForeground: Boolean = false
    private var lastOwnUiCheckMs: Long = 0L

    /** Seconds recorded in the current measuring run (for the diagnostic log only). */
    private var usageRunSec: Int = 0
    private val usageFlushRunnable = object : Runnable {
        override fun run() {
            val pkg = usagePkg ?: return
            // Never trust the last event blindly: confirm (package name only, once a minute) that
            // the measured app is really still on screen. Otherwise a missed exit event (PiP,
            // mini-player, background notification) keeps counting for hours.
            val fg = rootInActiveWindow?.packageName?.toString()
            if (fg != pkg && fg != packageName) {
                // The last minute can't be attributed reliably: discard it rather than guess
                stopUsage("verify: foreground is ${diagName(fg)}", record = false)
                return
            }
            flushUsage()
            mainHandler.postDelayed(this, 60_000L)
        }
    }

    // TikTok: the feed IS the app, so we count new videos instead of covering a tab
    private val ttCounter = FeedVideoCounter()

    // Battery: full event stream only while a supervised app is in the foreground
    private var fullEventsEnabled = true

    private var expiryRunnable: Runnable? = null
    private var scheduledExpiryPackage: String? = null

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                stopUsage("screen off")
                if (::prefs.isInitialized) prefs.clearAllSessions()
                if (::buttonOverlay.isInitialized) buttonOverlay.hide()
                if (::exploreOverlay.isInitialized) {
                    exploreOverlay.hide()
                    shelfOverlay.hide()
                }
                if (::sessionTimerOverlay.isInitialized) sessionTimerOverlay.hide()
                cancelExpiryTimer()
                resetShortFormState()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        prefs = PrefsManager(this)
        HaliaGuard.clear(this)
        HaliaGuard.schedule(this)
        HaliaWidget.updateAll(this)
        buttonOverlay = ButtonBlockerOverlay(this)
        exploreOverlay = ExploreBlockerOverlay(this)
        shelfOverlay =
            ExploreBlockerOverlay(
                this,
                minHeightPx = (36 * resources.displayMetrics.density).toInt()
            ).apply {
                onSwipe = { forward ->
                    ytFeedNode?.performAction(
                        if (forward) {
                            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                        } else {
                            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                        }
                    )
                    mainHandler.postDelayed({
                        if (currentPackage == AppTargets.YOUTUBE) {
                            scanViewerStateThrottled(AppTargets.YOUTUBE, force = true)
                        }
                    }, 350L)
                }
                onTap = { buttonOverlay.showHint("Shorts en pausa · Tu atención vale más") }
            }
        sessionTimerOverlay = SessionTimerOverlay(this, prefs)
        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
        NightSummary.schedule(this)
        setFullEvents(false)
        DiagLog.log(this, "SERVICE connected")
        // If the service (re)starts while a supervised app is already open, pick it up.
        scheduleForegroundRecheck()
    }

    /**
     * Battery optimisation: outside Instagram / YouTube / TikTok we only listen to window
     * changes (a handful per minute). Content, scroll and click events — which fire constantly
     * in every app — are subscribed to only while a supervised app is on screen.
     */
    private fun setFullEvents(enabled: Boolean) {
        if (fullEventsEnabled == enabled) return
        val info = serviceInfo ?: return
        info.eventTypes = if (enabled) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_SCROLLED or
                AccessibilityEvent.TYPE_VIEW_CLICKED
        } else {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        }
        serviceInfo = info
        fullEventsEnabled = enabled
    }

    override fun onUnbind(intent: Intent?): Boolean {
        // Service turned off (by the user or the system): let the user know right away
        HaliaGuard.notifyDisabled(this)
        HaliaWidget.updateAll(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: Exception) {
            // Ignore if not registered
        }
        cancelExpiryTimer()
        if (::prefs.isInitialized) stopUsage("service destroyed")
        DiagLog.log(this, "SERVICE destroyed")
        mainHandler.removeCallbacks(usageFlushRunnable)
        mainHandler.removeCallbacks(foregroundRecheck)
        mainHandler.removeCallbacks(focusBoundaryRunnable)
        mainHandler.removeCallbacks(trailingScan)
        if (::buttonOverlay.isInitialized) {
            buttonOverlay.hide()
            exploreOverlay.hide()
            shelfOverlay.hide()
        }
        if (::sessionTimerOverlay.isInitialized) {
            sessionTimerOverlay.hide()
        }
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    override fun onInterrupt() {
        if (::buttonOverlay.isInitialized) {
            buttonOverlay.hide()
            exploreOverlay.hide()
            shelfOverlay.hide()
        }
        if (::sessionTimerOverlay.isInitialized) {
            sessionTimerOverlay.hide()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!::prefs.isInitialized) return
        if (::sessionTimerOverlay.isInitialized) {
            sessionTimerOverlay.onOrientationChanged()
        }
        if (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            if (::buttonOverlay.isInitialized) buttonOverlay.hide()
            if (::exploreOverlay.isInitialized) {
                exploreOverlay.hide()
                shelfOverlay.hide()
            }
        } else if (currentPackage in AppTargets.ALL) {
            scanViewerStateThrottled(currentPackage, force = true)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !::prefs.isInitialized) return

        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isEmpty()) return

        // Ignore transient system UI & keyboard windows so we don't lose track of IG/YT
        if (pkg == "com.android.systemui" || pkg.contains("inputmethod")) {
            return
        }

        // Ignore our own overlay windows; only hide overlays when MainActivity or TimePromptActivity opens
        if (pkg == packageName) {
            val cls = event.className?.toString().orEmpty()
            // Our overlay windows (shield, timer bar, hints) also fire window events but the user
            // is still inside the supervised app: only a real Halia screen (an Activity) stops it.
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                cls.endsWith("Activity")
            ) {
                ownUiForeground = true
                stopUsage("Halia screen ${cls.substringAfterLast('.')}")
                if (cls.endsWith("MainActivity") || cls.endsWith("TimePromptActivity")) {
                    buttonOverlay.hide()
                    exploreOverlay.hide()
                    shelfOverlay.hide()
                    sessionTimerOverlay.hide()
                }
            }
            return
        }

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (BuildConfig.DEBUG) {
                android.util.Log.d(
                    "AntiScroll",
                    "window: $pkg / ${event.className}"
                )
            }
            // Some launchers / system components emit spurious window events while a supervised
            // app is still on screen (e.g. rapid taps on the shield). Verify the real foreground
            // app (package name only) before treating it as "the user left".
            if (pkg !in AppTargets.ALL && currentPackage in AppTargets.ALL) {
                val activePkg = rootInActiveWindow?.packageName?.toString()
                if (activePkg != null && activePkg in AppTargets.ALL) {
                    if (BuildConfig.DEBUG) {
                        android.util.Log.d(
                            "AntiScroll",
                            "ignored spurious window event, still in $activePkg"
                        )
                    }
                    // Re-verify shortly in case the event was a real exit caught mid-transition
                    scheduleForegroundRecheck()
                    return
                }
            }
            onForegroundApp(pkg)
            if (pkg !in AppTargets.ALL) scheduleForegroundRecheck()
            return
        }

        if (pkg !in AppTargets.ALL) {
            return
        }
        if (ownUiForeground) {
            // Returning from our pause screen doesn't always emit a window event for the app.
            // Confirm (package name only, throttled) that the supervised app is back on screen.
            val now = SystemClock.elapsedRealtime()
            if (now - lastOwnUiCheckMs > 1000L) {
                lastOwnUiCheckMs = now
                if (rootInActiveWindow?.packageName?.toString() == pkg) ownUiForeground = false
            }
        }
        if (!ownUiForeground) startUsage(pkg, "content event ${event.eventType}")

        // Ensure currentPackage and timer bar stay in sync when returning from TimePromptActivity
        if (currentPackage != pkg) {
            currentPackage = pkg
            handleTimeGate(pkg)
        } else if (isGated(pkg) && prefs.isSessionActive(pkg)) {
            if (!sessionTimerOverlay.isShowingFor(pkg)) {
                sessionTimerOverlay.showFor(pkg)
                scheduleExpiryCheck(pkg)
            }
        }

        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                if (prefs.isShortFormBlockingEnabled(pkg)) {
                    handleTabClickBlock(pkg, event)
                }
                scanViewerStateThrottled(pkg, force = false)
            }

            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                if (AppTargets.isTikTok(pkg)) {
                    handleTikTokScroll(pkg, event)
                    return
                }
                if (prefs.isShortFormBlockingEnabled(pkg)) {
                    handleScrollEvent(pkg, event)
                    followNavBarWhileScrolling(pkg)
                }
            }

            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                scanViewerStateThrottled(pkg, force = false)
            }
        }
    }

    /** Applies a (verified) foreground app change. */
    private fun onForegroundApp(pkg: String) {
        val previousPackage = currentPackage
        currentPackage = pkg
        ownUiForeground = false

        if (previousPackage in AppTargets.ALL && previousPackage != pkg) {
            prefs.markAppLeft(previousPackage)
        }

        if (pkg !in AppTargets.ALL) {
            mainHandler.removeCallbacks(focusBoundaryRunnable)
            setFullEvents(false)
            stopUsage("foreground is ${diagName(pkg)}")
            buttonOverlay.hide()
            exploreOverlay.hide()
            shelfOverlay.hide()
            sessionTimerOverlay.hide()
            cancelExpiryTimer()
            resetShortFormState()
            return
        }
        setFullEvents(!AppTargets.isTextFeed(pkg))
        startUsage(pkg, "window of $pkg")

        if (previousPackage != pkg) {
            buttonOverlay.hide()
            exploreOverlay.hide()
            shelfOverlay.hide()
            consecutiveButtonMisses = 0
            resetShortFormState()
            if (AppTargets.isTikTok(pkg)) {
                ttCounter.onAppEntered(sessionActive = prefs.isSessionActive(pkg))
            }
        }

        handleTimeGate(pkg)
        scanViewerStateThrottled(pkg, force = true)
    }

    private val foregroundRecheck = Runnable {
        val fg = rootInActiveWindow?.packageName?.toString() ?: return@Runnable
        if (fg == packageName ||
            fg == "com.android.systemui" ||
            fg.contains("inputmethod")
        ) {
            return@Runnable
        }
        if (fg != currentPackage && (fg in AppTargets.ALL || currentPackage in AppTargets.ALL)) {
            if (BuildConfig.DEBUG) android.util.Log.d("AntiScroll", "recheck: foreground is $fg")
            onForegroundApp(fg)
        }
    }

    /**
     * App launches can be masked by a launcher event fired during the opening animation.
     * Re-verify the real foreground app shortly after (package name only, two cheap checks).
     */
    private fun scheduleForegroundRecheck() {
        mainHandler.removeCallbacks(foregroundRecheck)
        mainHandler.postDelayed(foregroundRecheck, 500L)
        mainHandler.postDelayed(foregroundRecheck, 1500L)
    }

    // -------------------------------------------------------------------------
    // Real usage measurement
    // -------------------------------------------------------------------------

    private fun startUsage(pkg: String, reason: String) {
        if (usagePkg == pkg) return
        stopUsage("switch to $pkg")
        usagePkg = pkg
        usageStartMs = SystemClock.elapsedRealtime()
        usageRunSec = 0
        DiagLog.log(this, "START $pkg ($reason)")
        mainHandler.removeCallbacks(usageFlushRunnable)
        mainHandler.postDelayed(usageFlushRunnable, 60_000L)
    }

    /** Ends the current measuring run; [record] = false discards the unflushed tail. */
    private fun stopUsage(reason: String, record: Boolean = true) {
        val pkg = usagePkg ?: return
        if (record) flushUsage()
        DiagLog.log(
            this,
            "STOP  $pkg after ${usageRunSec}s ($reason${if (record) "" else ", last chunk discarded"})"
        )
        usagePkg = null
        usageRunSec = 0
        mainHandler.removeCallbacks(usageFlushRunnable)
    }

    /** For the diagnostic log: supervised apps by name, anything else anonymised (privacy). */
    private fun diagName(pkg: String?): String = when {
        pkg == null -> "none"
        pkg in AppTargets.ALL -> pkg
        else -> "other app"
    }

    /** Records the time since the last flush and keeps measuring. */
    private fun flushUsage() {
        val pkg = usagePkg ?: return
        val now = SystemClock.elapsedRealtime()
        // Chunks are flushed every minute, so anything much longer means the process was frozen
        // or the timer stalled: cap it instead of inventing time, and leave a trace.
        val flush = UsageMeter.flush(elapsedMs = now - usageStartMs)
        if (flush.capped) {
            DiagLog.log(
                this,
                "CAP   $pkg chunk ${flush.measuredSeconds}s -> ${UsageMeter.MAX_CHUNK_SEC}s"
            )
        }
        val seconds = flush.recordedSeconds
        if (seconds > 0) StatsManager(this).recordUsage(pkg, seconds)
        usageRunSec += seconds
        usageStartMs = now - flush.carryMs
    }

    // -------------------------------------------------------------------------
    // Time Gate & Top Progress Bar
    // -------------------------------------------------------------------------

    /** The pause applies if the user enabled it, or a focus window currently covers this app. */
    private fun isGated(pkg: String): Boolean = TimeGate.isGated(
        pauseEnabled = prefs.isTimePromptEnabled(pkg),
        focusActive = FocusStore.activeFor(this, pkg) != null
    )

    private fun handleTimeGate(pkg: String) {
        scheduleFocusBoundaryCheck(pkg)
        val focus = FocusStore.activeFor(this, pkg)
        val entry = TimeGate.onEntry(
            pauseEnabled = prefs.isTimePromptEnabled(pkg),
            focusActive = focus != null,
            focusBlocks = focus?.block == true
        )
        if (entry == TimeGate.Entry.FOCUS_BLOCK) {
            // Total block: no session can be granted during the window
            prefs.clearSession(pkg)
            cancelExpiryTimer()
            sessionTimerOverlay.hide()
            launchTimePrompt(pkg, isTimeUp = false, focusBlock = true)
            return
        }
        if (entry == TimeGate.Entry.NOT_GATED) {
            sessionTimerOverlay.hide()
            return
        }

        prefs.expireSessionIfAwayTooLong(pkg)

        if (prefs.isSessionActive(pkg)) {
            sessionTimerOverlay.showFor(pkg)
            scheduleExpiryCheck(pkg)
        } else {
            sessionTimerOverlay.hide()
            launchTimePrompt(pkg, isTimeUp = false)
        }
    }

    private fun scheduleExpiryCheck(pkg: String) {
        val check = SessionRules.expiryCheck(
            isOpen = prefs.isOpenSession(pkg),
            expiryMs = prefs.getSessionExpiryMs(pkg),
            nowMs = System.currentTimeMillis()
        )
        val delayMs = when (check) {
            SessionRules.ExpiryCheck.None -> {
                // Session without timer: nothing to schedule, it ends when the user leaves the app
                if (scheduledExpiryPackage == pkg) cancelExpiryTimer()
                return
            }
            SessionRules.ExpiryCheck.DueNow -> {
                if (currentPackage == pkg && isGated(pkg)) {
                    launchTimePrompt(pkg, isTimeUp = true)
                }
                return
            }
            is SessionRules.ExpiryCheck.After -> check.delayMs
        }

        if (scheduledExpiryPackage == pkg && expiryRunnable != null) {
            return
        }

        cancelExpiryTimer()
        scheduledExpiryPackage = pkg
        val runnable = Runnable {
            scheduledExpiryPackage = null
            expiryRunnable = null
            if (currentPackage == pkg && isGated(pkg) && !prefs.isSessionActive(pkg)) {
                sessionTimerOverlay.hide()
                launchTimePrompt(pkg, isTimeUp = true)
            }
        }
        expiryRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelExpiryTimer() {
        expiryRunnable?.let { mainHandler.removeCallbacks(it) }
        expiryRunnable = null
        scheduledExpiryPackage = null
    }

    // -------------------------------------------------------------------------
    // TikTok: video quota per session + optional strict mode
    // -------------------------------------------------------------------------

    /**
     * The vertical feed pager reports scrollY in whole pages (one page = one video).
     * Only new, never-seen positions count; going back up or refreshing doesn't.
     * Reads only the pager's id and bounds — never any video content.
     */
    private fun handleTikTokScroll(pkg: String, event: AccessibilityEvent) {
        val strict = prefs.blockTikTokScroll
        val quota = VideoQuota.forSession(prefs.promptTikTokTime, prefs.effectiveQuota(pkg))
        if (!VideoQuota.isWatching(strict, quota)) return

        val source = event.source ?: return
        val id = source.viewIdResourceName ?: return
        if (!id.endsWith(":id/viewpager")) return
        val dy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) event.scrollDeltaY else 0

        val rect = Rect()
        source.getBoundsInScreen(rect)
        val outcome = ttCounter.onPagerScrolled(
            strictMode = strict,
            quota = quota,
            scrollY = event.scrollY,
            deltaY = dy,
            pageHeight = rect.height(),
            screenHeight = getScreenHeight()
        )
        when (outcome) {
            FeedVideoCounter.Outcome.None -> Unit
            FeedVideoCounter.Outcome.BlockFeed -> blockTikTokFeed(pkg)
            is FeedVideoCounter.Outcome.QuotaReached -> onTikTokQuotaReached(pkg, outcome.videos)
        }
    }

    private fun blockTikTokFeed(pkg: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBackActionMs < 1300L) return
        lastBackActionMs = now
        ttCounter.onFeedBlocked()
        StatsManager(this).recordScrollBlocked(pkg)
        performGlobalAction(GLOBAL_ACTION_HOME)
        buttonOverlay.showHint("Modo estricto · El feed de TikTok está en pausa")
    }

    private fun onTikTokQuotaReached(pkg: String, videos: Int) {
        StatsManager(this).recordScrollBlocked(pkg)
        ttCounter.onQuotaStop()
        prefs.clearSession(pkg)
        cancelExpiryTimer()
        sessionTimerOverlay.hide()
        launchTimePrompt(pkg, isTimeUp = true, videoQuota = videos)
    }

    // -------------------------------------------------------------------------
    // Focus schedules: one timer at the next window start, no polling
    // -------------------------------------------------------------------------

    private var focusCheckPkg: String? = null
    private val focusBoundaryRunnable = Runnable {
        val pkg = focusCheckPkg ?: return@Runnable
        if (currentPackage == pkg) handleTimeGate(pkg)
    }

    private fun scheduleFocusBoundaryCheck(pkg: String) {
        mainHandler.removeCallbacks(focusBoundaryRunnable)
        val delayMs = FocusRules.boundaryCheckDelay(FocusStore.millisUntilNextStart(this, pkg))
            ?: return
        focusCheckPkg = pkg
        mainHandler.postDelayed(focusBoundaryRunnable, delayMs)
    }

    private fun launchTimePrompt(
        pkg: String,
        isTimeUp: Boolean,
        videoQuota: Int = 0,
        focusBlock: Boolean = false
    ) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastPromptLaunchMs < 1500L) return
        lastPromptLaunchMs = now

        buttonOverlay.hide()
        exploreOverlay.hide()
        shelfOverlay.hide()
        sessionTimerOverlay.hide()

        val intent = Intent(this, TimePromptActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            putExtra(TimePromptActivity.EXTRA_PACKAGE, pkg)
            putExtra(TimePromptActivity.EXTRA_IS_TIME_UP, isTimeUp)
            putExtra(TimePromptActivity.EXTRA_VIDEO_QUOTA, videoQuota)
            putExtra(TimePromptActivity.EXTRA_FOCUS_BLOCK, focusBlock)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            // Ignored if system temporarily restricts launch
        }
    }

    // -------------------------------------------------------------------------
    // Reels / Shorts Tab Click Guard (Fallback if tapped before overlay appears)
    // -------------------------------------------------------------------------

    private fun handleTabClickBlock(pkg: String, event: AccessibilityEvent) {
        val source = event.source
        val id = source?.viewIdResourceName.orEmpty().lowercase()
        val desc = (source?.contentDescription ?: event.contentDescription)
            ?.toString().orEmpty().trim().lowercase()
        val text = (source?.text?.toString() ?: event.text.joinToString(" ")).trim().lowercase()

        val isShortFormTab = when (pkg) {
            AppTargets.INSTAGRAM -> {
                id.endsWith(":id/clips_tab") ||
                    id.contains("clips_tab") ||
                    desc == "reels" ||
                    text == "reels"
            }

            AppTargets.YOUTUBE -> {
                desc == "shorts" ||
                    text == "shorts" ||
                    id.contains("pivot_bar_shorts")
            }

            else -> false
        }

        if (!isShortFormTab) return

        if (source != null) {
            val rect = Rect()
            source.getBoundsInScreen(rect)
            val screenHeight = getScreenHeight()
            if (rect.top < (screenHeight * 0.78f).toInt()) {
                return
            }
        }

        val now = SystemClock.elapsedRealtime()
        if (now - lastBackActionMs < 1200L) return
        lastBackActionMs = now

        mainHandler.postDelayed({
            if (currentPackage == pkg) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                buttonOverlay.showHint(
                    "${AppTargets.getShortFormName(pkg)} bloqueados · Tu atención vale más"
                )
            }
        }, 160L)
    }

    // -------------------------------------------------------------------------
    // Steady Button Overlay + DM Reel / Short Scroll Blocking
    // -------------------------------------------------------------------------

    private fun scanViewerStateThrottled(pkg: String, force: Boolean) {
        if (pkg == AppTargets.INSTAGRAM) scanExploreThrottled(force) else exploreOverlay.hide()

        // TikTok has no Reels/Shorts tab to cover: its feed is handled by handleTikTokScroll()
        if (AppTargets.isTikTok(pkg) || !prefs.isShortFormBlockingEnabled(pkg)) {
            buttonOverlay.hide()
            shelfOverlay.hide()
            resetShortFormState()
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastTreeScanMs < 400L) {
            return
        }
        lastTreeScanMs = now

        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) {
            return
        }

        val commentsOrSheetOpen = isCommentsOrBottomSheetOpen(root, pkg)
        val viewerVisible = isShortFormViewerVisible(root, pkg)

        // 1. Steady non-flickering opaque X overlay over the Reels / Shorts tab button
        if (viewerVisible ||
            commentsOrSheetOpen ||
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        ) {
            consecutiveButtonMisses = 0
            buttonOverlay.hide()
        } else {
            val buttonRect = findShortFormTabButtonFast(root, pkg)
            if (buttonRect != null) {
                consecutiveButtonMisses = 0
                buttonOverlay.showOver(buttonRect, pkg, lastTabIconRect)
            } else {
                buttonOverlay.hide()
            }
        }

        // 1b. YouTube Shorts shelf inside feeds (home, subscriptions, search)
        if (pkg == AppTargets.YOUTUBE) {
            if (viewerVisible ||
                commentsOrSheetOpen ||
                resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            ) {
                shelfOverlay.hide()
            } else {
                scanShortsShelf(root)
            }
        }

        // 2. DM Reel / Short viewer tracking for scroll blocking
        if (viewerVisible) {
            if (!inShortFormViewer) {
                inShortFormViewer = true
                viewerEnteredMs = now
                initialScrollIndex = -1
                initialCreatorSignature = null
            } else if (!commentsOrSheetOpen && now - viewerEnteredMs > 900L) {
                val creator = extractCreatorSignature(root, pkg)
                if (!creator.isNullOrBlank()) {
                    if (initialCreatorSignature == null) {
                        initialCreatorSignature = creator
                    } else if (creator != initialCreatorSignature) {
                        blockScrollAndExit(pkg)
                    }
                }
            }
        } else if (!commentsOrSheetOpen) {
            resetShortFormState()
        }
    }

    // Apps like YouTube slide the bottom bar away while scrolling: keep the shield glued to it
    // with a quick (throttled) rescan during scroll plus one trailing rescan after the animation.
    private var trailingScanPkg: String? = null
    private val trailingScan = Runnable {
        val pkg = trailingScanPkg ?: return@Runnable
        if (currentPackage == pkg) scanViewerStateThrottled(pkg, force = true)
    }

    private fun followNavBarWhileScrolling(pkg: String) {
        if (SystemClock.elapsedRealtime() - lastTreeScanMs >= 120L) {
            scanViewerStateThrottled(pkg, force = true)
        }
        trailingScanPkg = pkg
        mainHandler.removeCallbacks(trailingScan)
        mainHandler.postDelayed(trailingScan, 260L)
    }

    /**
     * Instagram Explore: cover the recommendation grid while the search bar is still empty.
     * Detection uses view ids only (search hint + grid cells + tab bar) — never the content.
     * As soon as the user types a search, the hint disappears and the panel hides.
     */
    private fun scanExploreThrottled(force: Boolean) {
        if (!prefs.blockInstagramExplore ||
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        ) {
            exploreOverlay.hide()
            shelfOverlay.hide()
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastExploreScanMs < 300L) return
        lastExploreScanMs = now

        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != AppTargets.INSTAGRAM) return

        val hint = root.findAccessibilityNodeInfosByViewId(
            "$IG_ID/action_bar_search_hints_text_layout"
        )
            .firstOrNull { it.isVisibleToUser }
        val gridVisible = hint != null &&
            (
                root.findAccessibilityNodeInfosByViewId("$IG_ID/grid_card_layout_container").any {
                    it.isVisibleToUser
                } ||
                    root.findAccessibilityNodeInfosByViewId("$IG_ID/play_count_container").any {
                        it.isVisibleToUser
                    }
                )
        if (hint == null || !gridVisible) {
            exploreOverlay.hide()
            shelfOverlay.hide()
            return
        }
        val searchRect = Rect().also { hint.getBoundsInScreen(it) }
        val (screenW, screenH) = getScreenSize()
        val tabTop = root.findAccessibilityNodeInfosByViewId("$IG_ID/tab_bar")
            .firstOrNull { it.isVisibleToUser }
            ?.let { Rect().also { r -> it.getBoundsInScreen(r) }.top }
            ?: (screenH * 0.9f).toInt()
        val top = searchRect.bottom + (12 * resources.displayMetrics.density).toInt()
        exploreOverlay.showOver(
            Rect(0, top, screenW, tabTop),
            "Explorar en pausa",
            "La cuadrícula de recomendaciones está oculta. Usa la búsqueda de arriba para encontrar algo concreto."
        )
    }

    /**
     * The Shorts shelf exposes no text, only its shape: a full-width header followed by
     * half-width portrait cells (regular videos are full-width landscape cards). We cover the
     * union of those cells + header, clamped between the top tabs bar and the bottom bar.
     * Only bounds/classes are read — never titles or thumbnails.
     */
    private fun scanShortsShelf(root: AccessibilityNodeInfo) {
        val feed = root.findAccessibilityNodeInfosByViewId("$YT_ID/results").firstOrNull {
            it.isVisibleToUser
        }
        if (feed == null) {
            shelfOverlay.hide()
            return
        }
        ytFeedNode = feed
        val (screenW, screenH) = getScreenSize()
        val cells = mutableListOf<Rect>()
        val halfCells = mutableListOf<Rect>()
        val headers = mutableListOf<Rect>()
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.add(feed to 0)
        var visited = 0
        while (queue.isNotEmpty() && visited < 500) {
            val (node, depth) = queue.removeFirst()
            visited++
            val r = Rect().also { node.getBoundsInScreen(it) }
            val w = r.width()
            val h = r.height()
            if (node !== feed && node.isVisibleToUser) {
                if (w in (screenW * 0.38f).toInt()..(screenW * 0.62f).toInt() && h > 60) {
                    // Half-width tile: a Short if it is portrait; partial ones (cut by the screen
                    // edge) are added below only when they touch a confirmed portrait tile.
                    if (h > w * 1.25f) cells.add(r) else halfCells.add(r)
                    continue // no need to look inside a tile
                }
                if (w > screenW * 0.9f && h in 1..(screenH / 10)) headers.add(r)
            }
            if (depth <
                9
            ) {
                for (i in 0 until node.childCount) {
                    node.getChild(i)?.let {
                        queue.add(
                            it to depth + 1
                        )
                    }
                }
            }
        }
        // Two half-width tiles side by side (same row) are a Shorts row even when cut by a screen
        // edge — regular YouTube videos are always full width.
        for (i in halfCells.indices) {
            for (j in i + 1 until halfCells.size) {
                val a = halfCells[i]
                val b = halfCells[j]
                if (kotlin.math.abs(a.top - b.top) <= 8 &&
                    kotlin.math.abs(a.bottom - b.bottom) <= 8 &&
                    kotlin.math.abs(a.left - b.left) > screenW * 0.4f
                ) {
                    cells.add(a)
                    cells.add(b)
                }
            }
        }
        halfCells.removeAll(cells.toSet())
        if (cells.isEmpty()) {
            shelfOverlay.hide()
            return
        }
        val shelf = Rect(cells[0]).apply { cells.forEach { union(it) } }
        // Grow with partial half-width tiles stacked directly above/below the shelf
        var grew = true
        while (grew) {
            grew = false
            val it = halfCells.iterator()
            while (it.hasNext()) {
                val c = it.next()
                if (kotlin.math.abs(c.bottom - shelf.top) <= 24 ||
                    kotlin.math.abs(c.top - shelf.bottom) <= 24
                ) {
                    shelf.union(c)
                    it.remove()
                    grew = true
                }
            }
        }
        if (cells.size < 2 && shelf.width() < screenW * 0.9f) {
            shelfOverlay.hide() // a single portrait tile is not a shelf
            return
        }
        headers.filter {
            kotlin.math.abs(it.bottom - shelf.top) <= 16
        }.minByOrNull { it.top }?.let {
            shelf.top =
                it.top
        }

        val tabsBottom = root.findAccessibilityNodeInfosByViewId("$YT_ID/home_tabs_bar")
            .firstOrNull {
                it.isVisibleToUser
            }?.let { Rect().also { r -> it.getBoundsInScreen(r) }.bottom }
            ?: 0
        // YouTube draws edge-to-edge when its header collapses: then cover up to the very top
        val topLimit = tabsBottom
        val bottomLimit = buttonOverlayTop() ?: (screenH * 0.9f).toInt()
        val clamped = Rect(0, maxOf(shelf.top, topLimit), screenW, minOf(shelf.bottom, bottomLimit))
        if (clamped.height() <= 0) {
            shelfOverlay.hide()
            return
        }
        shelfOverlay.showOver(
            clamped,
            "Shorts en pausa",
            "Esta estantería está oculta. Desliza para seguir con tus vídeos."
        )
    }

    private fun buttonOverlayTop(): Int? {
        val root = rootInActiveWindow ?: return null
        val nav =
            root.findAccessibilityNodeInfosByViewId("$YT_ID/pivot_bar").firstOrNull {
                it.isVisibleToUser
            }
                ?: return null
        return Rect().also { nav.getBoundsInScreen(it) }.top
    }

    private fun getStatusBarHeightPx(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else 0
    }

    private fun findShortFormTabButtonFast(root: AccessibilityNodeInfo, pkg: String): Rect? {
        val (screenWidth, screenHeight) = getScreenSize()
        val bottomThresholdY = (screenHeight * 0.78f).toInt()
        val maxButtonWidth = (screenWidth * 0.36f).toInt()

        // Fast native ViewId lookup (zero BFS overhead)
        if (pkg == AppTargets.INSTAGRAM) {
            val clipsNodes = root.findAccessibilityNodeInfosByViewId(
                "com.instagram.android:id/clips_tab"
            )
            for (node in clipsNodes) {
                validateTabNodeBounds(
                    node,
                    bottomThresholdY,
                    maxButtonWidth,
                    screenWidth,
                    screenHeight
                )
                    ?.let { return it }
            }
        }

        // Fast native text lookup (finds both Reels and Shorts labels)
        val targetLabel = if (pkg == AppTargets.INSTAGRAM) "Reels" else "Shorts"
        val textNodes = root.findAccessibilityNodeInfosByText(targetLabel)
        for (node in textNodes) {
            val text = node.text?.toString().orEmpty().trim()
            val desc = node.contentDescription?.toString().orEmpty().trim()
            if (text.equals(targetLabel, ignoreCase = true) ||
                desc.equals(targetLabel, ignoreCase = true)
            ) {
                validateTabNodeBounds(
                    node,
                    bottomThresholdY,
                    maxButtonWidth,
                    screenWidth,
                    screenHeight
                )
                    ?.let { return it }
            }
        }

        return null
    }

    private fun validateTabNodeBounds(
        node: AccessibilityNodeInfo,
        bottomThresholdY: Int,
        maxButtonWidth: Int,
        screenWidth: Int,
        screenHeight: Int
    ): Rect? {
        val targetNode = resolveClickableTabContainer(node, bottomThresholdY, maxButtonWidth)
        val rect = Rect()
        targetNode.getBoundsInScreen(rect)
        val inBottomBounds = rect.top >= bottomThresholdY &&
            rect.width() in 24..maxButtonWidth &&
            rect.height() in 24..(screenHeight / 5) &&
            rect.left >= 0 &&
            rect.right <= screenWidth + 10

        if (!inBottomBounds) return null

        // Keep top edge flush with the tab button; seal bottom all the way to the screen edge
        val sealedRect = Rect(
            (rect.left - 4).coerceAtLeast(0),
            rect.top.coerceAtLeast(bottomThresholdY),
            (rect.right + 4).coerceAtMost(screenWidth),
            screenHeight
        )

        val visibleOrSelfCovered = node.isVisibleToUser ||
            targetNode.isVisibleToUser ||
            buttonOverlay.isCovering(sealedRect)

        if (!visibleOrSelfCovered) return null
        lastTabIconRect = findTabIconRect(targetNode, rect)
        return sealedRect
    }

    /** Bounds of the visible icon inside the last validated tab button (the shield centres on it). */
    private var lastTabIconRect: Rect? = null

    /**
     * Finds the icon glyph inside a tab button: the first small, roughly square descendant
     * (max depth 3). Falls back to a square centred in the tab's own bounds. Bounded and cheap:
     * only walks the few children of a single nav button.
     */
    private fun findTabIconRect(tab: AccessibilityNodeInfo, tabRect: Rect): Rect {
        val density = resources.displayMetrics.density
        val minSide = (12 * density).toInt()
        val maxSide = (40 * density).toInt()
        fun search(node: AccessibilityNodeInfo, depth: Int): Rect? {
            if (depth > 3) return null
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                val r = Rect().also { child.getBoundsInScreen(it) }
                val w = r.width()
                val h = r.height()
                if (w in minSide..maxSide &&
                    h in minSide..maxSide &&
                    kotlin.math.abs(w - h) <= minSide &&
                    tabRect.contains(r)
                ) {
                    return r
                }
                search(child, depth + 1)?.let { return it }
            }
            return null
        }
        search(tab, 1)?.let { return it }
        // The glyph is "not important for accessibility" in some apps, so it isn't exposed
        // (we deliberately don't request flagIncludeNotImportantViews: battery + privacy).
        // Fall back to each app's measured layout: a 24dp icon.
        val half = (12 * density).toInt()
        val labelTop = (0 until tab.childCount).firstNotNullOfOrNull { i ->
            tab.getChild(i)?.takeIf { !it.text.isNullOrBlank() }
                ?.let { Rect().also { r -> it.getBoundsInScreen(r) }.top }
        }
        val centerY = if (labelTop != null && labelTop - half * 2 > tabRect.top) {
            // Labelled tab: the icon sits right above its text
            labelTop - (2 * density).toInt() - half
        } else if (tab.packageName?.toString() == AppTargets.YOUTUBE) {
            // YouTube: label-less tab, icon pinned ~4dp above the button's bottom edge
            tabRect.bottom - (4 * density).toInt() - half
        } else {
            tabRect.centerY()
        }
        return Rect(
            tabRect.centerX() - half,
            centerY - half,
            tabRect.centerX() + half,
            centerY + half
        )
    }

    private fun resolveClickableTabContainer(
        node: AccessibilityNodeInfo,
        bottomThresholdY: Int,
        maxButtonWidth: Int
    ): AccessibilityNodeInfo {
        if (node.isClickable) return node
        val parent = node.parent ?: return node
        val parentRect = Rect()
        parent.getBoundsInScreen(parentRect)
        return if (parent.isClickable &&
            parentRect.top >= bottomThresholdY &&
            parentRect.width() <= maxButtonWidth
        ) {
            parent
        } else {
            node
        }
    }

    private fun getScreenSize(): Pair<Int, Int> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val dm = resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }

    private fun handleScrollEvent(pkg: String, event: AccessibilityEvent) {
        val root = rootInActiveWindow

        // If we haven't marked inShortFormViewer yet, do a fast check on scroll so we never miss Shorts
        if (!inShortFormViewer) {
            if (root != null && isShortFormViewerVisible(root, pkg)) {
                inShortFormViewer = true
                viewerEnteredMs = SystemClock.elapsedRealtime() - 700L
            } else {
                return
            }
        }

        val now = SystemClock.elapsedRealtime()
        if (now - viewerEnteredMs < 650L) {
            if (initialScrollIndex == -1 && event.fromIndex >= 0) {
                initialScrollIndex = event.fromIndex
            }
            return
        }

        if (root != null && isCommentsOrBottomSheetOpen(root, pkg)) {
            return
        }

        val source = event.source
        val sourceId = source?.viewIdResourceName.orEmpty().lowercase()
        val sourceClass = (source?.className ?: event.className)?.toString().orEmpty().lowercase()

        if (sourceId.contains("comment") ||
            sourceId.contains("share") ||
            sourceId.contains("direct") ||
            sourceId.contains("engagement_panel")
        ) {
            return
        }

        val screenHeight = getScreenHeight()
        var isLargeVerticalContainer = false

        if (source != null) {
            val bounds = Rect()
            source.getBoundsInScreen(bounds)
            if (bounds.height() >= screenHeight * 0.50f) {
                isLargeVerticalContainer = true
            }
        }

        val isKnownPager = when (pkg) {
            AppTargets.INSTAGRAM -> {
                sourceId.contains("clips_viewer_view_pager") ||
                    sourceId.contains("clips_video") ||
                    (
                        isLargeVerticalContainer &&
                            (
                                sourceClass.contains("viewpager") ||
                                    sourceClass.contains("recyclerview")
                                )
                        )
            }

            AppTargets.YOUTUBE -> {
                sourceId.contains("reel_recycler") ||
                    sourceId.contains("reel_") ||
                    sourceId.contains("shorts") ||
                    (
                        isLargeVerticalContainer &&
                            (
                                sourceClass.contains("viewpager") ||
                                    sourceClass.contains("recyclerview")
                                )
                        )
            }

            else -> false
        }

        if (!isKnownPager) return

        val deltaY = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            event.scrollDeltaY
        } else {
            0
        }
        val deltaX = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            event.scrollDeltaX
        } else {
            0
        }

        if (deltaX != 0 && deltaY == 0) return

        val isExactShortFormPager =
            sourceId.contains("reel_recycler") || sourceId.contains("clips_viewer_view_pager")
        val indexChanged =
            initialScrollIndex >= 0 && event.fromIndex >= 0 && event.fromIndex != initialScrollIndex
        val verticalScrolled = abs(deltaY) > 5 || event.scrollY > 0

        if (isExactShortFormPager || verticalScrolled || indexChanged) {
            blockScrollAndExit(pkg)
        }
    }

    private fun blockScrollAndExit(pkg: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBackActionMs < 1300L) return
        lastBackActionMs = now

        resetShortFormState()
        StatsManager(this).recordScrollBlocked(pkg)
        performGlobalAction(GLOBAL_ACTION_BACK)

        val shortName = AppTargets.getShortFormName(pkg)
        buttonOverlay.showHint("Scroll detenido en $shortName · Tu atención vale más")
    }

    private fun isShortFormViewerVisible(root: AccessibilityNodeInfo, pkg: String): Boolean {
        val ids = when (pkg) {
            AppTargets.INSTAGRAM -> IG_REELS_VIEWER_IDS
            AppTargets.YOUTUBE -> YT_SHORTS_VIEWER_IDS
            else -> return false
        }
        if (hasAnyVisibleViewId(root, ids)) {
            return true
        }

        // Resilient fallback for newer YouTube Shorts (Litho UI without static viewIds):
        // The "Remix" / "Remezclar" button is unique to the YouTube Shorts player.
        if (pkg == AppTargets.YOUTUBE) {
            for (keyword in YT_SHORTS_UNIQUE_KEYWORDS) {
                val nodes = root.findAccessibilityNodeInfosByText(keyword)
                if (nodes.any { it.isVisibleToUser }) {
                    return true
                }
            }
        }
        return false
    }

    private fun isCommentsOrBottomSheetOpen(root: AccessibilityNodeInfo, pkg: String): Boolean {
        val ids = when (pkg) {
            AppTargets.INSTAGRAM -> IG_SHEET_IDS
            AppTargets.YOUTUBE -> YT_SHEET_IDS
            else -> return false
        }
        val rect = Rect()
        for (viewId in ids) {
            val nodes = root.findAccessibilityNodeInfosByViewId(viewId)
            for (node in nodes) {
                if (node.isVisibleToUser) {
                    node.getBoundsInScreen(rect)
                    if (rect.height() > 250 && rect.width() > 200) {
                        return true
                    }
                }
            }
        }
        return false
    }

    private fun hasAnyVisibleViewId(root: AccessibilityNodeInfo, viewIds: Array<String>): Boolean {
        for (viewId in viewIds) {
            val nodes = root.findAccessibilityNodeInfosByViewId(viewId)
            if (nodes.any { it.isVisibleToUser }) {
                return true
            }
        }
        return false
    }

    private fun extractCreatorSignature(root: AccessibilityNodeInfo, pkg: String): String? {
        val ids = when (pkg) {
            AppTargets.INSTAGRAM -> IG_CREATOR_IDS
            AppTargets.YOUTUBE -> YT_CREATOR_IDS
            else -> return null
        }
        for (viewId in ids) {
            val nodes = root.findAccessibilityNodeInfosByViewId(viewId)
            for (node in nodes) {
                if (node.isVisibleToUser) {
                    val text = node.text?.toString().orEmpty().trim()
                    if (text.length in 2..40) return text
                }
            }
        }

        // Fallback for YouTube Shorts Litho UI: channel handles always start with "@"
        if (pkg == AppTargets.YOUTUBE) {
            val handleNodes = root.findAccessibilityNodeInfosByText("@")
            for (node in handleNodes) {
                if (node.isVisibleToUser) {
                    val text = node.text?.toString().orEmpty().trim()
                    if (text.startsWith("@") && text.length in 2..40 && !text.contains(" ")) {
                        return text
                    }
                }
            }
        }
        return null
    }

    private fun getScreenHeight(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        wm.currentWindowMetrics.bounds.height()
    } else {
        resources.displayMetrics.heightPixels
    }

    private fun resetShortFormState() {
        inShortFormViewer = false
        viewerEnteredMs = 0L
        initialScrollIndex = -1
        initialCreatorSignature = null
    }

    companion object {
        private const val IG_ID = "com.instagram.android:id"
        private const val YT_ID = "com.google.android.youtube:id"

        private val IG_REELS_VIEWER_IDS = arrayOf(
            "com.instagram.android:id/clips_viewer_view_pager",
            "com.instagram.android:id/clips_ufi_component"
        )

        private val YT_SHORTS_VIEWER_IDS = arrayOf(
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_watch_fragment_root",
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_watch_player",
            "com.google.android.youtube:id/reel_watch_player_view",
            "com.google.android.youtube:id/reel_player_overlay_container",
            "com.google.android.youtube:id/reel_dyn_remix",
            "com.google.android.youtube:id/reel_progress_bar",
            "com.google.android.youtube:id/shorts_player_view"
        )

        private val YT_SHORTS_UNIQUE_KEYWORDS = arrayOf(
            "Remix",
            "Remezclar"
        )

        private val IG_SHEET_IDS = arrayOf(
            "com.instagram.android:id/layout_comment_thread_edittext",
            "com.instagram.android:id/comment_composer_parent",
            "com.instagram.android:id/direct_share_sheet_grid_view_pager",
            "com.instagram.android:id/bottom_sheet_container"
        )

        private val YT_SHEET_IDS = arrayOf(
            "com.google.android.youtube:id/engagement_panel_content",
            "com.google.android.youtube:id/engagement_panel_wrapper"
        )

        private val IG_CREATOR_IDS = arrayOf(
            "com.instagram.android:id/clips_author_username",
            "com.instagram.android:id/clips_author_info_component"
        )

        private val YT_CREATOR_IDS = arrayOf(
            "com.google.android.youtube:id/reel_player_channel_name",
            "com.google.android.youtube:id/channel_name"
        )

        @Volatile
        private var instance: AntiScrollAccessibilityService? = null

        fun onSessionGranted(packageName: String) {
            instance?.let { service ->
                service.mainHandler.post {
                    if (AppTargets.isTikTok(packageName)) service.ttCounter.onSessionGranted()
                    service.scheduleExpiryCheck(packageName)
                }
            }
        }

        fun onIndicatorStyleChanged() {
            instance?.let { service ->
                service.mainHandler.post {
                    if (service::sessionTimerOverlay.isInitialized) {
                        service.sessionTimerOverlay.hide()
                    }
                }
            }
        }

        fun onSessionsCleared() {
            instance?.let { service ->
                service.mainHandler.post {
                    service.cancelExpiryTimer()
                    if (service::sessionTimerOverlay.isInitialized) {
                        service.sessionTimerOverlay.hide()
                    }
                }
            }
        }
    }
}
