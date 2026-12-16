package app.halia

import app.halia.data.HaliaData
import app.halia.data.settings.AppSettings
import app.halia.data.settings.NightSettings
import app.halia.data.settings.PauseSettings
import app.halia.data.settings.Settings
import app.halia.domain.pause.NightWindow
import app.halia.domain.pause.PauseRules
import app.halia.domain.quota.VideoQuota
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The settings and sessions in the shape the v1 screens expect. It stores nothing: everything
 * lives in [HaliaData]. It goes away with those screens (phase 5).
 */
@Singleton
class PrefsManager @Inject constructor(data: HaliaData, private val supervised: SupervisedApps) {

    private val settings = data.settings
    private val sessions = data.sessions

    private val pause get() = settings.value.pause
    private val night get() = settings.value.night

    private fun key(packageName: String) = AppTargets.canonicalKey(packageName)

    private fun app(packageName: String): AppSettings = settings.value.app(key(packageName))

    private fun change(change: Settings.() -> Settings) = settings.update(change)

    private fun changePause(change: PauseSettings.() -> PauseSettings) =
        change { copy(pause = pause.change()) }

    private fun changeNight(change: NightSettings.() -> NightSettings) =
        change { copy(night = night.change()) }

    private fun changeApp(packageName: String, change: AppSettings.() -> AppSettings) =
        change { withApp(key(packageName), change) }

    // ---------------------------------------------------------------------
    // General settings
    // ---------------------------------------------------------------------

    var onboardingCompleted: Boolean
        get() = settings.value.onboardingDone
        set(value) = change { copy(onboardingDone = value) }

    var userName: String
        get() = settings.value.userName
        set(value) = change { copy(userName = value.trim()) }

    var profileTitle: String
        get() = settings.value.profileTitle
        set(value) = change { copy(profileTitle = value) }

    var dailyGoalMinutes: Int
        get() = settings.value.dailyGoalMinutes
        set(value) = change { copy(dailyGoalMinutes = value) }

    /** Patterns picked in the onboarding diagnosis (indices into OnboardingActivity patterns). */
    var attentionPatterns: Set<Int>
        get() = settings.value.attentionPatterns
        set(value) = change { copy(attentionPatterns = value) }

    /** Mandatory breathing pause shown before the time options unlock (2 / 4 / 6 s). */
    var pauseSeconds: Int
        get() = pause.seconds
        set(value) = changePause { copy(seconds = value) }

    var breathingOrbEnabled: Boolean
        get() = pause.breathingOrb
        set(value) = changePause { copy(breathingOrb = value) }

    /** 0 = empático y sereno, 1 = directo, 2 = mantra personalizado. */
    var promptTone: Int
        get() = pause.tone
        set(value) = changePause { copy(tone = value) }

    var customMantra: String
        get() = pause.mantra
        set(value) = changePause { copy(mantra = value.trim()) }

    /** Lets the user skip the breathing pause with one tap when in a real hurry. */
    var emergencyTolerance: Boolean
        get() = pause.emergencySkip
        set(value) = changePause { copy(emergencySkip = value) }

    /** 0 = línea sutil superior, 1 = píldora flotante, 2 = oculta. */
    var timerIndicatorStyle: Int
        get() = settings.value.timerIndicator
        set(value) = change { copy(timerIndicator = value) }

    var nightModeEnabled: Boolean
        get() = night.enabled
        set(value) = changeNight { copy(enabled = value) }

    /** Minutes from midnight. */
    var nightStartMinutes: Int
        get() = night.startMinutes
        set(value) = changeNight { copy(startMinutes = value) }

    var nightEndMinutes: Int
        get() = night.endMinutes
        set(value) = changeNight { copy(endMinutes = value) }

    /** Doubles the breathing pause during the night window. */
    var nightExtendedFriction: Boolean
        get() = night.longerPause
        set(value) = changeNight { copy(longerPause = value) }

    var sereneNotifications: Boolean
        get() = settings.value.summaries
        set(value) = change { copy(summaries = value) }

    /** "Candado consciente": lowering any protection requires a 30 s mindful wait. */
    var protectionLock: Boolean
        get() = settings.value.protectionLock
        set(value) = change { copy(protectionLock = value) }

    /**
     * Breathing pause for an interception: base (doubled at night) plus escalation when the
     * app is reopened repeatedly, and a longer pause once the daily goal is exceeded.
     */
    fun interceptPauseSeconds(repeatCount: Int, overGoal: Boolean): Int {
        val base = PauseRules.baseSeconds(pauseSeconds, isNightNow(), nightExtendedFriction)
        return PauseRules.interceptSeconds(base, repeatCount, overGoal)
    }

    private fun isNightNow(): Boolean {
        val now = LocalTime.now()
        return NightWindow(nightModeEnabled, nightStartMinutes, nightEndMinutes)
            .contains(NightWindow.minuteOfDay(now.hour, now.minute))
    }

    // ---------------------------------------------------------------------
    // Each app
    // ---------------------------------------------------------------------

    /** Adds a custom app with the pause + session timer on. */
    fun addCustomApp(packageName: String, label: String) {
        supervised.add(packageName, label)
        setTimePrompt(packageName, true)
    }

