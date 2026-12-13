package com.antiscroll.app.screens

import android.content.Intent
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.antiscroll.app.AppTargets
import com.antiscroll.app.MainActivity
import com.antiscroll.app.Perms
import com.antiscroll.app.R
import com.antiscroll.app.StatsManager
import com.antiscroll.app.TimePromptActivity
import com.antiscroll.app.ui.AppMeta
import com.antiscroll.app.ui.MATCH
import com.antiscroll.app.ui.Palette
import com.antiscroll.app.ui.W
import com.antiscroll.app.ui.WRAP
import com.antiscroll.app.ui.lp
import com.antiscroll.app.ui.onTap
import com.antiscroll.app.ui.ripple
import com.antiscroll.app.ui.rounded
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.time.LocalTime

class HomeScreen(act: MainActivity) : Screen(act) {

    private val sessionLabels = mutableMapOf<String, TextView>()

    override fun render(root: LinearLayout) {
        root.removeAllViews()
        sessionLabels.clear()

        val ready = Perms.allCoreGranted(act)
        val today = stats.today()
        val goal = prefs.dailyGoalMinutes.coerceAtLeast(1)

        // --- Greeting -------------------------------------------------------
        root.addView(ui.hbox {
            addView(
                if (ready) ui.pill("Escudo silencioso activo", Palette.PRIMARY, Palette.HIGH, dotColor = Palette.PRIMARY, caps = true)
                else ui.pill("Faltan permisos", Palette.TERTIARY, Palette.HIGH, dotColor = Palette.TERTIARY, caps = true)
            )
            addView(View(act).apply { lp(0, 1, 1f) })
            addView(ui.icon(R.drawable.ic_cloud_off, Palette.PRIMARY, 14).apply { lp(dp(14), dp(14), end = dp(4)) })
            addView(ui.text("Local", 12f, Palette.ON_VARIANT, W.MEDIUM))
        }.apply { lp(top = dp(6)) })

        val hour = LocalTime.now().hour
        val greeting = when (hour) {
            in 6..12 -> "Buenos días"
            in 13..20 -> "Buenas tardes"
            else -> "Buenas noches"
        }
        val name = prefs.userName
        root.addView(ui.text(if (name.isNotBlank()) "$greeting, $name" else greeting, 32f, Palette.ON_SURFACE, W.SEMIBOLD)
            .apply { lp(top = dp(14)) })
        root.addView(ui.hbox {
            addView(ui.text(if (ready) "Protección activa" else "Protección en pausa", 14f, Palette.ON_VARIANT))
            addView(View(act).apply { background = rounded(Palette.OUTLINE_VARIANT, dp(2).toFloat()) },
                LinearLayout.LayoutParams(dp(4), dp(4)).apply { marginStart = dp(8); marginEnd = dp(8) })
            addView(ui.text(if (ready) "Mente despejada" else "Activa los permisos", 14f, if (ready) Palette.PRIMARY else Palette.TERTIARY, W.MEDIUM))
        }.apply { lp(top = dp(6), bottom = dp(24)) })

        // --- Active focus window -----------------------------------------------
        com.antiscroll.app.FocusStore.activeAny(act)?.let { f ->
            root.addView(ui.hbox {
                background = rounded(Palette.alpha(Palette.TERTIARY, 0.12f), dp(20).toFloat(), Palette.alpha(Palette.TERTIARY, 0.35f), dp(1))
                setPadding(dp(14), dp(12), dp(14), dp(12))
                addView(ui.icon(com.antiscroll.app.FocusSchedule.ICONS.getOrElse(f.icon) { R.drawable.ic_work }, Palette.TERTIARY, 20))
                addView(ui.vbox {
                    addView(ui.text("Foco activo · ${f.name}", 14.5f, Palette.ON_SURFACE, W.SEMIBOLD))
                    addView(ui.small((if (f.block) "Bloqueo total" else "Pausa larga") + " hasta las ${com.antiscroll.app.FocusSchedule.fmt(f.end)}").apply { lp(top = dp(2)) })
                }.apply { lp(0, WRAP, 1f, start = dp(12)) })
                addView(ui.icon(R.drawable.ic_chevron_right, Palette.ON_VARIANT, 18))
                onTap { act.startActivity(Intent(act, com.antiscroll.app.FocusSchedulesActivity::class.java)) }
            }.apply { lp(bottom = dp(16)) })
        }

        // --- Hero card ------------------------------------------------------
        root.addView(heroCard(today, goal).apply { lp(bottom = dp(16)) })

        // --- Permissions ----------------------------------------------------
        root.addView(permissionBlock(ready).apply { lp(bottom = dp(28)) })

        // --- Supervised apps -------------------------------------------------
        val activeCount = AppMeta.ALL.count { it.isInstalled(act) && prefs.isAppProtected(it.packageName) }
        root.addView(ui.hbox {
            addView(ui.headline("Aplicaciones vigiladas", 19f))
            addView(ui.pill("$activeCount activas", Palette.PRIMARY, Palette.alpha(Palette.PRIMARY, 0.10f), sp = 11f).apply {
                lp(WRAP, WRAP, start = dp(10))
            })
            addView(View(act).apply { lp(0, 1, 1f) })
            addView(ui.hbox {
                addView(ui.text("Gestionar", 14f, Palette.PRIMARY, W.SEMIBOLD))
                addView(ui.icon(R.drawable.ic_chevron_right, Palette.PRIMARY, 18))
                onTap { act.selectTab(MainActivity.TAB_PROTECTION) }
            })
        }.apply { lp(bottom = dp(16)) })

        AppMeta.ALL.sortedByDescending { it.isInstalled(act) }.forEach { meta ->
            root.addView(appCard(meta, today).apply { lp(bottom = dp(16)) })
        }

        // --- Quick settings ---------------------------------------------------
        root.addView(ui.label("Ajustes rápidos", Palette.ON_VARIANT).apply { lp(top = dp(12), bottom = dp(14)) })
        root.addView(ui.hbox(Gravity.TOP) {
            addView(quickTile(
                R.drawable.ic_timer, Palette.PRIMARY, "Límite diario", "${prefs.dailyGoalMinutes} min seleccionados", false
            ) { pickDailyGoal() }.apply { lp(0, WRAP, 1f, end = dp(6)) })
            val night = prefs.nightModeEnabled
            addView(quickTile(
                R.drawable.ic_dark_mode, Palette.TERTIARY, "Modo Noche",
                if (night) "${fmt(prefs.nightStartMinutes)} - ${fmt(prefs.nightEndMinutes)} (Auto)" else "Desactivado · tocar para activar",
                night
            ) {
                prefs.nightModeEnabled = !prefs.nightModeEnabled
                Toast.makeText(act, if (prefs.nightModeEnabled) "Escudo Nocturno activado" else "Escudo Nocturno desactivado", Toast.LENGTH_SHORT).show()
                act.refreshAll()
            }.apply { lp(0, WRAP, 1f, start = dp(6)) })
        }.apply { lp(bottom = dp(16)) })

        root.addView(ui.secondaryButton("Ver tu día en calma", R.drawable.ic_bedtime, Palette.PRIMARY, Palette.SURFACE_LOW) {
            act.startActivity(Intent(act, com.antiscroll.app.NightRecapActivity::class.java))
        }.apply { lp(bottom = dp(16)) })

        // --- Calm moment ------------------------------------------------------
        root.addView(calmCard().apply { lp(bottom = dp(28)) })

        // --- Footer -----------------------------------------------------------
        root.addView(ui.vbox(Gravity.CENTER_HORIZONTAL) {
            addView(ui.hbox(Gravity.CENTER) {
                addView(ui.icon(R.drawable.ic_shield_fill, Palette.PRIMARY, 16).apply { lp(dp(16), dp(16), end = dp(6)) })
                addView(ui.text("Arquitectura 100% Fuera de Línea", 13f, Palette.ON_VARIANT, W.MEDIUM))
            })
            addView(ui.text(
                "Halia carece de permisos de red. Tus patrones de uso jamás se transmiten fuera de tu teléfono.",
                12.5f, Palette.OUTLINE, gravity = Gravity.CENTER, lineSpacingSp = 4f
            ).apply { lp(top = dp(8)) })
        }.apply { lp(bottom = dp(8)) })
    }

