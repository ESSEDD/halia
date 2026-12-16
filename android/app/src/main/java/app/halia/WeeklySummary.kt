package app.halia

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.halia.data.HaliaData
import app.halia.main.Tab
import app.halia.progress.WeekReader
import app.halia.progress.difference
import app.halia.progress.story
import app.halia.words.duration
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import javax.inject.Singleton

/** The week in a notification, if the user wants it: on Sundays at 20:00. */
@Singleton
class WeeklySummary @Inject constructor(
    @ApplicationContext private val context: Context,
    private val data: HaliaData,
    private val week: WeekReader,
    private val notifications: Notifications
) {

    private val isWanted: Boolean
        get() = data.settings.value.summaries && Perms.notificationsGranted(context)

    fun schedule() {
        val alarm = context.getSystemService(AlarmManager::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, WeeklySummaryReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarm.cancel(pending)
        if (!data.settings.value.onboardingDone || !isWanted) return
        val sunday =
            LocalDate.now().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(HOUR, 0)
        val next = if (sunday.isAfter(LocalDateTime.now())) sunday else sunday.plusWeeks(1)
        // Inexact and without waking the phone: it comes up when it is next in use
        alarm.setInexactRepeating(
            AlarmManager.RTC,
            next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            AlarmManager.INTERVAL_DAY * 7,
            pending
        )
    }

    fun post() {
        if (!isWanted) return
        val state = week.read()
        val res = context.resources
        val change = state.difference?.let(res::difference)?.replaceFirstChar { it.uppercase() }
        notifications.post(
            Notifications.Kind.WEEK,
            res.getString(R.string.week_notification, res.duration(state.minutes)),
            listOfNotNull(change?.let { "$it." }, res.story(state).ifEmpty { null })
                .joinToString(" ")
                .ifEmpty { res.getString(R.string.week_notification_open) },
            notifications.tab(Tab.PROGRESS)
        )
    }

    private companion object {
        const val REQUEST_CODE = 7070
        const val HOUR = 20
    }
}

@AndroidEntryPoint
class WeeklySummaryReceiver : BroadcastReceiver() {

    @Inject lateinit var data: HaliaData

    @Inject lateinit var summary: WeeklySummary

    override fun onReceive(context: Context, intent: Intent?) {
        whenLoaded(data) { summary.post() }
    }
}
