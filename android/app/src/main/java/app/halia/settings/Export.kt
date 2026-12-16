package app.halia.settings

import android.content.Context
import android.net.Uri
import app.halia.Days
import app.halia.data.HaliaData
import app.halia.domain.history.DaySummary
import app.halia.domain.history.Tally
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** The user's data in a file of their own. The names inside are those of v1's export. */
class Export @Inject constructor(
    @ApplicationContext private val context: Context,
    private val data: HaliaData,
    private val days: Days
) {

    suspend fun writeTo(file: Uri): Boolean {
        val text = json()
        return withContext(Dispatchers.IO) {
            try {
                val out = context.contentResolver.openOutputStream(file, "wt")
                out?.use { it.write(text.toByteArray()) } != null
            } catch (_: IOException) {
                false
            }
        }
    }

    fun json(): String = JSONObject()
        .put("app", "Halia")
        .put("exported_at", LocalDateTime.now().toString())
        .put("note", NOTE)
        .put("daily_goal_minutes", JSONObject(goals()))
        .put("lifetime_usage_seconds", JSONObject(data.history.value.lifetimeSeconds()))
        .put("lifetime_since", days.since().toString())
        .put(
            "days",
            JSONObject().apply {
                days.all().filter { it.apps.isNotEmpty() }.forEach { put("${it.date}", json(it)) }
            }
        )
        .toString(2)

    private fun goals() = data.settings.value.run { goals(apps.keys) }

    private fun json(day: DaySummary) = json(day.total)
        .put("hours", JSONArray(day.opensByHour))
        .put("apps", JSONObject(day.apps.mapValues { json(it.value) }))

    private fun json(tally: Tally) = JSONObject()
        .put("usage", tally.usageSeconds)
        .put("prompts", tally.opens)
        .put("resists", tally.stayedOut)
        .put("sessions", tally.sessions)
        .put("budget", tally.grantedMinutes)
        .put("blocks", tally.blocks)

    private companion object {
        const val NOTE = "usage: seconds on screen. prompts: pauses on opening. resists: times " +
            "not gone in. budget: minutes chosen. hours: pauses in each hour of the clock. " +
            "daily_goal_minutes: of the apps that have a goal. " +
            "Each day goes from 06:00 to 06:00."
    }
}