    override fun onTick() {
        sessionLabels.forEach { (pkg, tv) -> tv.text = statusLine(AppMeta.ALL.firstOrNull { it.packageName == pkg } ?: return@forEach) ; tv.setTextColor(statusColor(pkg)) }
    }

    // -------------------------------------------------------------------------

    private fun heroCard(today: StatsManager.DayStats, goal: Int): View {
        val used = today.usedMinutes
        val card = FrameLayout(act).apply {
            background = rounded(Palette.SURFACE_LOW, dp(36).toFloat())
            clipToOutline = true
        }
        // ambient glow
        card.addView(com.antiscroll.app.ui.OrbView(act).apply { alpha = 0.55f },
            FrameLayout.LayoutParams(dp(240), dp(240), Gravity.TOP or Gravity.END).apply { topMargin = -dp(90); marginEnd = -dp(90) })

        val content = ui.vbox {
            setPadding(dp(24), dp(24), dp(24), dp(24))
            addView(ui.hbox(Gravity.TOP) {
                addView(ui.vbox {
                    addView(ui.label("Uso real de hoy"))
                    addView(ui.text(StatsManager.formatMinutes(used), 44f, Palette.ON_SURFACE, W.BOLD, letterSpacing = -0.02f).apply { lp(top = dp(8)) })
                    addView(ui.small("Medido en segundos mientras tus apps vigiladas están en pantalla").apply { lp(top = dp(6)) })
                }.apply { lp(0, WRAP, 1f) })
                addView(ui.iconCircle(R.drawable.ic_spa_fill, Palette.PRIMARY, Palette.HIGH, 44, 22))
            })

            // Goal progress
            addView(ui.hbox {
                addView(ui.text("Meta: $goal min máx. en feeds", 12.5f, Palette.ON_VARIANT, W.MEDIUM).apply { lp(0, WRAP, 1f) })
                addView(ui.text("$used / $goal min", 12.5f, Palette.ON_SURFACE, W.BOLD))
            }.apply { lp(top = dp(22), bottom = dp(8)) })
            val over = used > goal
            addView(ui.progress(
                used / goal.toFloat(), 6,
                if (over) intArrayOf(Palette.TERTIARY, Palette.ERROR) else intArrayOf(Palette.PRIMARY, Palette.SECONDARY, Palette.TERTIARY)
            ))
            addView(ui.hbox {
                addView(ui.text(
                    today.exitRate?.let { "Saliste en el $it% de las pausas" } ?: "Aún sin pausas hoy",
                    11.5f, Palette.ON_VARIANT, W.MEDIUM
                ).apply { lp(0, WRAP, 1f) })
                addView(ui.text(
                    if (over) "${used - goal} min por encima" else "${goal - used} min de margen",
                    11.5f, if (over) Palette.ERROR else Palette.TERTIARY, W.MEDIUM
                ))
            }.apply { lp(top = dp(8)) })

            // Metrics
            addView(ui.hbox(Gravity.TOP) {
                addView(metric(R.drawable.ic_pause_circle, "${today.resists}/${today.prompts}", "Aperturas evitadas").apply { lp(0, WRAP, 1f, end = dp(4)) })
                addView(metric(R.drawable.ic_block, today.blocks.toString(), "Bloqueos de Reels y scroll").apply { lp(0, WRAP, 1f, start = dp(4), end = dp(4)) })
                addView(metric(R.drawable.ic_eco_fill, "${stats.getStreakDays(goal)} d", "Días dentro de tu meta").apply { lp(0, WRAP, 1f, start = dp(4)) })
            }.apply { lp(top = dp(20)) })
        }
        card.addView(content, FrameLayout.LayoutParams(MATCH, WRAP))
        return card
    }

