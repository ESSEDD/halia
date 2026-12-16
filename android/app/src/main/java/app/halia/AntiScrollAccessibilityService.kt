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
import app.halia.detection.Bounds
import app.halia.detection.InstagramSensor
import app.halia.detection.ScreenNode
import app.halia.detection.ScreenSize
import app.halia.detection.ShortFormSensor
import app.halia.detection.ShortFormSensor.ScrollSource
import app.halia.detection.TikTokSensor
import app.halia.detection.YouTubeSensor
import app.halia.domain.history.Block
import app.halia.domain.quota.FeedVideoCounter
import app.halia.domain.quota.VideoQuota
import app.halia.domain.schedule.FocusRules
import app.halia.domain.session.SessionRules
import app.halia.domain.session.TimeGate
import app.halia.domain.shortform.ActionCooldown
import app.halia.domain.shortform.ShortFormRules
import app.halia.domain.shortform.ShortFormViewer
import app.halia.domain.usage.UsageMeter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AntiScrollAccessibilityService : AccessibilityService() {

    private lateinit var prefs: PrefsManager
    private lateinit var buttonOverlay: ButtonBlockerOverlay
    private lateinit var exploreOverlay: ExploreBlockerOverlay
    private lateinit var shelfOverlay: ExploreBlockerOverlay
    private var ytFeedNode: AccessibilityNodeInfo? = null
    private var lastExploreScanMs: Long = 0L
    private lateinit var sessionTimerOverlay: SessionTimerOverlay
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var currentPackage: String = ""
    private val promptCooldown = ActionCooldown()
    private var lastTreeScanMs: Long = 0L
    private var consecutiveButtonMisses: Int = 0

    // Short-form viewer (Reels / Shorts opened via DM or link) state
    private val shortFormViewer = ShortFormViewer()
    private val backCooldown = ActionCooldown()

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
        // Nothing can be decided before the stored data is in memory. Events are ignored until
        // then, and start() picks up whatever app is open by that time.
        scope.launch {
            HaliaApp.data.awaitLoaded()
            start()
        }
    }

    private fun start() {
        instance = this
        prefs = PrefsManager()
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
        if (HaliaApp.data.isLoaded) {
            HaliaGuard.notifyDisabled(this)
            HaliaWidget.updateAll(this)
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        scope.cancel()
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
        focusActive = FocusStore.activeFor(pkg) != null
    )

    private fun handleTimeGate(pkg: String) {
        scheduleFocusBoundaryCheck(pkg)
        val focus = FocusStore.activeFor(pkg)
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
        val pager = AccessibilityScreenNode(source)
        if (!TikTokSensor.isFeedPager(pager)) return
        val dy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) event.scrollDeltaY else 0

        val outcome = ttCounter.onPagerScrolled(
            strictMode = strict,
            quota = quota,
            scrollY = event.scrollY,
            deltaY = dy,
            pageHeight = pager.bounds.height,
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
        if (!backCooldown.tryAcquire(now, ActionCooldown.EXIT_MS)) return
        ttCounter.onFeedBlocked()
        StatsManager(this).recordBlocked(pkg, Block.FEED)
        performGlobalAction(GLOBAL_ACTION_HOME)
        buttonOverlay.showHint("Modo estricto · El feed de TikTok está en pausa")
    }

    private fun onTikTokQuotaReached(pkg: String, videos: Int) {
        StatsManager(this).recordBlocked(pkg, Block.QUOTA)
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
        val delayMs = FocusRules.boundaryCheckDelay(FocusStore.millisUntilNextStart(pkg))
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
        if (!promptCooldown.tryAcquire(now, ActionCooldown.PROMPT_MS)) return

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
        val source = event.source?.let(::AccessibilityScreenNode)
        val isTab = shortFormSensor(pkg)?.isTab(
            viewId = source?.viewId,
            description = source?.contentDescription ?: event.contentDescription?.toString(),
            text = source?.text ?: event.text.joinToString(" ")
        )
        if (isTab != true) return
        if (source != null && !ShortFormRules.isInBottomNav(source.bounds.top, getScreenHeight())) {
            return
        }

        val now = SystemClock.elapsedRealtime()
        if (!backCooldown.tryAcquire(now, ActionCooldown.TAB_TAP_MS)) return

        mainHandler.postDelayed({
            if (currentPackage == pkg) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                buttonOverlay.showHint(
                    "${AppTargets.getShortFormName(pkg)} bloqueados · Tu atención vale más"
                )
            }
        }, ShortFormRules.TAB_BACK_DELAY_MS)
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

        val sensor = shortFormSensor(pkg) ?: return
        val root = screenOf(pkg) ?: return

        val commentsOrSheetOpen = sensor.isSheetOpen(root)
        val viewerVisible = sensor.isViewerVisible(root)

        // 1. Steady non-flickering opaque X overlay over the Reels / Shorts tab button
        if (viewerVisible ||
            commentsOrSheetOpen ||
            resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        ) {
            consecutiveButtonMisses = 0
            buttonOverlay.hide()
        } else {
            val tab = sensor.findTab(
                root = root,
                screen = getScreenSize(),
                isCovered = { buttonOverlay.isCovering(it.toRect()) }
            )
            if (tab != null) {
                consecutiveButtonMisses = 0
                buttonOverlay.showOver(tab.area.toRect(), pkg, tab.icon.toRect())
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
        val movedPast = shortFormViewer.onScan(viewerVisible, commentsOrSheetOpen, now) {
            sensor.creator(root)
        }
        if (movedPast) blockScrollAndExit(pkg)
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

        val root = screenOf(AppTargets.INSTAGRAM) ?: return
        val grid = InstagramSensor.exploreGrid(root, getScreenSize())
        if (grid == null) {
            exploreOverlay.hide()
            shelfOverlay.hide()
            return
        }
        exploreOverlay.showOver(
            grid.toRect(),
            "Explorar en pausa",
            "La cuadrícula de recomendaciones está oculta. Usa la búsqueda de arriba para encontrar algo concreto."
        )
    }

    /** Covers the Shorts shelf inside YouTube's feeds. */
    private fun scanShortsShelf(root: ScreenNode) {
        val shelf = YouTubeSensor.shortsShelf(root, getScreenSize())
        if (shelf == null) {
            shelfOverlay.hide()
            return
        }
        ytFeedNode = (shelf.feed as? AccessibilityScreenNode)?.info
        shelfOverlay.showOver(
            shelf.area.toRect(),
            "Shorts en pausa",
            "Esta estantería está oculta. Desliza para seguir con tus vídeos."
        )
    }

    private fun shortFormSensor(pkg: String): ShortFormSensor? = when (pkg) {
        AppTargets.INSTAGRAM -> InstagramSensor
        AppTargets.YOUTUBE -> YouTubeSensor
        else -> null
    }

    /** The screen of [pkg], or null when another app is in the foreground. */
    private fun screenOf(pkg: String): ScreenNode? = rootInActiveWindow
        ?.takeIf { it.packageName?.toString() == pkg }
        ?.let(::AccessibilityScreenNode)

    private fun Bounds.toRect() = Rect(left, top, right, bottom)

    private fun getScreenSize(): ScreenSize {
        val dm = resources.displayMetrics
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val bounds = wm.currentWindowMetrics.bounds
            ScreenSize(bounds.width(), bounds.height(), dm.density)
        } else {
            ScreenSize(dm.widthPixels, dm.heightPixels, dm.density)
        }
    }

    private fun handleScrollEvent(pkg: String, event: AccessibilityEvent) {
        val sensor = shortFormSensor(pkg) ?: return
        val root = rootInActiveWindow?.let(::AccessibilityScreenNode)

        // If the viewer isn't tracked yet, do a fast check on scroll so we never miss Shorts
        val judge = shortFormViewer.onScroll(
            viewerVisible = { root != null && sensor.isViewerVisible(root) },
            nowMs = SystemClock.elapsedRealtime(),
            fromIndex = event.fromIndex
        )
        if (!judge) return
        if (root != null && sensor.isSheetOpen(root)) return

        val source = event.source?.let(::AccessibilityScreenNode)
        val scrollSource = sensor.scrollSource(
            source = source,
            className = source?.className ?: event.className?.toString(),
            screenHeight = getScreenHeight()
        )
        if (scrollSource == ScrollSource.OTHER) return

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

        val movesOn = shortFormViewer.isMoveToNextVideo(
            exactPager = scrollSource == ScrollSource.VIEWER_PAGER,
            deltaX = deltaX,
            deltaY = deltaY,
            scrollY = event.scrollY,
            fromIndex = event.fromIndex
        )
        if (movesOn) blockScrollAndExit(pkg)
    }

    private fun blockScrollAndExit(pkg: String) {
        val now = SystemClock.elapsedRealtime()
        if (!backCooldown.tryAcquire(now, ActionCooldown.EXIT_MS)) return

        resetShortFormState()
        StatsManager(this).recordBlocked(pkg, Block.NEXT_VIDEO)
        performGlobalAction(GLOBAL_ACTION_BACK)

        val shortName = AppTargets.getShortFormName(pkg)
        buttonOverlay.showHint("Scroll detenido en $shortName · Tu atención vale más")
    }

    private fun getScreenHeight(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        wm.currentWindowMetrics.bounds.height()
    } else {
        resources.displayMetrics.heightPixels
    }

    private fun resetShortFormState() {
        shortFormViewer.reset()
    }

    companion object {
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
