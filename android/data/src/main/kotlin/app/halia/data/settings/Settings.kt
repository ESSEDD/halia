package app.halia.data.settings

import kotlinx.serialization.Serializable

/**
 * Everything the user can configure. Stored as one JSON file, so a later version can add a field
 * with a default value and nothing needs migrating.
 *
 * What belongs to one app lives in [apps]; what applies to all of them, here.
 */
@Serializable
data class Settings(
    val onboardingDone: Boolean = false,
    val theme: Theme = Theme.SYSTEM,
    /** When the accessibility service stopped (wall clock), or null while it works or is new. */
    val stoppedAtMs: Long? = null,
    val userName: String = "",
    val profileTitle: String = "Pausa Consciente",
    /** Patterns picked in the onboarding (positions in its list). */
    val attentionPatterns: Set<Int> = emptySet(),
    /** v1's goal: a single one for all the supervised apps together. */
    val dailyGoalMinutes: Int = 30,
    val pause: PauseSettings = PauseSettings(),
    val night: NightSettings = NightSettings(),
    /** How the session time is shown over the app: 0 = line, 1 = pill, 2 = hidden. */
    val timerIndicator: Int = 0,
    val summaries: Boolean = false,
    /** Lowering a protection asks for a 30 s wait. */
    val protectionLock: Boolean = true,
    /** By package name, as the user left them. What applies is [app]. */
    val apps: Map<String, AppSettings> = AppSettings.BUILT_IN,
    /** Apps the user added, in the order they were added. */
    val customApps: List<CustomApp> = emptyList(),
    val focusSchedules: List<FocusSchedule> = emptyList()
) {
    /** What Halia does in an app now: nothing while the user has it turned off. */
    fun app(packageName: String): AppSettings =
        chosen(packageName).let { if (it.enabled) it else AppSettings.OFF }

    /** What the user chose for an app, kept while it is off. */
    fun chosen(packageName: String): AppSettings = apps[packageName] ?: AppSettings()

    fun withApp(packageName: String, change: (AppSettings) -> AppSettings): Settings =
        copy(apps = apps + (packageName to change(chosen(packageName))))

    /** The schedules that can apply to an app: none while it is off. */
    fun schedules(packageName: String): List<FocusSchedule> =
        focusSchedules.filter { packageName in it.apps && app(packageName).enabled }

    fun withSchedule(schedule: FocusSchedule): Settings {
        val isNew = focusSchedules.none { it.id == schedule.id }
        val all = focusSchedules.map { if (it.id == schedule.id) schedule else it }
        return copy(focusSchedules = if (isNew) all + schedule else all)
    }
}

/** The names are stored: do not rename them. */
@Serializable
enum class Theme { SYSTEM, LIGHT, DARK }

/** The pause before opening an app. */
@Serializable
data class PauseSettings(
    val seconds: Int = 2,
    val breathingOrb: Boolean = true,
    /** 0 = empathic, 1 = direct, 2 = [mantra]. */
    val tone: Int = 0,
    val mantra: String = "",
    /** Offers skipping the wait when in a real hurry. */
    val emergencySkip: Boolean = true
)

/** The night window, in minutes from midnight. */
@Serializable
data class NightSettings(
    val enabled: Boolean = false,
    val startMinutes: Int = 23 * 60,
    val endMinutes: Int = 8 * 60,
    /** Doubles the pause inside the window. */
    val longerPause: Boolean = true
)

/**
 * What Halia does in one app. The defaults are those of an app the user adds: a pause and a session
 * timer, the only protections that work in any app.
 */
@Serializable
data class AppSettings(
    /** Off: Halia only measures the time in the app. */
    val enabled: Boolean = true,
    val pause: Boolean = true,
    /** Off: the pause gives way to a session without a time limit. */
    val sessionTimer: Boolean = true,
    /** Reels, Shorts or, in TikTok, the whole feed. */
    val blockShortForm: Boolean = false,
    val blockExplore: Boolean = false,
    /** Videos per session before the pause comes back (0 = no limit). */
    val videosPerSession: Int = 0
) {
    internal companion object {
        val OFF = AppSettings(enabled = false, pause = false, sessionTimer = false)

        /** Starting point for the apps Halia knows. */
        val BUILT_IN = mapOf(
            "com.instagram.android" to AppSettings(blockShortForm = true, blockExplore = true),
            "com.google.android.youtube" to AppSettings(blockShortForm = true),
            "com.zhiliaoapp.musically" to AppSettings(pause = false, videosPerSession = 10),
            "com.twitter.android" to AppSettings(pause = false),
            "com.reddit.frontpage" to AppSettings(pause = false)
        )
    }
}

/** An app the user added to Halia. */
@Serializable
data class CustomApp(val packageName: String, val label: String)
