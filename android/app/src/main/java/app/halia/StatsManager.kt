package app.halia

import app.halia.data.HaliaData
import app.halia.domain.history.Block
import app.halia.domain.history.DaySummary
import app.halia.domain.history.HistoryEvent
import app.halia.domain.history.Stop
import app.halia.domain.usage.DailyUsage
import app.halia.domain.usage.HaliaDay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import org.json.JSONArray
import org.json.JSONObject

/**
 * The history in the shape the v1 screens expect. It stores nothing: the events live in
 * [app.halia.data.history.HistoryRepository]. It goes away with those screens (phase 5).
 *
 * Only real, measured events — no estimates:
 *  - usage: seconds a supervised app was actually on screen
 *  - prompts: openings intercepted by the breathing pause (and the hour they happened)
 *  - resists: times the user chose to leave after the pause
 *  - blocks: shield taps, stopped scrolls and quota stops
 *  - sessions / budget: sessions granted and the minutes chosen
 */
@Singleton
class StatsManager @Inject constructor(
    data: HaliaData,
    /** A provider because the widget shows these numbers: each one needs the other. */
    private val widget: Provider<WidgetUpdater>
) {

    private val history = data.history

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

    class DayStats(day: DaySummary) {
        val date: LocalDate = day.date
        val resists = day.total.stayedOut
        val budget = day.total.grantedMinutes
        val sessions = day.total.sessions
        val blocks = day.total.blocks

        /** Openings intercepted by the breathing pause. */
        val prompts = day.total.opens
        val hours = day.opensByHour
        val usageSec = day.total.usageSeconds
        val apps: Map<String, AppDay> = day.apps.mapValues { (_, app) ->
            AppDay(
                app.grantedMinutes,
                app.sessions,
                app.stayedOut,
                app.blocks,
                app.usageSeconds,
                app.opens
            )
        }

        /** Real minutes measured inside supervised apps. */
        val usedMinutes: Int get() = DailyUsage.roundedMinutes(usageSec)

        fun appUsedMinutes(key: String): Int = apps[key]?.usedMinutes ?: 0

        /** Share of intercepted openings where the user chose to leave (0-100), or null without data. */
        val exitRate: Int? get() = DailyUsage.exitRate(resists, prompts)

        fun toJson(): JSONObject = JSONObject().apply {
            put("blocks", blocks)
            put("resists", resists)
            put("budget", budget)
            put("sessions", sessions)
            put("usage", usageSec)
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
            put("hours", JSONArray(hours))
        }
    }

    // ---------------------------------------------------------------------
    // Recording
    // ---------------------------------------------------------------------

    fun recordBlocked(packageName: String, what: Block) =
        record(HistoryEvent.Blocked(key(packageName), now(), what))

    fun recordImpulseResisted(packageName: String) =
        record(HistoryEvent.StayedOut(key(packageName), now()))

    /** [minutes] as chosen in the pause, or null when there was no time to choose. */
    fun recordSessionGranted(packageName: String, after: Stop, minutes: Int?) =
        record(HistoryEvent.WentIn(key(packageName), now(), after, minutes))

    /** Real foreground time measured by the accessibility service, up to now. */
    fun recordUsage(packageName: String, seconds: Int) {
        if (seconds <= 0) return
        record(HistoryEvent.Usage(key(packageName), now() - seconds * 1000L, seconds))
    }

    /** Called every time the breathing pause intercepts an opening (not for time-up / quota stops). */
    fun recordPromptShown(packageName: String) =
        record(HistoryEvent.PauseShown(key(packageName), now()))

    private fun record(event: HistoryEvent) {
        history.record(event)
        widget.get().requestUpdate()
    }

    private fun key(packageName: String) = AppTargets.canonicalKey(packageName)

    private fun now() = System.currentTimeMillis()

    // ---------------------------------------------------------------------
    // Reading
    // ---------------------------------------------------------------------

    private fun dayOf(atMs: Long) = HaliaDay.of(atMs, ZoneId.systemDefault())

    /** The day it is now for Halia: until 06:00, still yesterday's date (see [HaliaDay]). */
    fun currentDay(): LocalDate = dayOf(now())

    fun today(): DayStats = lastDays(1).single()

    /** Openings avoided since Halia started recording (real count). */
    fun getTotalResists(): Int = allRecordedDays().sumOf { it.resists }

    /** Last [count] days, oldest first, today included. */
    fun lastDays(count: Int, endingAt: LocalDate = currentDay()): List<DayStats> = history.value
        .days(endingAt.minusDays(count - 1L), endingAt, ZoneId.systemDefault())
        .map(::DayStats)

    fun monthToDate(): List<DayStats> {
        val today = currentDay()
        return lastDays(today.dayOfMonth, today)
    }

    fun allRecordedDays(): List<DayStats> {
        val today = currentDay()
        return lastDays(DailyUsage.recordedSpanDays(firstDate(), today), today)
    }

    /** First day with data: the one Halia started recording on, as far back as days are kept. */
    fun firstDate(): LocalDate = maxOf(lifetimeSince(), DailyUsage.pruneCutoff(currentDay()))

    /**
     * Real seconds measured per app since Halia started recording. Unlike the daily history
     * (see [DailyUsage.KEEP_DAYS]) this is never cut, so "Total" stays complete.
     */
    fun lifetimeUsageSec(): Map<String, Int> =
        APP_KEYS.associateWith { 0 } + history.value.lifetimeSeconds()

    /** Date the lifetime counters start from. */
    fun lifetimeSince(): LocalDate = dayOf(history.value.sinceMs)

    /**
     * Consecutive days (ending today) on which the real measured usage stayed within the daily goal.
     */
    fun getStreakDays(goalMinutes: Int): Int {
        val days = allRecordedDays().associateBy { it.date }
        return DailyUsage.streakDays(currentDay(), firstDate(), goalMinutes) {
            days[it]?.usedMinutes ?: 0
        }
    }

    fun resetAll() = history.startOver()

    fun exportJson(prefsManager: PrefsManager): String {
        val root = JSONObject()
        root.put("app", "Halia")
        root.put("exported_at", LocalDateTime.now().toString())
        root.put("daily_goal_minutes", prefsManager.dailyGoalMinutes)
        root.put(
            "note",
            "Datos medidos en el dispositivo: usage = segundos en pantalla, hours = aperturas interceptadas por hora. Cada día va de 06:00 a 06:00"
        )
        root.put("streak_days", getStreakDays(prefsManager.dailyGoalMinutes))
        root.put("lifetime_usage_seconds", JSONObject(lifetimeUsageSec()))
        root.put("lifetime_since", lifetimeSince().toString())
        val days = JSONObject()
        allRecordedDays().filter { it.apps.isNotEmpty() }
            .forEach { days.put(it.date.toString(), it.toJson()) }
        root.put("days", days)
        return root.toString(2)
    }

    companion object {
        const val APP_IG = AppTargets.INSTAGRAM
        const val APP_YT = AppTargets.YOUTUBE
        const val APP_TT = AppTargets.TIKTOK_GLOBAL
        const val APP_X = AppTargets.X
        const val APP_RD = AppTargets.REDDIT
        val APP_KEYS = listOf(APP_IG, APP_YT, APP_TT, APP_X, APP_RD)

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
