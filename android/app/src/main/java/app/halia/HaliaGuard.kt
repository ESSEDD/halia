package app.halia

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import app.halia.data.HaliaData
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lets the user know when Halia's accessibility service stops running: turned off by the user,
 * stopped to save battery, or reset by an update.
 *  - At once: the service says so itself when Android lets it go.
 *  - In case it could not: one inexact alarm every 3 hours or so, which never wakes the phone. It
 *    also brings the widget up to date, so that it starts again after 06:00.
 */
@Singleton
class HaliaGuard @Inject constructor(
    @ApplicationContext private val context: Context,
    private val data: HaliaData,
    private val notifications: Notifications
) {

    fun schedule() {
        val alarm = context.getSystemService(AlarmManager::class.java)
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, HaliaGuardReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarm.cancel(pending)
        if (!data.settings.value.onboardingDone) return
        alarm.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + INTERVAL_MS,
            INTERVAL_MS,
            pending
        )
    }

    fun check() {
        if (!data.settings.value.onboardingDone) return
        if (Perms.isAccessibilityEnabled(context)) clear() else notifyDisabled()
    }

    fun notifyDisabled() {
        if (!data.settings.value.onboardingDone) return
        notifications.post(
            Notifications.Kind.STOPPED,
            context.getString(R.string.stopped_title),
            context.getString(R.string.stopped_notification),
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
            context.getString(R.string.stopped_action)
        )
    }

    fun clear() = notifications.clear(Notifications.Kind.STOPPED)

    private companion object {
        const val REQUEST_CODE = 4040
        const val INTERVAL_MS = 3 * 60 * 60 * 1000L
    }
}

@AndroidEntryPoint
class HaliaGuardReceiver : BroadcastReceiver() {

    @Inject lateinit var data: HaliaData

    @Inject lateinit var guard: HaliaGuard

    @Inject lateinit var widget: WidgetUpdater

    @Inject lateinit var weeklySummary: WeeklySummary

    override fun onReceive(context: Context, intent: Intent?) {
        whenLoaded(data) {
            guard.check()
            widget.updateAll()
            weeklySummary.schedule()
        }
    }
}