    private fun metric(icon: Int, value: String, label: String) = ui.vbox(Gravity.CENTER_HORIZONTAL) {
        background = rounded(Palette.CONTAINER, dp(16).toFloat())
        setPadding(dp(4), dp(12), dp(4), dp(12))
        minimumHeight = dp(86)
        addView(ui.hbox(Gravity.CENTER) {
            addView(ui.icon(icon, Palette.PRIMARY, 16).apply { lp(dp(16), dp(16), end = dp(5)) })
            addView(ui.text(value, 19f, Palette.ON_SURFACE, W.SEMIBOLD))
        })
        addView(ui.text(label, 11.5f, Palette.ON_VARIANT, W.MEDIUM, gravity = Gravity.CENTER, lineSpacingSp = 2f).apply { lp(top = dp(6)) })
    }

    private fun permissionBlock(ready: Boolean): View {
        if (ready) {
            return ui.hbox {
                background = rounded(Palette.CONTAINER, dp(16).toFloat())
                setPadding(dp(10), dp(10), dp(14), dp(10))
                addView(ui.iconCircle(R.drawable.ic_verified_user_fill, Palette.PRIMARY, Palette.HIGH, 34, 18))
                addView(ui.vbox {
                    addView(ui.text("Accesibilidad y Superposición activas", 12.5f, Palette.ON_SURFACE, W.SEMIBOLD, maxLines = 1))
                    addView(ui.text("100% procesado en el chip · Cero telemetría", 12f, Palette.ON_VARIANT, maxLines = 1).apply { lp(top = dp(2)) })
                }.apply { lp(0, WRAP, 1f, start = dp(10)) })
                addView(ui.icon(R.drawable.ic_lock, Palette.OUTLINE, 16))
            }
        }
        val acc = Perms.isAccessibilityEnabled(act)
        val ovl = Perms.canDrawOverlays(act)
        return ui.card(Palette.SURFACE_LOW, 28, 20, Palette.alpha(Palette.TERTIARY, 0.35f)) {
            addView(ui.hbox {
                addView(ui.iconCircle(R.drawable.ic_shield, Palette.TERTIARY, Palette.HIGH, 40, 20))
                addView(ui.vbox {
                    addView(ui.headline("Activa tu escudo", 17f))
                    addView(ui.small("Halia necesita 2 permisos para poder acompañarte.").apply { lp(top = dp(2)) })
                }.apply { lp(0, WRAP, 1f, start = dp(12)) })
            }.apply { lp(bottom = dp(14)) })
            addView(permRow("Servicio de Accesibilidad", acc) { Perms.openAccessibilitySettings(act) })
            addView(permRow("Superposición sobre otras apps", ovl) { Perms.openOverlaySettings(act) }.apply { lp(top = dp(8)) })
        }
    }

