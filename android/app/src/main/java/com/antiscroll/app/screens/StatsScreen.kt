package com.antiscroll.app.screens

import android.content.Intent
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.antiscroll.app.AppTargets
import com.antiscroll.app.MainActivity
import com.antiscroll.app.R
import com.antiscroll.app.StatsManager
import com.antiscroll.app.ui.AppMeta
import com.antiscroll.app.ui.BarChartView
import com.antiscroll.app.ui.MATCH
import com.antiscroll.app.ui.Palette
import com.antiscroll.app.ui.W
import com.antiscroll.app.ui.WRAP
import com.antiscroll.app.ui.lp
import com.antiscroll.app.ui.rounded
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

class StatsScreen(act: MainActivity) : Screen(act) {

    private var period = 0 // 0 = 7 días, 1 = este mes, 2 = total

    private data class Totals(
        val used: Int, val granted: Int, val resists: Int, val blocks: Int, val sessions: Int, val prompts: Int
    )

    private fun totals(days: List<StatsManager.DayStats>) = Totals(
        days.sumOf { it.usedMinutes }, days.sumOf { it.budget }, days.sumOf { it.resists },
        days.sumOf { it.blocks }, days.sumOf { it.sessions }, days.sumOf { it.prompts }
    )

    override fun render(root: LinearLayout) {
        root.removeAllViews()
        root.screenTitle("100% On-Device · Cero nube", "Estadísticas", "Tu progreso hacia la atención consciente", "Sincronizado local")

        root.addView(ui.segmented(
            listOf("Últimos 7 días" to null, "Este mes" to null, "Total" to null), period, Palette.SURFACE_LOW, 99
        ) { idx ->
            period = idx
            act.refreshAll()
        }.apply { lp(bottom = dp(20)) })

        val days = when (period) {
            0 -> stats.lastDays(7)
            1 -> stats.monthToDate()
            else -> stats.allRecordedDays()
        }
        val previous = when (period) {
            0 -> stats.lastDays(7, LocalDate.now().minusDays(7))
            1 -> {
                val prevEnd = LocalDate.now().withDayOfMonth(1).minusDays(1)
                stats.lastDays(prevEnd.dayOfMonth, prevEnd)
            }
            else -> null
        }
        val t = totals(days)

        val dayCount = days.count { !it.date.isBefore(stats.firstDate()) }.coerceAtLeast(1)
        root.addView(usageCard(t, previous?.let { totals(it) }, dayCount).apply { lp(bottom = dp(20)) })
        root.addView(timeCard(days).apply { lp(bottom = dp(20)) })
        root.addView(ui.secondaryButton("Ver resumen semanal", R.drawable.ic_calendar_view_week, Palette.PRIMARY, Palette.SURFACE_LOW) {
            act.startActivity(android.content.Intent(act, com.antiscroll.app.WeeklyRecapActivity::class.java))
        }.apply { lp(bottom = dp(20)) })
        root.addView(rhythmCard().apply { lp(bottom = dp(20)) })
        root.addView(vulnerabilityCard(days).apply { lp(bottom = dp(20)) })
        root.addView(appsCard(days, previous).apply { lp(bottom = dp(20)) })
        root.addView(milestonesCard().apply { lp(bottom = dp(20)) })
        root.addView(privacyCard().apply { lp(bottom = dp(8)) })
    }

