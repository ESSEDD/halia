package com.antiscroll.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Optional, silent end-of-day summary ("Notificaciones serenas").
 * Fires once a day at the start of the night window (or 22:30 when the night shield is off).
 */
object NightSummary {

    private const val CHANNEL_ID = "serene_summary"
    private const val NOTIFICATION_ID = 2230
    private const val REQUEST_CODE = 2230

    fun schedule(context: Context) {
        val prefs = PrefsManager(context)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = alarmIntent(context)
        alarm.cancel(pending)
        if (!prefs.sereneNotifications || !Perms.notificationsGranted(context)) return

        val minutes = if (prefs.nightModeEnabled) prefs.nightStartMinutes else 22 * 60 + 30
        var trigger = LocalDateTime.now().withHour(minutes / 60).withMinute(minutes % 60).withSecond(0).withNano(0)
        if (!trigger.isAfter(LocalDateTime.now())) trigger = trigger.plusDays(1)
        val triggerMs = trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        alarm.setInexactRepeating(AlarmManager.RTC, triggerMs, AlarmManager.INTERVAL_DAY, pending)
    }

    private fun alarmIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context, REQUEST_CODE, Intent(context, NightSummaryReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    fun post(context: Context) {
        val prefs = PrefsManager(context)
        if (!prefs.sereneNotifications || !Perms.notificationsGranted(context)) return
        val today = StatsManager(context).today()

        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Resumen sereno", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Un resumen suave al final del día, sin vibraciones ni sonidos."
                    enableVibration(false)
                    setSound(null, null)
                }
            )
        }

        val open = PendingIntent.getActivity(
            context, 0, Intent(context, NightRecapActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = "Tu día en calma — ${StatsManager.formatMinutes(today.usedMinutes)} de uso real"
        val body = "Hoy: ${today.resists} de ${today.prompts} aperturas evitadas y ${today.blocks} bloqueos de Reels o scroll." +
            if (prefs.nightModeEnabled) " Tu Escudo Nocturno velará por tu descanso." else ""

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_spa)
            .setColor(0xFF10B981.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .addAction(0, "Ver resumen nocturno", open)
            .setAutoCancel(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked meanwhile
        }
    }
}

class NightSummaryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        NightSummary.post(context)
    }
}
