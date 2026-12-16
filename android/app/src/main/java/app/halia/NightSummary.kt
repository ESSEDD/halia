package app.halia

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.halia.data.HaliaData
import app.halia.main.Tab
import app.halia.today.TodayReader
import app.halia.words.duration
import app.halia.words.equivalence
import app.halia.words.goalLine
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** The day in a notification, if the user wants it: when the night starts or at 22:30. */
@Singleton
class NightSummary @Inject constructor(
    @ApplicationContext private val context: Context,
    private val data: HaliaData,
    private val today: TodayReader,
    private val notifications: Notifications
) {

    private val isWanted: Boolean
        get() = data.settings.value.summaries && Perms.notificationsGranted(context)

    fun schedule() {
        val alarm = context.getSystemService(AlarmManager::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, NightSummaryReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarm.cancel(pending)
        if (!isWanted) return
        val night = data.settings.value.night
        val minutes = if (night.enabled) night.startMinutes else DEFAULT_MINUTES
        val now = LocalDateTime.now()
        val tonight = now.toLocalDate().atTime(minutes / 60, minutes % 60)
        val next = if (tonight.isAfter(now)) tonight else tonight.plusDays(1)
        alarm.setInexactRepeating(
            AlarmManager.RTC,
            next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            AlarmManager.INTERVAL_DAY,
            pending
        )
    }

    fun post() {
        if (!isWanted) return
        val day = today.read()
        val res = context.resources
        val stayedOut = day.day.flatten().count { !it.wentIn }
        val times = res.getQuantityString(R.plurals.today_times, stayedOut, stayedOut)
        val text = listOfNotNull(
            res.goalLine(day).takeIf { day.apps.any { it.over > 0 } },
            res.equivalence(day.minutes)?.let { res.getString(R.string.day_notification_like, it) },
            res.getString(R.string.day_notification_stayed_out, times).takeIf { stayedOut > 0 }
        ).joinToString(" ")
        notifications.post(
            Notifications.Kind.DAY,
            res.getString(R.string.day_notification, res.duration(day.minutes)),
            text,
            notifications.tab(Tab.TODAY)
        )
    }

    private companion object {
        const val REQUEST_CODE = 2230
        const val DEFAULT_MINUTES = 22 * 60 + 30
    }
}

@AndroidEntryPoint
class NightSummaryReceiver : BroadcastReceiver() {

    @Inject lateinit var data: HaliaData

    @Inject lateinit var summary: NightSummary

    override fun onReceive(context: Context, intent: Intent?) {
        whenLoaded(data) { summary.post() }
    }
}