    fun removeCustomApp(packageName: String) {
        sessions.forget(packageName)
        change { copy(apps = apps - packageName) }
        supervised.remove(packageName)
    }

    var blockInstagramReels: Boolean
        get() = isShortFormBlockingEnabled(AppTargets.INSTAGRAM)
        set(value) = setShortFormBlocking(AppTargets.INSTAGRAM, value)

    /** Instagram: cover the Explore recommendation grid (search stays usable). */
    var blockInstagramExplore: Boolean
        get() = app(AppTargets.INSTAGRAM).blockExplore
        set(value) = changeApp(AppTargets.INSTAGRAM) { copy(blockExplore = value) }

    var blockYouTubeShorts: Boolean
        get() = isShortFormBlockingEnabled(AppTargets.YOUTUBE)
        set(value) = setShortFormBlocking(AppTargets.YOUTUBE, value)

    var blockTikTokScroll: Boolean
        get() = isShortFormBlockingEnabled(AppTargets.TIKTOK_GLOBAL)
        set(value) = setShortFormBlocking(AppTargets.TIKTOK_GLOBAL, value)

    val promptTikTokTime: Boolean get() = isTimePromptEnabled(AppTargets.TIKTOK_GLOBAL)

    /** TikTok: videos allowed per session before the pause interrupts (0 = no quota). */
    var tiktokVideoQuota: Int
        get() = app(AppTargets.TIKTOK_GLOBAL).videosPerSession
        set(value) = changeApp(AppTargets.TIKTOK_GLOBAL) { copy(videosPerSession = value) }

    fun isAppProtected(packageName: String): Boolean =
        isShortFormBlockingEnabled(packageName) || isTimePromptEnabled(packageName)

    fun setAppProtected(packageName: String, enabled: Boolean) {
        setShortFormBlocking(packageName, enabled)
        setTimePrompt(packageName, enabled)
    }

    /** Only Instagram, YouTube and TikTok have short-form video to block. */
    fun setShortFormBlocking(packageName: String, enabled: Boolean) {
        if (packageName !in supervised || supervised.isTextFeed(packageName)) return
        changeApp(packageName) { copy(blockShortForm = enabled) }
    }

    fun setTimePrompt(packageName: String, enabled: Boolean) {
        if (packageName !in supervised) return
        changeApp(packageName) { copy(pause = enabled) }
    }

    fun isShortFormBlockingEnabled(packageName: String): Boolean = app(packageName).blockShortForm

    fun isTimePromptEnabled(packageName: String): Boolean =
        packageName in supervised && app(packageName).pause

    /** Session timer: when off, the pause only asks to breathe and the session has no limit. */
    fun isSessionTimerEnabled(packageName: String): Boolean = app(packageName).sessionTimer

    fun setSessionTimerEnabled(packageName: String, enabled: Boolean) =
        changeApp(packageName) { copy(sessionTimer = enabled) }

    /** Units allowed before the next interruption in the current session (0 = unlimited). */
    fun effectiveQuota(packageName: String): Int = VideoQuota.effective(
        app(packageName).videosPerSession,
        sessions.extraQuota(key(packageName))
    )

    // ---------------------------------------------------------------------
    // Sessions
    // ---------------------------------------------------------------------

    /** Extra rounds already taken since the last regular session. */
    fun extraRounds(packageName: String): Int = sessions.extraRounds(key(packageName))

    fun grantExtraRound(packageName: String, amount: Int) =
        sessions.grantExtraRound(key(packageName), amount)

    fun resetExtraRounds(packageName: String) = sessions.resetExtraRounds(key(packageName))

    /** Registers an interception and returns how many there were in the last 10 minutes. */
    fun registerOpenAttempt(packageName: String): Int = sessions.registerOpen(key(packageName))

    fun setSessionDurationMinutes(packageName: String, minutes: Int) =
        sessions.startTimed(key(packageName), minutes)

    fun startOpenSession(packageName: String) = sessions.startOpen(key(packageName))

    fun isOpenSession(packageName: String): Boolean = sessions.isOpen(key(packageName))

    fun markAppLeft(packageName: String) = sessions.markLeft(key(packageName))

    fun expireSessionIfAwayTooLong(packageName: String) = sessions.onReturn(key(packageName))

    fun getSessionExpiryMs(packageName: String): Long = sessions.expiryMs(key(packageName))

    fun getSessionProgress(packageName: String): Float = sessions.progress(key(packageName))

    fun isSessionActive(packageName: String): Boolean = sessions.isActive(key(packageName))

    fun getRemainingSeconds(packageName: String): Long = sessions.remainingSeconds(key(packageName))

    fun clearSession(packageName: String) = sessions.end(key(packageName))

    fun clearAllSessions() = sessions.endAll()

    companion object {
        const val TONE_EMPATHIC = 0
        const val TONE_DIRECT = 1
        const val TONE_CUSTOM = 2

        const val INDICATOR_LINE = 0
        const val INDICATOR_PILL = 1
        const val INDICATOR_HIDDEN = 2
    }
}