    private fun permRow(title: String, granted: Boolean, open: () -> Unit) = ui.hbox {
        background = rounded(Palette.CONTAINER, dp(16).toFloat())
        setPadding(dp(14), dp(10), dp(10), dp(10))
        addView(ui.icon(if (granted) R.drawable.ic_check_circle_fill else R.drawable.ic_radio_button_unchecked,
            if (granted) Palette.PRIMARY else Palette.OUTLINE, 20))
        addView(ui.text(title, 14f, Palette.ON_SURFACE, W.MEDIUM).apply { lp(0, WRAP, 1f, start = dp(10)) })
        if (granted) addView(ui.text("Concedido", 12f, Palette.PRIMARY, W.SEMIBOLD))
        else addView(ui.secondaryButton("Activar", null, Palette.ON_PRIMARY, Palette.PRIMARY_CONTAINER) { open() }.apply {
            minimumHeight = dp(36); setPadding(dp(16), dp(7), dp(16), dp(7))
        })
    }

    private fun statusLine(meta: AppMeta): String {
        if (!meta.isInstalled(act)) return "No instalada en este móvil"
        val pkg = meta.packageName
        if (!prefs.isAppProtected(pkg)) return "Protección en pausa"
        val remaining = prefs.getRemainingSeconds(pkg)
        if (prefs.isOpenSession(pkg) && prefs.isTimePromptEnabled(pkg)) return "Sesión abierta · sin temporizador"
        if (remaining > 0 && prefs.isTimePromptEnabled(pkg)) {
            return String.format("Sesión activa · quedan %dm %02ds", remaining / 60, remaining % 60)
        }
        val parts = mutableListOf<String>()
        if (prefs.isTimePromptEnabled(pkg)) parts.add("Pausa ${prefs.pauseSeconds}s")
        if (prefs.isTimePromptEnabled(pkg) && !prefs.isSessionTimerEnabled(pkg)) parts.add("Sin temporizador")
        if (AppTargets.isTikTok(pkg)) {
            when {
                prefs.blockTikTokScroll -> parts.add("Modo estricto")
                prefs.isTimePromptEnabled(pkg) && prefs.tiktokVideoQuota > 0 -> parts.add("Cupo ${prefs.tiktokVideoQuota} vídeos")
            }
        } else if (AppTargets.isTextFeed(pkg)) {
            // Pause + timer only
        } else if (prefs.isShortFormBlockingEnabled(pkg)) parts.add("${meta.shortForm} bloqueados")
        return "Sesión en reposo · " + parts.joinToString(" · ")
    }