    private fun usageCard(t: Totals, prev: Totals?, dayCount: Int): View = ui.card(Palette.SURFACE_LOW, 32, 22) {
        addView(ui.hbox {
            addView(ui.iconCircle(R.drawable.ic_schedule, Palette.PRIMARY, Palette.HIGH, 30, 16))
            addView(ui.text("USO REAL EN TUS APPS", 12f, Palette.ON_SURFACE, W.MEDIUM, letterSpacing = 0.06f).apply { lp(0, WRAP, 1f, start = dp(10)) })
            addView(ui.pill("Medido", Palette.PRIMARY, Palette.HIGH, iconRes = R.drawable.ic_check, sp = 11f))
        })
        addView(ui.hbox(Gravity.BOTTOM) {
            addView(ui.text(StatsManager.formatMinutes(t.used), 40f, Palette.ON_SURFACE, W.BOLD, letterSpacing = -0.02f))
            if (prev != null && prev.used > 0) {
                val delta = t.used - prev.used
                if (delta != 0) {
                    // Less real usage than the previous period is the good direction
                    val good = delta < 0
                    addView(ui.icon(R.drawable.ic_trending_up, if (good) Palette.PRIMARY else Palette.TERTIARY, 16).apply {
                        lp(dp(16), dp(16), start = dp(8), bottom = dp(8))
                        if (good) rotationX = 180f
                    })
                    addView(ui.text((if (delta > 0) "+" else "−") + StatsManager.formatMinutes(kotlin.math.abs(delta)) + " vs. periodo anterior", 13f,
                        if (good) Palette.PRIMARY else Palette.TERTIARY, W.SEMIBOLD).apply { lp(WRAP, WRAP, start = dp(3), bottom = dp(8)) })
                }
            }
        }.apply { lp(top = dp(16)) })
        val avg = if (dayCount > 0) t.used / dayCount else 0
        addView(ui.small(
            if (t.used == 0 && t.prompts == 0) "Aún no hay datos medidos en este periodo."
            else "Media de ${StatsManager.formatMinutes(avg)} al día · ${t.sessions} sesiones concedidas (${StatsManager.formatMinutes(t.granted)} elegidos)"
        ).apply { lp(top = dp(6)) })
        addView(ui.text(
            "Tiempo contado en segundos mientras una app vigilada está en pantalla. Sin estimaciones.",
            11.5f, Palette.OUTLINE, lineSpacingSp = 3f
        ).apply { lp(top = dp(8)) })

        // Streak
        val goal = prefs.dailyGoalMinutes
        val streak = stats.getStreakDays(goal)
        addView(ui.hbox {
            background = rounded(Palette.CONTAINER, dp(20).toFloat())
            setPadding(dp(14), dp(14), dp(14), dp(14))
            addView(ui.iconCircle(R.drawable.ic_local_fire_department_fill, Palette.PRIMARY, Palette.HIGH, 36, 18))
            addView(ui.vbox {
                addView(ui.text("Racha consciente de $streak ${if (streak == 1) "día" else "días"}", 15f, Palette.ON_SURFACE, W.SEMIBOLD))
                addView(ui.small("Días seguidos con uso real por debajo de $goal min").apply { lp(top = dp(2)) })
            }.apply { lp(0, WRAP, 1f, start = dp(12), end = dp(8)) })
            addView(ui.hbox {
                for (i in 0 until 7) {
                    addView(View(act).apply {
                        background = rounded(if (i < streak) Palette.PRIMARY else Palette.HIGHEST, dp(4).toFloat())
                    }, LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginStart = dp(3) })
                }
            })
        }.apply { lp(top = dp(18)) })

