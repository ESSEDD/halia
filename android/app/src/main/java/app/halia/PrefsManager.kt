package app.halia

import android.content.Context
import android.content.SharedPreferences

class PrefsManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        CustomApps.ensureLoaded(context)
    }

    private fun customPromptKey(packageName: String) = "prompt_custom_$packageName"

    /** Adds a custom app with the pause + session timer on. */
    fun addCustomApp(context: Context, packageName: String, label: String) {
        CustomApps.add(context, packageName, label)
        prefs.edit().putBoolean(customPromptKey(packageName), true).apply()
    }

    fun removeCustomApp(context: Context, packageName: String) {
        clearSession(packageName)
        prefs.edit()
            .remove(customPromptKey(packageName))
            .remove("session_timer_$packageName")
            .remove("recent_opens_$packageName")
            .apply()
        CustomApps.remove(context, packageName)
    }

    var onboardingCompleted: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_DONE, value).apply()

    var userName: String
        get() = prefs.getString(KEY_USER_NAME, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_USER_NAME, value.trim()).apply()

    var profileTitle: String
        get() = prefs.getString(KEY_PROFILE_TITLE, "Pausa Consciente").orEmpty()
        set(value) = prefs.edit().putString(KEY_PROFILE_TITLE, value).apply()

    var dailyGoalMinutes: Int
        get() = prefs.getInt(KEY_DAILY_GOAL_MIN, 30)
        set(value) = prefs.edit().putInt(KEY_DAILY_GOAL_MIN, value).apply()

    var blockInstagramReels: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_IG_REELS, true)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_IG_REELS, value).apply()

    var promptInstagramTime: Boolean
        get() = prefs.getBoolean(KEY_PROMPT_IG_TIME, true)
        set(value) = prefs.edit().putBoolean(KEY_PROMPT_IG_TIME, value).apply()

    var blockYouTubeShorts: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_YT_SHORTS, true)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_YT_SHORTS, value).apply()

    var promptYouTubeTime: Boolean
        get() = prefs.getBoolean(KEY_PROMPT_YT_TIME, true)
        set(value) = prefs.edit().putBoolean(KEY_PROMPT_YT_TIME, value).apply()

    var blockTikTokScroll: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_TT_SCROLL, false)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_TT_SCROLL, value).apply()

    var promptTikTokTime: Boolean
        get() = prefs.getBoolean(KEY_PROMPT_TT_TIME, false)
        set(value) = prefs.edit().putBoolean(KEY_PROMPT_TT_TIME, value).apply()

    /** Patterns picked in the onboarding diagnosis (indices into OnboardingActivity patterns). */
    var attentionPatterns: Set<String>
        get() = prefs.getStringSet(KEY_PATTERNS, emptySet()).orEmpty()
        set(value) = prefs.edit().putStringSet(KEY_PATTERNS, value).apply()

    /** Mandatory breathing pause shown before the time options unlock (2 / 4 / 6 s). */
    var pauseSeconds: Int
        get() = prefs.getInt(KEY_PAUSE_SECONDS, 2)
        set(value) = prefs.edit().putInt(KEY_PAUSE_SECONDS, value).apply()

    var breathingOrbEnabled: Boolean
        get() = prefs.getBoolean(KEY_BREATHING_ORB, true)
        set(value) = prefs.edit().putBoolean(KEY_BREATHING_ORB, value).apply()

    /** 0 = empático y sereno, 1 = directo, 2 = mantra personalizado. */
    var promptTone: Int
        get() = prefs.getInt(KEY_PROMPT_TONE, TONE_EMPATHIC)
        set(value) = prefs.edit().putInt(KEY_PROMPT_TONE, value).apply()

    var customMantra: String
        get() = prefs.getString(KEY_CUSTOM_MANTRA, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_CUSTOM_MANTRA, value.trim()).apply()

    /** Lets the user skip the breathing pause with one tap when in a real hurry. */
    var emergencyTolerance: Boolean
        get() = prefs.getBoolean(KEY_EMERGENCY, true)
        set(value) = prefs.edit().putBoolean(KEY_EMERGENCY, value).apply()

    /** 0 = línea sutil superior, 1 = píldora flotante, 2 = oculta. */
    var timerIndicatorStyle: Int
        get() = prefs.getInt(KEY_TIMER_STYLE, INDICATOR_LINE)
        set(value) = prefs.edit().putInt(KEY_TIMER_STYLE, value).apply()

    var nightModeEnabled: Boolean
        get() = prefs.getBoolean(KEY_NIGHT_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_NIGHT_ENABLED, value).apply()

    /** Minutes from midnight. */
    var nightStartMinutes: Int
        get() = prefs.getInt(KEY_NIGHT_START, 23 * 60)
        set(value) = prefs.edit().putInt(KEY_NIGHT_START, value).apply()

    var nightEndMinutes: Int
        get() = prefs.getInt(KEY_NIGHT_END, 8 * 60)
        set(value) = prefs.edit().putInt(KEY_NIGHT_END, value).apply()

    /** Doubles the breathing pause during the night window. */
    var nightExtendedFriction: Boolean
        get() = prefs.getBoolean(KEY_NIGHT_FRICTION, true)
        set(value) = prefs.edit().putBoolean(KEY_NIGHT_FRICTION, value).apply()

    var sereneNotifications: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATIONS, false)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFICATIONS, value).apply()

    /** Instagram: cover the Explore recommendation grid (search stays usable). */
    var blockInstagramExplore: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_IG_EXPLORE, true)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_IG_EXPLORE, value).apply()

    /** TikTok: videos allowed per session before the pause interrupts (0 = no quota). */
    var tiktokVideoQuota: Int
        get() = prefs.getInt(KEY_TT_QUOTA, 10)
        set(value) = prefs.edit().putInt(KEY_TT_QUOTA, value).apply()

    var promptXTime: Boolean
        get() = prefs.getBoolean(KEY_PROMPT_X_TIME, false)
        set(value) = prefs.edit().putBoolean(KEY_PROMPT_X_TIME, value).apply()

    var promptRedditTime: Boolean
        get() = prefs.getBoolean(KEY_PROMPT_RD_TIME, false)
        set(value) = prefs.edit().putBoolean(KEY_PROMPT_RD_TIME, value).apply()

    /** X / Reddit: screens of scroll allowed per session before the pause interrupts (0 = no quota). */
    var feedScreenQuota: Int
        get() = prefs.getInt(KEY_FEED_QUOTA, 20)
        set(value) = prefs.edit().putInt(KEY_FEED_QUOTA, value).apply()

    /** Extra round granted after a quota stop (videos for TikTok, screens for text feeds). */
    fun extraQuota(packageName: String): Int =
        prefs.getInt("extra_quota_${AppTargets.canonicalKey(packageName)}", 0)

    fun extraRounds(packageName: String): Int =
        prefs.getInt("extra_rounds_${AppTargets.canonicalKey(packageName)}", 0)

    fun grantExtraRound(packageName: String, amount: Int) {
        val key = AppTargets.canonicalKey(packageName)
        prefs.edit()
            .putInt("extra_quota_$key", amount)
            .putInt("extra_rounds_$key", extraRounds(packageName) + 1)
            .apply()
    }

    fun resetExtraRounds(packageName: String) {
        val key = AppTargets.canonicalKey(packageName)
        prefs.edit().remove("extra_quota_$key").remove("extra_rounds_$key").apply()
    }

    /** Units allowed before the next interruption in the current session (0 = unlimited). */
    fun effectiveQuota(packageName: String): Int {
        val base = when {
            AppTargets.isTikTok(packageName) -> tiktokVideoQuota
            else -> 0
        }
        if (base <= 0) return 0
        val extra = extraQuota(packageName)
        return if (extra > 0) extra else base
    }

    /** TikTok: videos granted for the current extra round (0 = use the normal quota). */
    var tiktokExtraQuota: Int
        get() = prefs.getInt(KEY_TT_EXTRA, 0)
        set(value) = prefs.edit().putInt(KEY_TT_EXTRA, value).apply()

    /** TikTok: extra rounds already taken since the last regular session. */
    var tiktokExtraRounds: Int
        get() = prefs.getInt(KEY_TT_ROUNDS, 0)
        set(value) = prefs.edit().putInt(KEY_TT_ROUNDS, value).apply()

    /** Videos allowed before the next interruption in the current TikTok session. */
    fun effectiveTikTokQuota(): Int = effectiveQuota(AppTargets.TIKTOK_GLOBAL)

    /** "Candado consciente": lowering any protection requires a 30 s mindful wait. */
    var protectionLock: Boolean
        get() = prefs.getBoolean(KEY_PROTECTION_LOCK, true)
        set(value) = prefs.edit().putBoolean(KEY_PROTECTION_LOCK, value).apply()

    /**
     * Registers an interception for [packageName] and returns how many happened in the last
     * [REPEAT_WINDOW_MS] (this one included). Used for escalating friction on repeated opens.
     */
    fun registerOpenAttempt(packageName: String): Int {
        val now = System.currentTimeMillis()
        val key = "recent_opens_${AppTargets.canonicalKey(packageName)}"
        val recent = prefs.getString(key, "").orEmpty()
            .split(',').mapNotNull { it.toLongOrNull() }
            .filter { now - it < REPEAT_WINDOW_MS } + now
        prefs.edit().putString(key, recent.takeLast(20).joinToString(",")).apply()
        return recent.size
    }

    /**
     * Breathing pause for an interception: base (doubled at night) plus escalation when the
     * app is reopened repeatedly, and a longer pause once the daily goal is exceeded.
     */
    fun interceptPauseSeconds(repeatCount: Int, overGoal: Boolean): Int {
        val base = effectivePauseSeconds()
        val escalated = when {
            repeatCount >= 3 -> maxOf(base + 8, 10)
            repeatCount == 2 -> maxOf(base + 3, 5)
            else -> base
        }
        return (if (overGoal) maxOf(escalated, 8) else escalated).coerceAtMost(20)
    }

    fun isNightNow(): Boolean {
        if (!nightModeEnabled) return false
        val now = java.time.LocalTime.now()
        val minutes = now.hour * 60 + now.minute
        val start = nightStartMinutes
        val end = nightEndMinutes
        return if (start <= end) minutes in start until end else minutes >= start || minutes < end
    }

    fun effectivePauseSeconds(): Int {
        val base = pauseSeconds.coerceIn(1, 10)
        return if (isNightNow() && nightExtendedFriction) base * 2 else base
    }

    fun isAppProtected(packageName: String): Boolean =
        isShortFormBlockingEnabled(packageName) || isTimePromptEnabled(packageName)

    fun setAppProtected(packageName: String, enabled: Boolean) {
        when {
            packageName == AppTargets.INSTAGRAM -> {
                blockInstagramReels = enabled
                promptInstagramTime = enabled
            }
            packageName == AppTargets.YOUTUBE -> {
                blockYouTubeShorts = enabled
                promptYouTubeTime = enabled
            }
            AppTargets.isTikTok(packageName) -> {
                blockTikTokScroll = enabled
                promptTikTokTime = enabled
            }
            packageName == AppTargets.X -> promptXTime = enabled
            packageName == AppTargets.REDDIT -> promptRedditTime = enabled
            AppTargets.isCustom(
                packageName
            ) -> prefs.edit().putBoolean(customPromptKey(packageName), enabled).apply()
        }
    }

    fun setShortFormBlocking(packageName: String, enabled: Boolean) {
        when {
            packageName == AppTargets.INSTAGRAM -> blockInstagramReels = enabled
            packageName == AppTargets.YOUTUBE -> blockYouTubeShorts = enabled
            AppTargets.isTikTok(packageName) -> blockTikTokScroll = enabled
        }
    }

    fun setTimePrompt(packageName: String, enabled: Boolean) {
        when {
            packageName == AppTargets.INSTAGRAM -> promptInstagramTime = enabled
            packageName == AppTargets.YOUTUBE -> promptYouTubeTime = enabled
            AppTargets.isTikTok(packageName) -> promptTikTokTime = enabled
            packageName == AppTargets.X -> promptXTime = enabled
            packageName == AppTargets.REDDIT -> promptRedditTime = enabled
            AppTargets.isCustom(
                packageName
            ) -> prefs.edit().putBoolean(customPromptKey(packageName), enabled).apply()
        }
    }

    fun isShortFormBlockingEnabled(packageName: String): Boolean = when {
        packageName == AppTargets.INSTAGRAM -> blockInstagramReels
        packageName == AppTargets.YOUTUBE -> blockYouTubeShorts
        AppTargets.isTikTok(packageName) -> blockTikTokScroll
        else -> false
    }

    fun isTimePromptEnabled(packageName: String): Boolean = when {
        packageName == AppTargets.INSTAGRAM -> promptInstagramTime
        packageName == AppTargets.YOUTUBE -> promptYouTubeTime
        AppTargets.isTikTok(packageName) -> promptTikTokTime
        packageName == AppTargets.X -> promptXTime
        packageName == AppTargets.REDDIT -> promptRedditTime
        AppTargets.isCustom(packageName) -> prefs.getBoolean(customPromptKey(packageName), true)
        else -> false
    }

    /** Session timer: when off, the pause only asks to breathe and the session has no time limit. */
    fun isSessionTimerEnabled(packageName: String): Boolean =
        prefs.getBoolean("session_timer_${AppTargets.canonicalKey(packageName)}", true)

    fun setSessionTimerEnabled(packageName: String, enabled: Boolean) {
        prefs.edit().putBoolean(
            "session_timer_${AppTargets.canonicalKey(packageName)}",
            enabled
        ).apply()
    }

    fun setSessionDurationMinutes(packageName: String, minutes: Int) {
        val now = System.currentTimeMillis()
        val expiryMs = now + minutes * 60_000L
        prefs.edit()
            .putLong(sessionStartKey(packageName), now)
            .putLong(sessionKey(packageName), expiryMs)
            .remove(lastLeftKey(packageName))
            .remove(openKey(packageName))
            .apply()
    }

    /**
     * Session without timer: stays valid while the user is in the app. Leaving for more than
     * the grace period ends it (as with timed sessions), so the next open asks to breathe again.
     */
    fun startOpenSession(packageName: String) {
        val now = System.currentTimeMillis()
        prefs.edit()
            .putLong(sessionStartKey(packageName), now)
            .putLong(sessionKey(packageName), now + OPEN_SESSION_MS)
            .remove(lastLeftKey(packageName))
            .putBoolean(openKey(packageName), true)
            .apply()
    }

    fun isOpenSession(packageName: String): Boolean =
        prefs.getBoolean(openKey(packageName), false) && isSessionActive(packageName)

    fun markAppLeft(packageName: String) {
        if (isSessionActive(packageName)) {
            prefs.edit().putLong(lastLeftKey(packageName), System.currentTimeMillis()).apply()
        }
    }

    fun expireSessionIfAwayTooLong(packageName: String, graceMs: Long = AWAY_GRACE_MS): Boolean {
        val leftAt = prefs.getLong(lastLeftKey(packageName), 0L)
        if (leftAt <= 0L) return false

        val elapsedAway = System.currentTimeMillis() - leftAt
        return if (elapsedAway >= graceMs) {
            clearSession(packageName)
            true
        } else {
            prefs.edit().remove(lastLeftKey(packageName)).apply()
            false
        }
    }

    fun getSessionExpiryMs(packageName: String): Long = prefs.getLong(sessionKey(packageName), 0L)

    fun getSessionProgress(packageName: String): Float {
        val start = prefs.getLong(sessionStartKey(packageName), 0L)
        val expiry = getSessionExpiryMs(packageName)
        if (expiry <= 0L || expiry <= start) return 0f
        val now = System.currentTimeMillis()
        val total = (expiry - start).toFloat()
        val elapsed = (now - start).toFloat().coerceIn(0f, total)
        return (elapsed / total).coerceIn(0f, 1f)
    }

    fun isSessionActive(packageName: String): Boolean =
        getSessionExpiryMs(packageName) > System.currentTimeMillis()

    fun getRemainingSeconds(packageName: String): Long {
        val remainingMs = getSessionExpiryMs(packageName) - System.currentTimeMillis()
        return if (remainingMs > 0L) (remainingMs + 999L) / 1000L else 0L
    }

    fun clearSession(packageName: String) {
        prefs.edit()
            .remove(sessionStartKey(packageName))
            .remove(sessionKey(packageName))
            .remove(lastLeftKey(packageName))
            .remove(openKey(packageName))
            .apply()
    }

    fun clearAllSessions() {
        val editor = prefs.edit()
        for (pkg in AppTargets.ALL) {
            editor.remove(sessionStartKey(pkg))
            editor.remove(sessionKey(pkg))
            editor.remove(lastLeftKey(pkg))
            editor.remove(openKey(pkg))
        }
        editor.apply()
    }

    private fun sessionKey(packageName: String) =
        "session_expiry_${AppTargets.canonicalKey(packageName)}"
    private fun sessionStartKey(packageName: String) =
        "session_start_${AppTargets.canonicalKey(packageName)}"
    private fun lastLeftKey(packageName: String) =
        "session_left_${AppTargets.canonicalKey(packageName)}"
    private fun openKey(packageName: String) =
        "session_open_${AppTargets.canonicalKey(packageName)}"

    companion object {
        private const val PREFS_NAME = "antiscroll_prefs"
        private const val AWAY_GRACE_MS = 60_000L
        private const val OPEN_SESSION_MS = 12 * 3600_000L
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_PROFILE_TITLE = "profile_title"
        private const val KEY_DAILY_GOAL_MIN = "daily_goal_minutes"
        private const val KEY_BLOCK_IG_REELS = "block_ig_reels"
        private const val KEY_PROMPT_IG_TIME = "prompt_ig_time"
        private const val KEY_BLOCK_YT_SHORTS = "block_yt_shorts"
        private const val KEY_PROMPT_YT_TIME = "prompt_yt_time"
        private const val KEY_BLOCK_TT_SCROLL = "block_tt_scroll"
        private const val KEY_PROMPT_TT_TIME = "prompt_tt_time"
        private const val KEY_PATTERNS = "attention_patterns"
        private const val KEY_PAUSE_SECONDS = "pause_seconds"
        private const val KEY_BREATHING_ORB = "breathing_orb"
        private const val KEY_PROMPT_TONE = "prompt_tone"
        private const val KEY_CUSTOM_MANTRA = "custom_mantra"
        private const val KEY_EMERGENCY = "emergency_tolerance"
        private const val KEY_TIMER_STYLE = "timer_indicator_style"
        private const val KEY_NIGHT_ENABLED = "night_enabled"
        private const val KEY_NIGHT_START = "night_start_min"
        private const val KEY_NIGHT_END = "night_end_min"
        private const val KEY_NIGHT_FRICTION = "night_friction"
        private const val KEY_NOTIFICATIONS = "serene_notifications"
        private const val KEY_PROTECTION_LOCK = "protection_lock"
        private const val KEY_TT_QUOTA = "tiktok_video_quota"
        private const val KEY_BLOCK_IG_EXPLORE = "block_ig_explore"
        private const val KEY_PROMPT_X_TIME = "prompt_x_time"
        private const val KEY_PROMPT_RD_TIME = "prompt_reddit_time"
        private const val KEY_FEED_QUOTA = "feed_screen_quota"
        private const val KEY_TT_EXTRA = "tiktok_extra_quota"
        private const val KEY_TT_ROUNDS = "tiktok_extra_rounds"
        const val REPEAT_WINDOW_MS = 10 * 60_000L

        const val TONE_EMPATHIC = 0
        const val TONE_DIRECT = 1
        const val TONE_CUSTOM = 2

        const val INDICATOR_LINE = 0
        const val INDICATOR_PILL = 1
        const val INDICATOR_HIDDEN = 2
    }
}
