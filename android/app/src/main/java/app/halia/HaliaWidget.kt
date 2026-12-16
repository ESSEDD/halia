package app.halia

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews

/**
 * Home-screen widget: today's real usage vs the daily goal, openings avoided and blocks.
 * No periodic updates of its own: it refreshes when stats change (throttled) and on the
 * guard's non-wakeup tick.
 */
class HaliaWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        whenDataLoaded { render(context, manager, ids) }
    }

    companion object {
        @Volatile private var lastUpdateMs = 0L

        /** Called after stats change; at most one redraw every 30 s. */
        fun requestUpdate(context: Context) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastUpdateMs < 30_000L) return
            updateAll(context)
        }

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, HaliaWidget::class.java))
            if (ids.isEmpty()) return
            render(context, manager, ids)
        }

        private fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            lastUpdateMs = SystemClock.elapsedRealtime()
            val prefs = PrefsManager()
            val today = StatsManager(context).today()
            val goal = prefs.dailyGoalMinutes.coerceAtLeast(1)
            val used = today.usedMinutes
            val over = used > goal
            val active = Perms.isAccessibilityEnabled(context)

            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val accent = if (!active || over) 0xFFFFB95F.toInt() else 0xFF4EDEA3.toInt()
            fun fill(v: RemoteViews, compact: Boolean): RemoteViews {
                v.setTextViewText(R.id.w_used, StatsManager.formatMinutes(used))
                v.setTextViewText(R.id.w_goal, if (compact) "/ $goal min" else "de $goal min")
                v.setProgressBar(R.id.w_progress, 100, (used * 100 / goal).coerceIn(0, 100), false)
                v.setTextViewText(R.id.w_status,
                    when {
                        !active -> "Protección en pausa"
                        over -> if (compact) "+${used - goal}m sobre la meta" else "${used - goal} min por encima de tu meta"
                        else -> if (compact) "${goal - used}m de margen" else "${goal - used} min de margen"
                    })
                v.setTextColor(R.id.w_status, accent)
                if (!compact) {
                    v.setTextViewText(R.id.w_pill, when { !active -> "En pausa"; over -> "Meta superada"; else -> "En calma" })
                    v.setTextColor(R.id.w_pill, accent)
                    v.setTextViewText(R.id.w_resists, "${today.resists}/${today.prompts}")
                    v.setTextViewText(R.id.w_blocks, today.blocks.toString())
                }
                v.setOnClickPendingIntent(R.id.w_root, open)
                return v
            }
            ids.forEach { id ->
                val views = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    // Responsive: compact 2x2 or full 4x2 depending on the size the user picks
                    RemoteViews(mapOf(
                        android.util.SizeF(110f, 110f) to fill(RemoteViews(context.packageName, R.layout.widget_halia_small), true),
                        android.util.SizeF(240f, 110f) to fill(RemoteViews(context.packageName, R.layout.widget_halia), false)
                    ))
                } else fill(RemoteViews(context.packageName, R.layout.widget_halia), false)
                manager.updateAppWidget(id, views)
            }
        }
    }
}
