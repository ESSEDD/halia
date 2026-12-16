package app.halia

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import app.halia.data.HaliaData
import app.halia.ui.BarChartView
import app.halia.ui.HaliaActivity
import app.halia.ui.MATCH
import app.halia.ui.Palette
import app.halia.ui.Ui
import app.halia.ui.W
import app.halia.ui.WRAP
import app.halia.ui.lp
import app.halia.ui.onTap
import app.halia.ui.rounded
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Real-data weekly recap: last 7 days vs the 7 before. Notified on Sundays at 20:00. */
@Singleton
class WeeklySummary @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: PrefsManager,
    private val stats: StatsManager
) {
    data class Week(
        val days: List<StatsManager.DayStats>,
        val used: Int, val prompts: Int, val resists: Int, val blocks: Int, val sessions: Int,
        val withinGoal: Int,
        /** Days of this week on which Halia was already measuring (≤ 7). */
        val measuredDays: Int
    )

    fun week(goal: Int, endingAt: LocalDate): Week {
        val days = stats.lastDays(7, endingAt)
        val first = stats.firstDate()
        val counted = days.filter { !it.date.isBefore(first) }
        return Week(
            days,
            days.sumOf { it.usedMinutes }, days.sumOf { it.prompts }, days.sumOf { it.resists },
            days.sumOf { it.blocks }, days.sumOf { it.sessions },
            counted.count { it.usedMinutes <= goal },
            counted.size
        )
    }

    fun schedule() {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            context, REQUEST_CODE, Intent(context, WeeklySummaryReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarm.cancel(pending)
        if (!prefs.onboardingCompleted || !prefs.sereneNotifications || !Perms.notificationsGranted(context)) return
        var next = LocalDate.now().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(20, 0)
        if (!next.isAfter(LocalDateTime.now())) next = next.plusWeeks(1)
        val ms = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Inexact, non-wakeup: shows up the next time the phone is in use around then
        alarm.setInexactRepeating(AlarmManager.RTC, ms, AlarmManager.INTERVAL_DAY * 7, pending)
    }

    fun post() {
        if (!prefs.sereneNotifications || !Perms.notificationsGranted(context)) return
        val goal = prefs.dailyGoalMinutes
        val now = week(goal, stats.currentDay())
        val prev = week(goal, stats.currentDay().minusDays(7))
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Resumen semanal", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Tu semana en datos reales, cada domingo."
                    enableVibration(false); setSound(null, null)
                }
            )
        }
        val delta = now.used - prev.used
        val trend = when {
            prev.used == 0 -> ""
            delta < 0 -> " · ${StatsManager.formatMinutes(-delta)} menos que la anterior"
            delta > 0 -> " · ${StatsManager.formatMinutes(delta)} más que la anterior"
            else -> ""
        }
        val open = PendingIntent.getActivity(
            context, 2, Intent(context, WeeklyRecapActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = "${now.resists} de ${now.prompts} aperturas evitadas · ${now.withinGoal} de ${now.measuredDays} días dentro de tu meta."
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_spa)
            .setColor(0xFF10B981.toInt())
            .setContentTitle("Tu semana: ${StatsManager.formatMinutes(now.used)} de uso real$trend")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setSilent(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
        } catch (_: SecurityException) {
        }
    }

    private companion object {
        const val CHANNEL_ID = "weekly_summary"
        const val NOTIFICATION_ID = 7070
        const val REQUEST_CODE = 7070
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

@AndroidEntryPoint
class WeeklyRecapActivity : HaliaActivity() {

    @Inject lateinit var summary: WeeklySummary

    override fun onReady(savedInstanceState: Bundle?) {
        super.onReady(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val ui = Ui(this)
        val goal = prefs.dailyGoalMinutes
        val today = stats.currentDay()
        val now = summary.week(goal, today)
        val prev = summary.week(goal, today.minusDays(7))

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Palette.SURFACE); isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
        }
        val c = ui.vbox()
        scroll.addView(c, FrameLayout.LayoutParams(MATCH, WRAP))
        setContentView(scroll)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(ui.dp(20), bars.top + ui.dp(10), ui.dp(20), bars.bottom + ui.dp(24)); insets
        }
        fun dp(v: Number) = ui.dp(v)

        c.addView(ui.hbox {
            addView(ui.iconCircle(R.drawable.ic_calendar_view_week, Palette.PRIMARY, Palette.CONTAINER, 40, 20))
            addView(ui.text("RESUMEN SEMANAL", 14f, Palette.ON_SURFACE, W.SEMIBOLD, letterSpacing = 0.06f).apply { lp(0, WRAP, 1f, start = dp(12)) })
            addView(ui.iconCircle(R.drawable.ic_close, Palette.ON_SURFACE, Palette.CONTAINER, 40, 20).apply { onTap { finish() }; contentDescription = "Cerrar" })
        }.apply { lp(bottom = dp(22)) })

        val from = now.days.first().date
        val fmt = { d: LocalDate -> "${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.SHORT, Locale("es", "ES")).replace(".", "")}" }
        c.addView(ui.pill("${fmt(from)} — ${fmt(today)}", Palette.PRIMARY, Palette.HIGH, iconRes = R.drawable.ic_check, sp = 11.5f))
        c.addView(ui.text("Tu semana en datos reales", 28f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(top = dp(14)) })
        c.addView(ui.body("Solo lo que Halia ha medido en tu móvil, comparado con los 7 días anteriores.").apply { lp(top = dp(6), bottom = dp(22)) })

        // Usage hero
        c.addView(ui.card(Palette.SURFACE_LOW, 32, 22) {
            addView(ui.text("USO REAL", 11.5f, Palette.PRIMARY, W.SEMIBOLD, letterSpacing = 0.06f))
            addView(ui.hbox(Gravity.BOTTOM) {
                addView(ui.text(StatsManager.formatMinutes(now.used), 40f, Palette.ON_SURFACE, W.BOLD, letterSpacing = -0.02f))
                if (prev.used > 0 && now.used != prev.used) {
                    val good = now.used < prev.used
                    addView(ui.pill(
                        (if (good) "−" else "+") + StatsManager.formatMinutes(kotlin.math.abs(now.used - prev.used)) + " vs. semana anterior",
                        if (good) Palette.PRIMARY else Palette.TERTIARY, Palette.HIGH, sp = 11f
                    ).apply { lp(WRAP, WRAP, start = dp(10), bottom = dp(8)) })
                }
            }.apply { lp(top = dp(8)) })
            addView(ui.small(
                "Media de ${StatsManager.formatMinutes(now.used / now.measuredDays.coerceAtLeast(1))} al día · meta de $goal min" +
                    if (now.measuredDays < 7) " · ${now.measuredDays} días medidos" else ""
            ).apply { lp(top = dp(4)) })
            addView(BarChartView(this@WeeklyRecapActivity).apply {
                bars = now.days.map {
                    val label = it.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale("es", "ES")).replace(".", "").replaceFirstChar { ch -> ch.uppercase() }
                    BarChartView.Bar(label, it.usedMinutes, it.budget, it.date == today)
                }
            }, LinearLayout.LayoutParams(MATCH, dp(140)).apply { topMargin = dp(18) })
            addView(ui.small("Verde: uso real · Marrón: tiempo concedido").apply { gravity = Gravity.CENTER; lp(top = dp(10)) })
        }.apply { lp(bottom = dp(16)) })

        // Comparison rows
        fun row(icon: Int, title: String, value: String, prevValue: String?, better: Boolean?) = ui.hbox {
            background = rounded(Palette.SURFACE_LOW, dp(20).toFloat())
            setPadding(dp(14), dp(14), dp(18), dp(14))
            addView(ui.iconCircle(icon, Palette.PRIMARY, Palette.HIGH, 38, 20))
            addView(ui.vbox {
                addView(ui.text(title, 15f, Palette.ON_SURFACE, W.SEMIBOLD))
                if (prevValue != null) addView(ui.small("Semana anterior: $prevValue").apply { lp(top = dp(2)) })
            }.apply { lp(0, WRAP, 1f, start = dp(14)) })
            addView(ui.text(value, 20f, when (better) { true -> Palette.PRIMARY; false -> Palette.TERTIARY; null -> Palette.ON_SURFACE }, W.SEMIBOLD))
        }.apply { lp(bottom = dp(10)) }

        val hasPrev = prev.days.any { !it.date.isBefore(stats.firstDate()) }
        c.addView(row(R.drawable.ic_pause_circle, "Aperturas evitadas", "${now.resists}/${now.prompts}",
            if (hasPrev) "${prev.resists}/${prev.prompts}" else null, null))
        c.addView(row(R.drawable.ic_local_fire_department_fill, "Días dentro de tu meta", "${now.withinGoal}/${now.measuredDays}",
            if (hasPrev) "${prev.withinGoal}/${prev.measuredDays}" else null, if (hasPrev) now.withinGoal >= prev.withinGoal else null))
        c.addView(row(R.drawable.ic_block, "Bloqueos de Reels y scroll", now.blocks.toString(),
            if (hasPrev) prev.blocks.toString() else null, null))
        c.addView(row(R.drawable.ic_timer, "Sesiones concedidas", now.sessions.toString(),
            if (hasPrev) prev.sessions.toString() else null, if (hasPrev) now.sessions <= prev.sessions else null))

        // Busiest window + top app (real counts)
        val hours = IntArray(24).also { h -> now.days.forEach { d -> for (i in 0 until 24) h[i] += d.hours[i] } }
        val peak = (0 until 24).maxByOrNull { hours[it] }
        val topApp = metas.maxByOrNull { m -> now.days.sumOf { it.appUsedMinutes(m.statsKey) } }
        val topMinutes = topApp?.let { m -> now.days.sumOf { it.appUsedMinutes(m.statsKey) } } ?: 0
        c.addView(ui.card(Palette.SURFACE_LOW, 28, 20) {
            addView(ui.headline("Lo más destacado", 17f).apply { lp(bottom = dp(12)) })
            addView(ui.small(
                if (peak != null && hours[peak] > 0) "Franja con más aperturas: ${"%02d".format(peak)}:00–${"%02d".format((peak + 1) % 24)}:00 (${hours[peak]} aperturas)."
                else "Esta semana no hubo aperturas interceptadas."
            ))
            if (topApp != null && topMinutes > 0) addView(ui.small("App con más uso: ${topApp.name} (${StatsManager.formatMinutes(topMinutes)}).").apply { lp(top = dp(6)) })
        }.apply { lp(top = dp(6), bottom = dp(20)) })

        c.addView(ui.primaryButton("Entrar a Tu Espacio", leading = R.drawable.ic_spa_fill) {
            startActivity(Intent(this, MainActivity::class.java)); finish()
        })
    }
}
