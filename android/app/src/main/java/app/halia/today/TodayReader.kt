package app.halia.today

import android.content.Context
import app.halia.AppLooks
import app.halia.Days
import app.halia.Perms
import app.halia.data.HaliaData
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

/** The day so far, for the screen, the widget and the notification. */
class TodayReader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val data: HaliaData,
    private val days: Days,
    private val looks: AppLooks
) {

    fun read(): TodayState {
        val today = days.today()
        return TodayState.of(
            now = LocalDateTime.now(),
            today = today,
            looks = looks.withUsed(today.apps.keys),
            goals = data.settings.value.goals(looks.all().map { it.packageName }),
            stopped = if (Perms.isAccessibilityEnabled(context)) null else Stopped(since())
        )
    }

    private fun since(): LocalDateTime? = data.settings.value.stoppedAtMs?.let {
        LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault())
    }
}