    private fun statusColor(pkg: String): Int =
        if (prefs.getRemainingSeconds(pkg) > 0 && prefs.isTimePromptEnabled(pkg) && prefs.isAppProtected(pkg)) Palette.PRIMARY
        else Palette.ON_VARIANT

    private fun appCard(meta: AppMeta, today: StatsManager.DayStats): View {
        val installed = meta.isInstalled(act)
        val protectedNow = installed && prefs.isAppProtected(meta.packageName)
        val appDay = today.apps[meta.statsKey] ?: StatsManager.AppDay()
        return ui.card(Palette.SURFACE_LOW, 32, 20) {
            if (!installed) alpha = 0.5f
            addView(ui.hbox {
                addView(ui.appIcon(meta, Palette.PRIMARY, 50, 24, cornerDp = 18))
                addView(ui.vbox {
                    addView(ui.hbox {
                        addView(ui.text(meta.name, 19f, Palette.ON_SURFACE, W.SEMIBOLD))
                        if (protectedNow) addView(View(act).apply { background = rounded(Palette.PRIMARY, dp(4).toFloat()) },
                            LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginStart = dp(8) })
                    })
                    val status = ui.text(statusLine(meta), 13f, statusColor(meta.packageName), maxLines = 1).apply { lp(top = dp(3)) }
                    sessionLabels[meta.packageName] = status
                    addView(status)
                }.apply { lp(0, WRAP, 1f, start = dp(14), end = dp(8)) })
                addView(ui.switch(protectedNow, installed) { on ->
                    if (on) {
                        prefs.setAppProtected(meta.packageName, true)
                        act.refreshAll()
                    } else {
                        act.guardDisable("la protección de ${meta.name}") {
                            prefs.setAppProtected(meta.packageName, false)
                            prefs.clearSession(meta.packageName)
                        }
                    }
                })
            })
            if (installed) {
                addView(ui.hbox {
                    background = rounded(Palette.CONTAINER, dp(16).toFloat())
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    addView(ui.icon(R.drawable.ic_schedule, Palette.TERTIARY, 16).apply { lp(dp(16), dp(16), end = dp(6)) })
                    addView(ui.text("Hoy: ", 13f, Palette.ON_VARIANT))
                    addView(ui.text("${today.appUsedMinutes(meta.statsKey)} min", 13f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(0, WRAP, 1f) })
                    val isTikTok = AppTargets.isTikTok(meta.packageName)
                    addView(ui.icon(R.drawable.ic_do_not_disturb_on, Palette.PRIMARY, 16).apply { lp(dp(16), dp(16), end = dp(5)) })
                    if (meta.isCustom) {
                        // No scroll brake here: the real figure is openings avoided after the pause
                        addView(ui.text("${appDay.resists}/${appDay.prompts}", 13f, Palette.PRIMARY, W.SEMIBOLD))
                        addView(ui.text(" evitadas", 13f, Palette.ON_VARIANT))
                    } else {
                        addView(ui.text("${appDay.blocks} ${meta.shortForm}", 13f, Palette.PRIMARY, W.SEMIBOLD))
                        addView(ui.text(if (isTikTok || meta.kind == AppMeta.Kind.TEXT_FEED) " frenados" else " interceptados", 13f, Palette.ON_VARIANT))
                    }
                }.apply { lp(top = dp(16)) })
                addView(ui.secondaryButton(
                    when {
                        meta.packageName == AppTargets.YOUTUBE -> "Ajustar filtros de reproducción"
                        AppTargets.isTikTok(meta.packageName) -> "Ajustar fricción TikTok"
                        else -> "Ajustar protección de ${meta.name}"
                    },
                    R.drawable.ic_tune, Palette.PRIMARY, Palette.CONTAINER
                ) { act.selectTab(MainActivity.TAB_PROTECTION) }.apply { lp(top = dp(12)) })
            } else {
                addView(ui.small("Instálala para poder protegerla. Halia la detectará automáticamente.").apply { lp(top = dp(12)) })
            }
        }
    }

    private fun quickTile(icon: Int, iconColor: Int, title: String, subtitle: String, dot: Boolean, onClick: () -> Unit) =
        ui.vbox {
            ripple(rounded(Palette.SURFACE_LOW, dp(28).toFloat()), dp(28).toFloat())
            setPadding(dp(18), dp(18), dp(18), dp(18))
            minimumHeight = dp(118)
            addView(ui.hbox {
                addView(ui.iconCircle(icon, iconColor, Palette.HIGH, 36, 18))
                addView(View(act).apply { lp(0, 1, 1f) })
                if (dot) addView(View(act).apply { background = rounded(Palette.TERTIARY, dp(4).toFloat()) },
                    LinearLayout.LayoutParams(dp(8), dp(8)))
            })
            addView(ui.text(title, 15f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(top = dp(16)) })
            addView(ui.small(subtitle).apply { lp(top = dp(3)) })
            onTap { onClick() }
        }

    private fun calmCard(): View = ui.hbox {
        background = rounded(Palette.SURFACE_LOW, dp(32).toFloat())
        setPadding(dp(22), dp(22), dp(16), dp(22))
        addView(ui.vbox {
            addView(ui.label("Momento de calma"))
            addView(ui.headline("¿Sientes el impulso?", 19f).apply { lp(top = dp(6)) })
            addView(ui.small("Haz una inhalación profunda de 4 segundos antes de volver a desbloquear.").apply { lp(top = dp(6)) })
        }.apply { lp(0, WRAP, 1f, end = dp(12)) })
        val orb = FrameLayout(act).apply {
            addView(com.antiscroll.app.ui.OrbView(act).apply { startBreathing(4000L) }, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(ui.icon(R.drawable.ic_air, Palette.PRIMARY, 28).apply {
                layoutParams = FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER)
            })
        }
        addView(orb, LinearLayout.LayoutParams(dp(104), dp(104)))
        onTap {
            act.startActivity(Intent(act, TimePromptActivity::class.java).putExtra(TimePromptActivity.EXTRA_PRACTICE, true))
        }
    }

    private fun pickDailyGoal() {
        val values = intArrayOf(15, 30, 45, 60, 90)
        val labels = values.map { "$it minutos al día" }.toTypedArray()
        val current = values.indexOf(prefs.dailyGoalMinutes).coerceAtLeast(0)
        MaterialAlertDialogBuilder(act)
            .setTitle("Límite diario en feeds")
            .setSingleChoiceItems(labels, current) { dialog, which ->
                prefs.dailyGoalMinutes = values[which]
                dialog.dismiss()
                act.refreshAll()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    companion object {
        fun fmt(minutes: Int): String = String.format("%02d:%02d", minutes / 60, minutes % 60)
    }
}