        // Metrics
        val exitPct = if (t.prompts > 0) (t.resists * 100 / t.prompts).coerceAtMost(100) else null
        addView(ui.hbox(Gravity.TOP) {
            addView(metric(R.drawable.ic_touch_app, "${t.resists}/${t.prompts}", "Aperturas evitadas").apply { lp(0, WRAP, 1f, end = dp(4)) })
            addView(metric(R.drawable.ic_block, t.blocks.toString(), "Bloqueos de Reels y scroll").apply { lp(0, WRAP, 1f, start = dp(4), end = dp(4)) })
            addView(metric(R.drawable.ic_eco, exitPct?.let { "$it%" } ?: "—", "Salidas tras la pausa", Palette.TERTIARY).apply { lp(0, WRAP, 1f, start = dp(4)) })
        }.apply { lp(top = dp(14)) })
    }

    // -------------------------------------------------------------------------
    // Tiempo invertido: total + desglose por app (segundos medidos, sin estimar)
    // -------------------------------------------------------------------------

    private val customColors = intArrayOf(
        android.graphics.Color.parseColor("#B39DDB"), android.graphics.Color.parseColor("#80DEEA"),
        android.graphics.Color.parseColor("#FFE082"), android.graphics.Color.parseColor("#A5D6A7"),
        android.graphics.Color.parseColor("#EF9A9A")
    )

    private fun timeColor(meta: AppMeta, customIndex: Int): Int = when (meta.statsKey) {
        StatsManager.APP_IG -> Palette.PRIMARY
        StatsManager.APP_YT -> Palette.TERTIARY
        StatsManager.APP_TT -> Palette.TIKTOK
        StatsManager.APP_X -> Palette.ON_SURFACE
        StatsManager.APP_RD -> android.graphics.Color.parseColor("#8AB4F8")
        else -> customColors[customIndex % customColors.size]
    }

    private class TimeRow(val meta: AppMeta?, val label: String, val seconds: Int, val color: Int)

    private fun timeCard(days: List<StatsManager.DayStats>): View = ui.card(Palette.SURFACE_LOW, 32, 22) {
        val lifetime = period == 2
        val today = LocalDate.now()
        val life = if (lifetime) stats.lifetimeUsageSec() else null
        val since = if (lifetime) stats.lifetimeSince() else stats.firstDate()
        val dayCount = if (lifetime) (java.time.temporal.ChronoUnit.DAYS.between(since, today) + 1).toInt().coerceAtLeast(1)
            else days.count { !it.date.isBefore(stats.firstDate()) }.coerceAtLeast(1)

        val metas = AppMeta.ALL
        var customIdx = 0
        val rows = metas.map { m ->
            val sec = life?.get(m.statsKey) ?: days.sumOf { it.apps[m.statsKey]?.usageSec ?: 0 }
            TimeRow(m, m.name, sec, timeColor(m, if (m.isCustom) customIdx++ else 0))
        }.filter { it.seconds >= 30 || (it.meta?.isInstalled(act) == true) }.toMutableList()

        // Total = everything measured, including apps that were removed from Halia since
        val total = life?.values?.sum() ?: days.sumOf { it.usageSec }
        val removed = total - rows.sumOf { it.seconds }
        if (removed >= 30) rows.add(TimeRow(null, "Apps quitadas", removed, Palette.OUTLINE))
        rows.sortByDescending { it.seconds }

        val periodLabel = when (period) {
            0 -> "Últimos 7 días"
            1 -> "Este mes"
            else -> "Desde el " + since.dayOfMonth + " " + since.month.getDisplayName(TextStyle.SHORT, Locale("es", "ES")).replace(".", "") +
                (if (since.year != today.year) " ${since.year}" else "")
        }
        cardHeader(R.drawable.ic_hourglass_top, "Tiempo invertido", "$periodLabel · medido en pantalla", Palette.TERTIARY)

        addView(ui.hbox(Gravity.BOTTOM) {
            addView(ui.text(StatsManager.formatSeconds(total), 40f, Palette.ON_SURFACE, W.BOLD, letterSpacing = -0.02f))
            addView(ui.text(
                "en total · ${StatsManager.formatSeconds(total / dayCount)}/día",
                13f, Palette.ON_VARIANT, W.MEDIUM
            ).apply { lp(WRAP, WRAP, start = dp(10), bottom = dp(8)) })
        })

        if (total < 30) {
            addView(ui.small("Aún no hay tiempo medido en este periodo. Se cuenta solo mientras una app vigilada está en pantalla.").apply { lp(top = dp(8)) })
            return@card
        }

        // Stacked share bar
        val withTime = rows.filter { it.seconds >= 30 }
        addView(LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(Palette.HIGHEST, dp(6).toFloat())
            clipToOutline = true
            withTime.forEachIndexed { i, r ->
                addView(View(act).apply { setBackgroundColor(r.color) },
                    LinearLayout.LayoutParams(0, MATCH, r.seconds.toFloat()).apply { if (i < withTime.lastIndex) marginEnd = dp(2) })
            }
        }, LinearLayout.LayoutParams(MATCH, dp(12)).apply { topMargin = dp(16); bottomMargin = dp(8) })

        rows.forEach { r ->
            val pct = r.seconds * 100f / total
            addView(ui.hbox {
                setPadding(0, dp(10), 0, dp(10))
                if (r.meta != null) addView(ui.appIcon(r.meta, r.color, 36, 18, cornerDp = 12))
                else addView(ui.iconCircle(R.drawable.ic_apps, r.color, Palette.HIGH, 36, 18, cornerDp = 12))
                addView(ui.vbox {
                    addView(ui.hbox {
                        addView(View(act).apply { background = rounded(r.color, dp(4).toFloat()) },
                            LinearLayout.LayoutParams(dp(8), dp(8)).apply { marginEnd = dp(6) })
                        addView(ui.text(r.label, 15f, Palette.ON_SURFACE, W.SEMIBOLD, maxLines = 1))
                    })
                    addView(ui.small(
                        if (r.seconds < 30) "Sin uso en este periodo"
                        else "${if (pct >= 1f || pct == 0f) "${pct.toInt()}" else "<1"}% · ${StatsManager.formatSeconds(r.seconds / dayCount)}/día"
                    ).apply { lp(top = dp(2)) })
                }.apply { lp(0, WRAP, 1f, start = dp(12), end = dp(8)) })
                addView(ui.text(StatsManager.formatSeconds(r.seconds), 16f,
                    if (r.seconds < 30) Palette.OUTLINE else Palette.ON_SURFACE, W.BOLD))
                if (r.seconds < 30) alpha = 0.6f
            })
        }
        addView(ui.text(
            "Contado en segundos solo mientras la app está en pantalla. Sin estimaciones.",
            11.5f, Palette.OUTLINE, lineSpacingSp = 3f
        ).apply { lp(top = dp(8)) })
    }

    private fun metric(icon: Int, value: String, label: String, iconColor: Int = Palette.PRIMARY) = ui.vbox(Gravity.CENTER_HORIZONTAL) {
        background = rounded(Palette.CONTAINER, dp(20).toFloat())
        setPadding(dp(4), dp(14), dp(4), dp(14))
        addView(ui.icon(icon, iconColor, 20))
        addView(ui.text(value, 20f, Palette.ON_SURFACE, W.BOLD).apply { lp(WRAP, WRAP, top = dp(8)) })
        addView(ui.text(label, 11.5f, Palette.ON_VARIANT, W.MEDIUM, gravity = Gravity.CENTER).apply { lp(WRAP, WRAP, top = dp(4)) })
    }

    private fun rhythmCard(): View = ui.card(Palette.SURFACE_LOW, 32, 22) {
        addView(ui.hbox {
            addView(ui.vbox {
                addView(ui.headline("Ritmo diario", 18f))
                addView(ui.small("Uso real medido frente al tiempo que concediste").apply { lp(top = dp(2)) })
            }.apply { lp(0, WRAP, 1f) })
            addView(ui.iconCircle(R.drawable.ic_calendar_view_week, Palette.ON_SURFACE, Palette.HIGH, 36, 18))
        })
        val week = stats.lastDays(7)
        val today = LocalDate.now()
        addView(BarChartView(act).apply {
            bars = week.map {
                val label = it.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale("es", "ES"))
                    .replace(".", "").replaceFirstChar { c -> c.uppercase() }
                BarChartView.Bar(label, it.usedMinutes, it.budget, it.date == today)
            }
        }, LinearLayout.LayoutParams(MATCH, dp(150)).apply { topMargin = dp(20) })
        addView(ui.hbox(Gravity.CENTER) {
            addView(legendDot(Palette.PRIMARY_CONTAINER))
            addView(ui.text("Uso real", 12f, Palette.ON_VARIANT).apply { lp(WRAP, WRAP, start = dp(6), end = dp(18)) })
            addView(legendDot(android.graphics.Color.parseColor("#7A6142")))
            addView(ui.text("Tiempo concedido", 12f, Palette.ON_VARIANT).apply { lp(WRAP, WRAP, start = dp(6)) })
        }.apply { lp(top = dp(16)) })
    }

    private fun legendDot(color: Int) = View(act).apply {
        background = rounded(color, dp(5).toFloat())
        layoutParams = LinearLayout.LayoutParams(dp(10), dp(10))
    }

    private data class Window(val icon: Int, val title: String, val hours: List<Int>, val tip: String)

    private fun vulnerabilityCard(days: List<StatsManager.DayStats>): View = ui.card(Palette.SURFACE_LOW, 32, 22) {
        cardHeader(R.drawable.ic_psychology_alt, "Momentos de vulnerabilidad", "¿Cuándo surge el impulso automático?", Palette.TERTIARY)
        val hours = IntArray(24)
        days.forEach { d -> for (h in 0 until 24) hours[h] += d.hours[h] }
        val total = hours.sum()
        if (total == 0) {
            addView(ui.small("Aún estamos escuchando tu ritmo. Cuando Halia intercepte algunas aperturas verás aquí en qué franjas aparece el impulso."))
            return@card
        }
        val windows = listOf(
            Window(R.drawable.ic_bedtime, "22:00 – 02:00 · Antes de dormir", listOf(22, 23, 0, 1), "El Escudo Nocturno puede ampliar la pausa en esta franja."),
            Window(R.drawable.ic_wb_sunny, "14:00 – 17:00 · Sobremesa", listOf(14, 15, 16), "Asociado al bajón de energía. Una breve caminata ayuda."),
            Window(R.drawable.ic_wb_sunny, "07:00 – 10:00 · Al despertar", listOf(7, 8, 9), "Empieza el día sin feeds: deja el móvil lejos de la cama."),
            Window(R.drawable.ic_schedule, "18:00 – 22:00 · Tarde", listOf(18, 19, 20, 21), "Un buen momento para un plan sin pantalla.")
        )
        val ranked = windows.map { w -> w to w.hours.sumOf { hours[it] } }.sortedByDescending { it.second }.take(2)
        var shown = 0
        ranked.forEach { (w, count) ->
            if (count == 0) return@forEach
            val pct = count * 100 / total
            shown += count
            addView(ui.vbox {
                background = rounded(Palette.CONTAINER, dp(20).toFloat())
                setPadding(dp(16), dp(14), dp(16), dp(14))
                addView(ui.hbox(Gravity.TOP) {
                    addView(ui.icon(w.icon, Palette.TERTIARY, 18).apply { lp(dp(18), dp(18), top = dp(2)) })
                    addView(ui.text(w.title, 15f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(0, WRAP, 1f, start = dp(8), end = dp(8)) })
                    addView(ui.text("$pct% de\naperturas", 13f, Palette.TERTIARY, W.SEMIBOLD, gravity = Gravity.END))
                })
                addView(ui.progress(pct / 100f, 6, intArrayOf(Palette.TERTIARY)).apply { lp(MATCH, dp(6), top = dp(12)) })
                addView(ui.hbox(Gravity.TOP) {
                    addView(ui.icon(R.drawable.ic_lightbulb, Palette.PRIMARY, 14).apply { lp(dp(14), dp(14), top = dp(2)) })
                    addView(ui.small(w.tip).apply { lp(0, WRAP, 1f, start = dp(8)) })
                }.apply { lp(top = dp(12)) })
            }.apply { lp(bottom = dp(12)) })
        }
        val restPct = ((total - shown) * 100 / total)
        addView(ui.vbox {
            background = rounded(Palette.CONTAINER, dp(20).toFloat())
            setPadding(dp(16), dp(14), dp(16), dp(14))
            addView(ui.hbox {
                addView(ui.icon(R.drawable.ic_all_inclusive, Palette.ON_VARIANT, 18))
                addView(ui.text("Resto del día", 15f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(0, WRAP, 1f, start = dp(8)) })
                addView(ui.text("$restPct% repartido", 13f, Palette.ON_VARIANT, W.MEDIUM))
            })
            addView(ui.progress(restPct / 100f, 6, intArrayOf(Palette.OUTLINE)).apply { lp(MATCH, dp(6), top = dp(12)) })
        })
    }

    private fun appsCard(days: List<StatsManager.DayStats>, previous: List<StatsManager.DayStats>?): View = ui.card(Palette.SURFACE_LOW, 32, 22) {
        cardHeader(R.drawable.ic_shield_person, "Aplicaciones supervisadas", "Uso real, aperturas evitadas y bloqueos por app")
        val installed = AppMeta.ALL.filter { it.isInstalled(act) }
        if (installed.isEmpty()) {
            addView(ui.small("No hay apps supervisadas instaladas en este móvil."))
            return@card
        }
        val totalUsed = days.sumOf { it.usedMinutes }
        installed.forEach { meta ->
            val a = StatsManager.AppDay().apply {
                days.forEach { d ->
                    budget += d.appUsedMinutes(meta.statsKey)
                    d.apps[meta.statsKey]?.let { sessions += it.sessions; resists += it.resists; blocks += it.blocks; prompts += it.prompts }
                }
            }
            val prevBudget = previous?.sumOf { it.appUsedMinutes(meta.statsKey) }
            val change = if (prevBudget != null && prevBudget > 0) ((a.budget - prevBudget) * 100 / prevBudget) else null
            val share = if (totalUsed > 0) a.budget / totalUsed.toFloat() else 0f
            addView(ui.vbox {
                background = rounded(Palette.CONTAINER, dp(22).toFloat())
                setPadding(dp(16), dp(16), dp(16), dp(16))
                addView(ui.hbox {
                    addView(ui.appIcon(meta, meta.brandColor, 40, 20, cornerDp = 12))
                    addView(ui.vbox {
                        addView(ui.text(meta.name, 17f, Palette.ON_SURFACE, W.SEMIBOLD))
                        addView(ui.text("Uso real: ${StatsManager.formatMinutes(a.budget)}  ·  ${(share * 100).toInt()}% del total  ·  ${a.sessions} sesiones", 12.5f, Palette.ON_VARIANT).apply { lp(top = dp(2)) })
                    }.apply { lp(0, WRAP, 1f, start = dp(12)) })
                    if (change != null) addView(ui.pill(
                        (if (change > 0) "+" else "") + "$change%",
                        if (change <= 0) Palette.PRIMARY else Palette.TERTIARY, Palette.HIGH, sp = 11f
                    ))
                })
                addView(ui.progress(share, 5, intArrayOf(if (meta.brandColor == Palette.PRIMARY) Palette.PRIMARY else meta.brandColor)).apply { lp(MATCH, dp(5), top = dp(14)) })
                addView(ui.hbox {
                    addView(ui.icon(R.drawable.ic_pause_circle, Palette.PRIMARY, 16))
                    addView(ui.text("${a.resists} de ${a.prompts} aperturas evitadas", 12.5f, Palette.ON_SURFACE, W.MEDIUM).apply { lp(0, WRAP, 1f, start = dp(6)) })
                    addView(ui.icon(R.drawable.ic_block, Palette.PRIMARY, 16))
                    addView(ui.text(
                        if (meta.kind != AppMeta.Kind.SHORTS) "${a.blocks} scrolls frenados" else "${a.blocks} ${meta.blockedNoun.lowercase()} bloqueados",
                        12.5f, Palette.ON_SURFACE, W.MEDIUM
                    ).apply { lp(WRAP, WRAP, start = dp(6)) })
                }.apply { lp(top = dp(14)) })
            }.apply { lp(bottom = dp(12)) })
        }
    }

    private fun milestonesCard(): View = ui.card(Palette.SURFACE_LOW, 32, 22) {
        cardHeader(R.drawable.ic_check_circle_fill, "Hitos conscientes", "Reconocimientos serenos a tu constancia")
        val all = stats.allRecordedDays()
        val totalResists = all.sumOf { it.resists }
        val nightPrompts = { d: StatsManager.DayStats -> listOf(23, 0, 1, 2, 3, 4, 5).sumOf { d.hours[it] } }
        var calmNights = 0
        for (d in all.reversed()) { if (nightPrompts(d) == 0) calmNights++ else break }
        val streak = stats.getStreakDays(prefs.dailyGoalMinutes)
        val totalBlocks = all.sumOf { it.blocks }

        milestone(R.drawable.ic_self_improvement, "Pausa reflexiva maestra",
            "Elige salir de la app 15 veces en lugar de ceder al scroll infinito.",
            if (totalResists >= 15) "Completado" else "$totalResists / 15", totalResists >= 15)
        milestone(R.drawable.ic_bedtime, "Guardián del descanso",
            "Noches seguidas sin aperturas pasadas las 23:00. Tu mente agradece un sueño sin estimulación artificial.",
            "$calmNights ${if (calmNights == 1) "noche" else "noches"}", calmNights >= 3)
        milestone(R.drawable.ic_local_fire_department_fill, "Semana en equilibrio",
            "7 días seguidos dentro de tu límite diario.",
            if (streak >= 7) "Completado" else "$streak / 7", streak >= 7)
        milestone(R.drawable.ic_block, "Cortafuegos de bucle",
            "50 Reels o Shorts neutralizados antes de atraparte.",
            if (totalBlocks >= 50) "Completado" else "$totalBlocks / 50", totalBlocks >= 50)
    }

    private fun LinearLayout.milestone(icon: Int, title: String, body: String, status: String, done: Boolean) {
        addView(ui.hbox(Gravity.TOP) {
            background = rounded(Palette.CONTAINER, dp(20).toFloat())
            setPadding(dp(14), dp(14), dp(14), dp(14))
            addView(ui.iconCircle(icon, if (done) Palette.PRIMARY else Palette.OUTLINE, Palette.HIGH, 40, 20))
            addView(ui.vbox {
                addView(ui.hbox(Gravity.TOP) {
                    addView(ui.text(title, 15f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(0, WRAP, 1f, end = dp(8)) })
                    addView(ui.text(status, 12.5f, if (done) Palette.PRIMARY else Palette.ON_VARIANT, W.SEMIBOLD))
                })
                addView(ui.small(body).apply { lp(top = dp(4)) })
            }.apply { lp(0, WRAP, 1f, start = dp(12)) })
            if (!done) alpha = 0.8f
        }.apply { lp(bottom = dp(10)) })
    }

    private fun privacyCard(): View = ui.card(Palette.SURFACE_LOWEST, 32, 24, Palette.alpha(Palette.OUTLINE_VARIANT, 0.5f)) {
        gravity = Gravity.CENTER_HORIZONTAL
        addView(ui.iconCircle(R.drawable.ic_shield_fill, Palette.PRIMARY, Palette.HIGH, 52, 26).apply { lp(dp(52), dp(52), gravity = Gravity.CENTER_HORIZONTAL) })
        addView(ui.text("Tus datos nunca salen de este teléfono", 20f, Palette.ON_SURFACE, W.SEMIBOLD, gravity = Gravity.CENTER).apply { lp(top = dp(16)) })
        addView(ui.text("Halia no utiliza servidores ni analítica remota. Toda la información de uso reside en tu almacenamiento local.",
            13f, Palette.ON_VARIANT, gravity = Gravity.CENTER, lineSpacingSp = 4f).apply { lp(top = dp(8)) })
        addView(ui.secondaryButton("Exportar informe local (JSON)", R.drawable.ic_download, Palette.PRIMARY, Palette.HIGH) {
            exportJson()
        }.apply { lp(top = dp(18)) })
    }

    private fun exportJson() {
        val json = stats.exportJson(prefs)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, "Halia · informe local")
            putExtra(Intent.EXTRA_TEXT, json)
        }
        act.startActivity(Intent.createChooser(send, "Exportar informe local"))
    }
}
