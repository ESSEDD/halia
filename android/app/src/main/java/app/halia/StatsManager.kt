package app.halia

import android.content.Context
import android.content.SharedPreferences
import app.halia.domain.usage.DailyUsage
import app.halia.domain.usage.HaliaDay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.json.JSONArray
import org.json.JSONObject

/**
 * 100% local, offline statistics stored strictly in private SharedPreferences.
 * Only real, measured events are stored — no estimates:
 *  - usage: seconds a supervised app was actually on screen
 *  - prompts: openings intercepted by the breathing pause (and the hour they happened)
 *  - resists: times the user chose to leave after the pause
 *  - blocks: shield taps, stopped scrolls and quota stops
 *  - sessions / budget: sessions granted and the minutes chosen
 */
class StatsManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    data class AppDay(
        var budget: Int = 0,
        var sessions: Int = 0,
        var resists: Int = 0,
        var blocks: Int = 0,
        var usageSec: Int = 0,
        var prompts: Int = 0
    ) {
        val usedMinutes: Int get() = DailyUsage.roundedMinutes(usageSec)
    }

    data class DayStats(
        val date: LocalDate,
        var scrolls: Int = 0,
        var tabs: Int = 0,
        var resists: Int = 0,
        var budget: Int = 0,
        var sessions: Int = 0,
        val apps: MutableMap<String, AppDay> = mutableMapOf(),
        val hours: IntArray = IntArray(24),
        var usageSec: Int = 0,
        /** True once real foreground time is measured for this day (v1.1+). */
        var tracked: Boolean = false
    ) {
        /** Real minutes measured inside supervised apps. */
        val usedMinutes: Int get() = DailyUsage.roundedMinutes(usageSec)

        fun appUsedMinutes(key: String): Int = apps[key]?.usedMinutes ?: 0

        val blocks: Int get() = scrolls + tabs

        /** Openings intercepted by the breathing pause. */
        val prompts: Int get() = hours.sum()

        /** Share of intercepted openings where the user chose to leave (0-100), or null without data. */
        val exitRate: Int? get() = DailyUsage.exitRate(resists, prompts)

        fun app(key: String): AppDay = apps.getOrPut(key) { AppDay() }

        fun toJson(): JSONObject = JSONObject().apply {
            put("scrolls", scrolls)
            put("tabs", tabs)
            put("resists", resists)
            put("budget", budget)
            put("sessions", sessions)
            put("usage", usageSec)
            put("tracked", tracked)
            val appsJson = JSONObject()
            apps.forEach { (k, v) ->
                appsJson.put(
                    k,
                    JSONObject().apply {
                        put("budget", v.budget)
                        put("sessions", v.sessions)
                        put("resists", v.resists)
                        put("blocks", v.blocks)
                        put("usage", v.usageSec)
                        put("prompts", v.prompts)
                    }
                )
            }
            put("apps", appsJson)
            put("hours", JSONArray().apply { hours.forEach { put(it) } })
        }

        companion object {
            fun fromJson(date: LocalDate, json: JSONObject): DayStats {
                val day = DayStats(
                    date = date,
                    scrolls = json.optInt("scrolls"),
                    tabs = json.optInt("tabs"),
                    resists = json.optInt("resists"),
                    budget = json.optInt("budget"),
                    sessions = json.optInt("sessions"),
                    usageSec = json.optInt("usage"),
                    tracked = json.optBoolean("tracked", false)
                )
                json.optJSONObject("apps")?.let { appsJson ->
                    appsJson.keys().forEach { k ->
                        val a = appsJson.optJSONObject(k) ?: return@forEach
                        day.apps[k] = AppDay(
                            a.optInt("budget"),
                            a.optInt("sessions"),
                            a.optInt("resists"),
                            a.optInt("blocks"),
                            a.optInt("usage"),
                            a.optInt("prompts")
                        )
                    }
                }
                json.optJSONArray("hours")?.let { arr ->
                    for (i in 0 until minOf(24, arr.length())) day.hours[i] = arr.optInt(i)
                }
                return day
            }
        }
    }

    // ---------------------------------------------------------------------
    // Recording
    // ---------------------------------------------------------------------

    fun recordScrollBlocked(packageName: String) = mutateToday { day ->
        day.scrolls++
        day.app(appKey(packageName)).blocks++
    }

    fun recordTabBlocked(packageName: String) = mutateToday { day ->
        day.tabs++
        day.app(appKey(packageName)).blocks++
    }

    fun recordImpulseResisted(packageName: String) = mutateToday { day ->
        day.resists++
        day.app(appKey(packageName)).resists++
    }

    fun recordSessionBudgeted(packageName: String, minutes: Int) = mutateToday { day ->
        day.budget += minutes
        day.sessions++
        day.app(appKey(packageName)).apply {
            budget += minutes
            sessions++
        }
    }

    /** Real foreground time measured by the accessibility service. */
    fun recordUsage(packageName: String, seconds: Int) {
        if (seconds <= 0) return
        mutateToday { day ->
            day.usageSec += seconds
            day.app(appKey(packageName)).usageSec += seconds
        }
        addLifetime(appKey(packageName), seconds)
    }

    /**
     * Real seconds measured per app since Halia started recording. Unlike the daily
     * history (kept [KEEP_DAYS] days) this never gets pruned, so "Total" stays complete.
     */
    fun lifetimeUsageSec(): Map<String, Int> {
        ensureInit()
        val map = APP_KEYS.associateWith { 0 }.toMutableMap()
        prefs.all.forEach { (k, v) ->
            if (k.startsWith(KEY_LIFE_PREFIX) && v is Int) map[k.removePrefix(KEY_LIFE_PREFIX)] = v
        }
        return map
    }

    /** Date the lifetime counters start from (oldest recorded day ever seen). */
    fun lifetimeSince(): LocalDate {
        ensureInit()
        return runCatching {
            LocalDate.parse(prefs.getString(KEY_LIFE_SINCE, null))
        }.getOrDefault(firstDate())
    }

    @Synchronized
    private fun addLifetime(key: String, seconds: Int) {
        val k = KEY_LIFE_PREFIX + key
        prefs.edit().putInt(k, prefs.getInt(k, 0) + seconds).apply()
    }

    /** One-off: seed the lifetime counters from the daily records that already exist. */
    private fun seedLifetimeIfNeeded() {
        if (prefs.getBoolean(KEY_LIFE_SEEDED, false)) return
        val sums = mutableMapOf<String, Int>()
        prefs.all.forEach { (key, value) ->
            if (!key.startsWith("day_") || value !is String) return@forEach
            val apps =
                runCatching { JSONObject(value).optJSONObject("apps") }.getOrNull()
                    ?: return@forEach
            apps.keys().forEach { k ->
                sums[k] =
                    (sums[k] ?: 0) + (apps.optJSONObject(k)?.optInt("usage") ?: 0)
            }
        }
        val editor = prefs.edit()
        sums.forEach { (k, v) -> editor.putInt(KEY_LIFE_PREFIX + k, v) }
        editor.putString(
            KEY_LIFE_SINCE,
            prefs.getString(KEY_FIRST_DATE, currentDay().toString())
        )
        editor.putBoolean(KEY_LIFE_SEEDED, true).commit()
    }

    /** Called every time the breathing pause intercepts an opening (not for time-up / quota stops). */
    fun recordPromptShown(packageName: String) = mutateToday { day ->
        day.hours[DailyUsage.hourOf(LocalDateTime.now())]++
        day.app(appKey(packageName)).prompts++
    }

    // ---------------------------------------------------------------------
    // Today
    // ---------------------------------------------------------------------

    /** The day it is now for Halia: until 06:00, still yesterday's date (see [HaliaDay]). */
    fun currentDay(): LocalDate = HaliaDay.of(System.currentTimeMillis(), ZoneId.systemDefault())

    fun today(): DayStats = loadDay(currentDay())

    fun getImpulsesResistedToday(): Int = today().resists
    fun getShortFormBlocksToday(): Int = today().blocks
    fun getMinutesBudgetedToday(): Int = today().budget
    fun getMinutesUsedToday(): Int = today().usedMinutes

    /** Openings avoided since Halia started recording (real count). */
    fun getTotalResists(): Int = allRecordedDays().sumOf { it.resists }

    // ---------------------------------------------------------------------
    // History
    // ---------------------------------------------------------------------

    /** Last [count] days, oldest first, today included. */
    fun lastDays(count: Int, endingAt: LocalDate = currentDay()): List<DayStats> =
        (count - 1 downTo 0).map { loadDay(endingAt.minusDays(it.toLong())) }

    fun monthToDate(): List<DayStats> {
        val today = currentDay()
        return lastDays(today.dayOfMonth, today)
    }

    fun allRecordedDays(): List<DayStats> {
        ensureInit()
        val first = firstDate()
        val today = currentDay()
        return lastDays(DailyUsage.recordedSpanDays(first, today), today)
    }

    fun firstDate(): LocalDate {
        ensureInit()
        return runCatching { LocalDate.parse(prefs.getString(KEY_FIRST_DATE, null)) }
            .getOrDefault(currentDay())
    }

    /**
     * Consecutive days (ending today) on which the real measured usage stayed within the daily goal.
     */
    fun getStreakDays(goalMinutes: Int): Int {
        ensureInit()
        return DailyUsage.streakDays(currentDay(), firstDate(), goalMinutes) {
            loadDay(it).usedMinutes
        }
    }

    fun resetAll() {
        prefs.edit().clear().apply()
        ensureInit()
    }

    fun exportJson(prefsManager: PrefsManager): String {
        val root = JSONObject()
        root.put("app", "Halia")
        root.put("exported_at", java.time.LocalDateTime.now().toString())
        root.put("daily_goal_minutes", prefsManager.dailyGoalMinutes)
        root.put(
            "note",
            "Datos medidos en el dispositivo: usage = segundos en pantalla, hours = aperturas interceptadas por hora. Cada día va de 06:00 a 06:00"
        )
        root.put("streak_days", getStreakDays(prefsManager.dailyGoalMinutes))
        root.put(
            "lifetime_usage_seconds",
            JSONObject().apply {
                lifetimeUsageSec().forEach { (k, v) -> put(k, v) }
            }
        )
        root.put("lifetime_since", lifetimeSince().toString())
        val days = JSONObject()
        allRecordedDays().forEach { d ->
            if (d.budget + d.blocks + d.resists + d.sessions + d.usageSec + d.hours.sum() > 0) {
                days.put(d.date.toString(), d.toJson())
            }
        }
        root.put("days", days)
        return root.toString(2)
    }

    // ---------------------------------------------------------------------
    // Internals
    // ---------------------------------------------------------------------

    private fun appKey(packageName: String): String = when {
        packageName == AppTargets.INSTAGRAM -> APP_IG
        packageName == AppTargets.YOUTUBE -> APP_YT
        AppTargets.isTikTok(packageName) -> APP_TT
        packageName == AppTargets.X -> APP_X
        packageName == AppTargets.REDDIT -> APP_RD
        else -> customKey(packageName)
    }

    @Synchronized
    private fun mutateToday(block: (DayStats) -> Unit) {
        val day = today()
        day.tracked = true
        block(day)
        saveDay(day)
        HaliaWidget.requestUpdate(appContext)
    }

    private fun dayKey(date: LocalDate) = "day_$date"

    private fun loadDay(date: LocalDate): DayStats {
        ensureInit()
        val raw = prefs.getString(dayKey(date), null) ?: return DayStats(date)
        return runCatching { DayStats.fromJson(date, JSONObject(raw)) }.getOrDefault(DayStats(date))
    }

    private fun saveDay(day: DayStats) {
        prefs.edit().putString(dayKey(day.date), day.toJson().toString()).apply()
    }

    private fun ensureInit() {
        if (prefs.getString(KEY_FIRST_DATE, null) != null) {
            seedLifetimeIfNeeded()
            pruneIfNeeded()
            return
        }
        val today = currentDay()
        val editor = prefs.edit().putString(KEY_FIRST_DATE, today.toString())

        // Migrate the legacy single-day counters (v1.0) into today's record.
        if (prefs.getString(KEY_LEGACY_LAST_DATE, null) == today.toString()) {
            val legacy = DayStats(
                date = today,
                scrolls = prefs.getInt("scrolls_blocked_today", 0),
                tabs = prefs.getInt("tab_blocks_today", 0),
                resists = prefs.getInt("impulses_resisted_today", 0),
                budget = prefs.getInt("minutes_budgeted_today", 0),
                sessions = prefs.getInt("sessions_today", 0)
            )
            editor.putString(dayKey(today), legacy.toJson().toString())
        }
        editor.commit()
        seedLifetimeIfNeeded()
    }

    private fun pruneIfNeeded() {
        val day = currentDay()
        val today = day.toString()
        if (prefs.getString(KEY_LAST_PRUNE, null) == today) return
        val cutoff = DailyUsage.pruneCutoff(day)
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith("day_") }.forEach { key ->
            val date = runCatching { LocalDate.parse(key.removePrefix("day_")) }.getOrNull()
            if (date == null || date.isBefore(cutoff)) editor.remove(key)
        }
        val first = runCatching {
            LocalDate.parse(prefs.getString(KEY_FIRST_DATE, null))
        }.getOrNull()
        if (first != null &&
            first.isBefore(cutoff)
        ) {
            editor.putString(KEY_FIRST_DATE, cutoff.toString())
        }
        editor.putString(KEY_LAST_PRUNE, today).apply()
    }

    companion object {
        private const val PREFS_NAME = "antiscroll_stats"
        private const val KEY_FIRST_DATE = "first_date"
        private const val KEY_LAST_PRUNE = "last_prune"
        private const val KEY_LEGACY_LAST_DATE = "last_date"
        private const val KEEP_DAYS = DailyUsage.KEEP_DAYS
        private const val KEY_LIFE_PREFIX = "life_usage_"
        private const val KEY_LIFE_SINCE = "life_since"
        private const val KEY_LIFE_SEEDED = "life_seeded"

        const val APP_IG = "ig"
        const val APP_YT = "yt"
        const val APP_TT = "tt"
        const val APP_X = "x"
        const val APP_RD = "rd"
        val APP_KEYS = listOf(APP_IG, APP_YT, APP_TT, APP_X, APP_RD)

        /** Stats key for a custom app ("c:" + package name). */
        fun customKey(packageName: String) = "c:$packageName"

        /** Seconds → "3h 12m" (rounded to the minute). */
        fun formatSeconds(total: Int): String = formatMinutes((total + 30) / 60)

        fun formatMinutes(total: Int): String {
            val h = total / 60
            val m = total % 60
            return when {
                h == 0 -> "${m}m"
                m == 0 -> "${h}h"
                else -> "${h}h ${m}m"
            }
        }
    }
}
