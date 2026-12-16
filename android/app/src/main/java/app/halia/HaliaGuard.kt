package app.halia

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/**
 * Lets the user know when Halia's accessibility service stops running (disabled by the user,
 * killed by an aggressive battery saver, reset after an update…).
 *  - Immediate: the service posts the alert from onUnbind / onDestroy.
 *  - Fallback: one inexact, non-wakeup alarm every ~3 h re-checks the state. The same tick
 *    refreshes the home-screen widget (e.g. so it resets after 06:00).
 */
object HaliaGuard {

    private const val CHANNEL_ID = "halia_guard"
    private const val NOTIFICATION_ID = 4040
    private const val REQUEST_CODE = 4040
    private const val INTERVAL_MS = 3 * 60 * 60 * 1000L

    fun schedule(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = tickIntent(context)
        alarm.cancel(pending)
        if (!PrefsManager().onboardingCompleted) return
        // ELAPSED_REALTIME (no _WAKEUP): never wakes the phone, fires when it's next awake
        alarm.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME,
            SystemClock.elapsedRealtime() + INTERVAL_MS,
            INTERVAL_MS,
            pending
        )
    }

    private fun tickIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, REQUEST_CODE, Intent(context, HaliaGuardReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    fun check(context: Context) {
        if (!PrefsManager().onboardingCompleted) return
        if (Perms.isAccessibilityEnabled(context)) clear(context) else notifyDisabled(context)
    }

    fun notifyDisabled(context: Context) {
        if (!PrefsManager().onboardingCompleted || !Perms.notificationsGranted(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Estado de la protección", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Te avisa si Halia deja de funcionar."
                    enableVibration(false)
                    setSound(null, null)
                }
            )
        }
        val open = PendingIntent.getActivity(
            context, 1,
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = "El servicio de accesibilidad está desactivado, así que la pausa y el escudo no funcionan. Actívalo de nuevo cuando quieras."
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_spa)
            .setColor(0xFFFFB95F.toInt())
            .setContentTitle("Halia está en pausa")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .addAction(0, "Reactivar protección", open)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Notification permission revoked
        }
    }

    fun clear(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}

class HaliaGuardReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        whenDataLoaded {
            HaliaGuard.check(context)
            HaliaWidget.updateAll(context)
            WeeklySummary.schedule(context)
        }
    }
}
