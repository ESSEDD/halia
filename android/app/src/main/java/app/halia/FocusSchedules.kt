package app.halia

import android.content.Context
import app.halia.domain.schedule.FocusRules
import app.halia.domain.schedule.WeeklyWindow
import java.time.LocalDateTime
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * "Horarios de foco": time windows (e.g. Work, Mon–Fri 09:00–14:00) in which the selected
 * supervised apps are either fully blocked or behind a long pause. Stored locally as JSON.
 */
data class FocusSchedule(
    val id: String = UUID.randomUUID().toString(),
    var name: String = "Trabajo",
    var icon: Int = 0,
    /** Bit i = day i, Monday = 0 … Sunday = 6. */
    var days: Int = 0b0011111,
    /** Minutes from midnight. end < start means the window crosses midnight. */
    var start: Int = 9 * 60,
    var end: Int = 14 * 60,
    /** true = bloqueo total, false = pausa larga. */
    var block: Boolean = true,
    /** Canonical package names of the apps affected. */
    var apps: MutableSet<String> = mutableSetOf(),
    var enabled: Boolean = true
) {
    /** The time window itself (fields are mutable while editing, so built on demand). */
    private fun window() = WeeklyWindow(days, start, end, enabled)

    fun hasDay(day: Int) = window().hasDay(day)

    fun appliesTo(packageName: String) = AppTargets.canonicalKey(packageName) in apps

    /** Is this window active at [now]? Handles windows that cross midnight. */
    fun isActiveAt(now: LocalDateTime): Boolean = window().isActiveAt(now)

    /** Milliseconds until this window next starts (within 7 days), or null. */
    fun millisUntilNextStart(now: LocalDateTime): Long? = window().millisUntilNextStart(now)

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("icon", icon)
        put("days", days)
        put("start", start)
        put("end", end)
        put("block", block)
        put("enabled", enabled)
        put("apps", JSONArray().apply { apps.forEach { put(it) } })
    }

    companion object {
        val ICONS =
            listOf(
                R.drawable.ic_work,
                R.drawable.ic_menu_book,
                R.drawable.ic_bedtime,
                R.drawable.ic_self_improvement,
                R.drawable.ic_computer
            )
        val ICON_LABELS = listOf("Trabajo", "Estudio", "Noche", "Pausa", "Foco")
        val DAY_LETTERS = listOf("L", "M", "X", "J", "V", "S", "D")

        fun fromJson(o: JSONObject) = FocusSchedule(
            id = o.optString("id", UUID.randomUUID().toString()),
            name = o.optString("name", "Foco"),
            icon = o.optInt("icon"),
            days = o.optInt("days"),
            start = o.optInt("start"),
            end = o.optInt("end"),
            block = o.optBoolean("block", true),
            apps = mutableSetOf<String>().apply {
                o.optJSONArray("apps")?.let { a ->
                    for (i in 0 until a.length()) add(a.optString(i))
                }
            },
            enabled = o.optBoolean("enabled", true)
        )

        fun fmt(min: Int): String = String.format("%02d:%02d", min / 60, min % 60)
    }
}

object FocusStore {
    private const val PREFS = "antiscroll_focus"
    private const val KEY = "schedules"

    fun load(context: Context): MutableList<FocusSchedule> {
        val raw =
            context.applicationContext.getSharedPreferences(
                PREFS,
                Context.MODE_PRIVATE
            ).getString(KEY, null)
                ?: return mutableListOf()
        return runCatching {
            val arr = JSONArray(raw)
            MutableList(arr.length()) { FocusSchedule.fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(mutableListOf())
    }

    fun save(context: Context, list: List<FocusSchedule>) {
        val arr = JSONArray().apply { list.forEach { put(it.toJson()) } }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
    }

    fun upsert(context: Context, schedule: FocusSchedule) {
        val list = load(context)
        val i = list.indexOfFirst { it.id == schedule.id }
        if (i >= 0) list[i] = schedule else list.add(schedule)
        save(context, list)
    }

    fun delete(context: Context, id: String) = save(
        context,
        load(context).filterNot {
            it.id == id
        }
    )

    /** The active window that affects [packageName]; a total block wins over a long pause. */
    fun activeFor(
        context: Context,
        packageName: String,
        now: LocalDateTime = LocalDateTime.now()
    ): FocusSchedule? = FocusRules.strongest(
        load(context).filter { it.appliesTo(packageName) && it.isActiveAt(now) }
    ) { it.block }

    fun activeAny(context: Context, now: LocalDateTime = LocalDateTime.now()): FocusSchedule? =
        FocusRules.strongest(load(context).filter { it.isActiveAt(now) }) { it.block }

    /** Next start among windows affecting [packageName], in ms (used to re-check while inside the app). */
    fun millisUntilNextStart(
        context: Context,
        packageName: String,
        now: LocalDateTime = LocalDateTime.now()
    ): Long? = load(context).filter {
        it.appliesTo(packageName)
    }.mapNotNull { it.millisUntilNextStart(now) }.minOrNull()
}
