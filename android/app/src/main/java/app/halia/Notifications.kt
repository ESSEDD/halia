package app.halia

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.halia.main.Tab
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Halia's notifications: without sound or vibration. */
class Notifications @Inject constructor(@ApplicationContext private val context: Context) {

    /**
     * @property id the channel's, stored by Android: do not change them.
     * @property notification one of each kind at a time.
     */
    enum class Kind(
        val id: String,
        val notification: Int,
        val title: Int,
        val text: Int,
        val importance: Int
    ) {
        STOPPED(
            "halia_guard",
            4040,
            R.string.channel_stopped,
            R.string.channel_stopped_text,
            NotificationManager.IMPORTANCE_DEFAULT
        ),
        DAY(
            "serene_summary",
            2230,
            R.string.channel_day,
            R.string.channel_day_text,
            NotificationManager.IMPORTANCE_LOW
        ),
        WEEK(
            "weekly_summary",
            7070,
            R.string.channel_week,
            R.string.channel_week_text,
            NotificationManager.IMPORTANCE_LOW
        )
    }

    /** @param action the name of a button that also opens [target]. */
    fun post(kind: Kind, title: String, text: String, target: Intent, action: String? = null) {
        if (!Perms.notificationsGranted(context)) return
        createChannel(kind)
        val open = PendingIntent.getActivity(
            context,
            kind.notification,
            target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, kind.id)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.accent))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setSilent(kind != Kind.STOPPED)
        if (action != null) notification.addAction(0, action, open)
        try {
            NotificationManagerCompat.from(context).notify(kind.notification, notification.build())
        } catch (_: SecurityException) {
            // The permission has just been taken away
        }
    }

    fun clear(kind: Kind) = NotificationManagerCompat.from(context).cancel(kind.notification)

    /** Halia opened on [tab]. */
    fun tab(tab: Tab): Intent =
        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, tab.ordinal)

    /** Also brings the name and the description up to date when it already exists. */
    private fun createChannel(kind: Kind) {
        val channel = NotificationChannel(kind.id, context.getString(kind.title), kind.importance)
        channel.description = context.getString(kind.text)
        channel.enableVibration(false)
        channel.setSound(null, null)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}
