package app.halia

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews
import app.halia.data.HaliaData
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Home-screen widget: today's real usage vs the daily goal, openings avoided and blocks.
 * No periodic updates of its own: it refreshes when stats change (throttled) and on the
 * guard's non-wakeup tick.
 */
@AndroidEntryPoint
class HaliaWidget : AppWidgetProvider() {

    @Inject lateinit var data: HaliaData

    @Inject lateinit var updater: WidgetUpdater

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        whenLoaded(data) { updater.render(manager, ids) }
    }
}

/** Draws [HaliaWidget]. */
@Singleton
class WidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: PrefsManager,
    private val stats: StatsManager
) {

    @Volatile private var lastUpdateMs = 0L

    /** Called after stats change; at most one redraw every 30 s. */
    fun requestUpdate() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastUpdateMs < 30_000L) return
        updateAll()
    }

    fun updateAll() {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, HaliaWidget::class.java))
        if (ids.isEmpty()) return
        render(manager, ids)
    }

    fun render(manager: AppWidgetManager, ids: IntArray) {
        lastUpdateMs = SystemClock.elapsedRealtime()
        val today = stats.today()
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
            val status = if (active) margin(goal - used, compact) else "Protección en pausa"
            v.setTextViewText(R.id.w_status, status)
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

    /** How far today is from the daily goal. */
    private fun margin(left: Int, compact: Boolean): String = when {
        left < 0 && compact -> "+${-left}m sobre la meta"
        left < 0 -> "${-left} min por encima de tu meta"
        compact -> "${left}m de margen"
        else -> "$left min de margen"
    }
}
