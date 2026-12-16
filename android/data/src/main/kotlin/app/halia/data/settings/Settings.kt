package app.halia.data.settings

import app.halia.domain.pause.Level
import app.halia.domain.usage.Goals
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
    /** The goal of all the apps together, from before each had its own (see [withGoalPerApp]). */
    val dailyGoalMinutes: Int? = null,
    val pause: PauseSettings = PauseSettings(),
    val night: NightSettings = NightSettings(),
    /** How the session time is shown over the app: 0 = line, 1 = pill, 2 = hidden. */
    val timerIndicator: Int = 0,
    val summaries: Boolean = false,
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

    /** The daily goals of these apps, in minutes: those that have one and are not off. */
    fun goals(packageNames: Iterable<String>): Map<String, Int> = buildMap {
        for (name in packageNames) app(name).goalMinutes?.let { put(name, it) }
    }

    /**
     * Shares the old goal of all the apps together out, so that the general goal stays the same:
     * by [recentUse], the seconds in each app, or equally among those with a pause if there is
     * none.
     */
    internal fun withGoalPerApp(recentUse: Map<String, Int>): Settings {
        val total = dailyGoalMinutes ?: return this
        val known = (apps.keys + customApps.map { it.packageName }).filter { app(it).enabled }
        val used = recentUse.filter { it.key in known && it.value > 0 }
        val use = used.ifEmpty { known.filter { app(it).pause }.associateWith { 1 } }
        return Goals.share(total, use).entries.fold(copy(dailyGoalMinutes = null)) { all, goal ->
            all.withApp(goal.key) { it.copy(goalMinutes = goal.value) }
        }
    }

    /** The level that applies in an app: its own or the general one. */
    fun level(packageName: String): Level = chosen(packageName).level ?: pause.level

    /** Changes the level of an app, or the general one without a [packageName]. */
    fun withLevel(packageName: String?, level: Level?): Settings = if (packageName == null) {
        copy(pause = pause.copy(level = checkNotNull(level)))
    } else {
        withApp(packageName) { it.copy(level = level) }
    }

    /** Whether the pause of an app asks for a challenge during the night. */
    fun hasNightChallenge(packageName: String): Boolean =
        night.enabled && chosen(packageName).nightChallenge && level(packageName).hasChallenge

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
    /** The general one: each app can have its own. */
    val level: Level = Level.BALANCED,
    /** Offers skipping the wait when in a real hurry. */
    val emergencySkip: Boolean = true
)

/** The hours, in minutes from midnight, in which the pause asks for a challenge. */
@Serializable
data class NightSettings(
    val enabled: Boolean = true,
    val startMinutes: Int = 23 * 60,
    val endMinutes: Int = 6 * 60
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
    /** With [blockShortForm], Reels or Shorts are hidden only once their daily quota is spent. */
    val shortFormQuota: Boolean = false,
    val blockExplore: Boolean = false,
    /** Videos per session before the pause comes back (0 = no limit). */
    val videosPerSession: Int = 0,
    /** How much the pause grows here, or null for the general level. */
    val level: Level? = null,
    /** The challenge at night, if there is one (see [NightSettings]). */
    val nightChallenge: Boolean = true,
    /** Minutes a day, or null without a goal. */
    val goalMinutes: Int? = null
) {
    /** Never to be seen, whatever the time of the day. */
    val alwaysHidesShortForm: Boolean get() = blockShortForm && !shortFormQuota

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
