package com.antiscroll.app.screens

import android.app.TimePickerDialog
import android.content.Intent
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import com.antiscroll.app.AntiScrollAccessibilityService
import com.antiscroll.app.AppTargets
import com.antiscroll.app.BuildConfig
import com.antiscroll.app.MainActivity
import com.antiscroll.app.NightSummary
import com.antiscroll.app.OnboardingActivity
import com.antiscroll.app.Perms
import com.antiscroll.app.PrefsManager
import com.antiscroll.app.R
import com.antiscroll.app.ui.AppMeta
import com.antiscroll.app.ui.Palette
import com.antiscroll.app.ui.W
import com.antiscroll.app.ui.WRAP
import com.antiscroll.app.ui.lp
import com.antiscroll.app.ui.onTap
import com.antiscroll.app.ui.rounded
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class SettingsScreen(act: MainActivity) : Screen(act) {

    override fun render(root: LinearLayout) {
        root.removeAllViews()
        root.screenTitle(
            "Arquitectura 100% Local · Sin telemetría", "Ajustes",
            "Configura tu entorno de atención a tu propio ritmo, con suavidad y sin imposiciones."
        )
        root.addView(pausesCard().apply { lp(bottom = dp(20)) })
        root.addView(blockingCard().apply { lp(bottom = dp(20)) })
        root.addView(nightCard().apply { lp(bottom = dp(20)) })
        root.addView(appsCard().apply { lp(bottom = dp(20)) })
        root.addView(privacyCard().apply { lp(bottom = dp(8)) })
    }

    private fun sectionLabel(text: String, sub: String? = null) = ui.vbox {
        addView(ui.text(text, 15f, Palette.ON_SURFACE, W.SEMIBOLD))
        if (sub != null) addView(ui.small(sub).apply { lp(top = dp(3)) })
    }

    // -------------------------------------------------------------------------

    private fun pausesCard() = ui.card(Palette.SURFACE_LOW, 32, 22) {
        cardHeader(R.drawable.ic_air, "Intercepciones y Pausas", "El latido previo a cada entrada")

        addView(sectionLabel("Duración de la pausa inicial", "Un instante de oxígeno antes de ejecutar la aplicación."))
        val durations = listOf(2, 4, 6)
        addView(ui.segmented(
            listOf("2s" to "Recomendado", "4s" to "Reflexivo", "6s" to "Guiado"),
            durations.indexOf(prefs.pauseSeconds).coerceAtLeast(0)
        ) { prefs.pauseSeconds = durations[it] }.apply { lp(top = dp(12), bottom = dp(22)) })

        val (orbRow, _) = ui.toggleRow("Orbe de respiración animado", "Muestra el pulso de respiración al abrir apps supervisadas", prefs.breathingOrbEnabled) {
            prefs.breathingOrbEnabled = it
        }
        addView(orbRow.apply { lp(bottom = dp(22)) })

        addView(sectionLabel("Tono de la pregunta reflexiva", "¿Qué mensaje deseas leer al iniciar la app?"))
        addView(ui.chips(listOf("Empático y sereno", "Directo", "Personalizado"), prefs.promptTone) { idx ->
            if (idx == PrefsManager.TONE_CUSTOM) editMantra() else prefs.promptTone = idx
        }.apply { lp(top = dp(12), bottom = if (prefs.promptTone == PrefsManager.TONE_CUSTOM) dp(8) else dp(22)) })
        if (prefs.promptTone == PrefsManager.TONE_CUSTOM && prefs.customMantra.isNotBlank()) {
            addView(ui.text("“${prefs.customMantra}”", 13f, Palette.PRIMARY, W.MEDIUM).apply {
                lp(bottom = dp(22))
                onTap { editMantra() }
            })
        }

        val (emRow, _) = ui.toggleRow(
            "Tolerancia de emergencia", "Salida instantánea sin esperas ni preguntas cuando tengas prisa real.",
            prefs.emergencyTolerance, trailingTitleIcon = R.drawable.ic_bolt
        ) { prefs.emergencyTolerance = it }
        addView(emRow.apply { lp(bottom = dp(22)) })

        val (lockRow, _) = ui.toggleRow(
            "Candado consciente", "Bajar cualquier protección exige 30 segundos de respiración y una confirmación.",
            prefs.protectionLock, trailingTitleIcon = R.drawable.ic_lock
        ) { on ->
            if (on) prefs.protectionLock = true
            else act.guardDisable("el candado consciente") { prefs.protectionLock = false }
        }
        addView(lockRow)
    }

    private fun editMantra() {
        val input = EditText(act).apply {
            setText(prefs.customMantra)
            hint = "Ej: Mi tiempo vale más que un scroll"
            setTextColor(Palette.ON_SURFACE)
            setHintTextColor(Palette.OUTLINE)
        }
        MaterialAlertDialogBuilder(act)
            .setTitle("Tu mantra propio")
            .setMessage("Aparecerá durante la pausa de respiración.")
            .setView(FrameLayout(act).apply { setPadding(dp(22), dp(8), dp(22), 0); addView(input) })
            .setPositiveButton("Guardar") { _, _ ->
                val text = input.text?.toString().orEmpty()
                if (text.isNotBlank()) {
                    prefs.customMantra = text
                    prefs.promptTone = PrefsManager.TONE_CUSTOM
                }
                act.refreshAll()
            }
            .setNegativeButton("Cancelar") { _, _ -> act.refreshAll() }
            .setOnCancelListener { act.refreshAll() }
            .show()
    }

    private fun blockingCard() = ui.card(Palette.SURFACE_LOW, 32, 22) {
        cardHeader(R.drawable.ic_shield, "Bloqueo Quirúrgico", "Sin carruseles infinitos")
        val igInstalled = AppTargets.isInstagramInstalled(act)
        val ytInstalled = AppTargets.isYouTubeInstalled(act)
        val (ig, _) = ui.toggleRow("Instagram Reels", "Oculta físicamente el botón de Reels sin tocar tus mensajes directos ni el feed principal.",
            igInstalled && prefs.blockInstagramReels, igInstalled) { on ->
            if (on) prefs.blockInstagramReels = true
            else act.guardDisable("el bloqueo de Reels") { prefs.blockInstagramReels = false }
        }
        addView(ig.apply { lp(bottom = dp(22)) })
        val (yt, _) = ui.toggleRow("Neutralizar YouTube Shorts", "Disuelve la pestaña de Shorts y corta el scroll al siguiente Short.",
            ytInstalled && prefs.blockYouTubeShorts, ytInstalled) { on ->
            if (on) prefs.blockYouTubeShorts = true
            else act.guardDisable("el bloqueo de Shorts") { prefs.blockYouTubeShorts = false }
        }
        addView(yt.apply { lp(bottom = dp(22)) })

        addView(sectionLabel("Indicador visual de permanencia", "Estilo de la referencia de tiempo en pantalla"))
        addView(ui.segmented(
            listOf("Línea sutil" to "Superior", "Píldora" to "Flotante", "Oculta" to "Sin aviso"),
            prefs.timerIndicatorStyle
        ) {
            prefs.timerIndicatorStyle = it
            AntiScrollAccessibilityService.onIndicatorStyleChanged()
        }.apply { lp(top = dp(12), bottom = dp(22)) })

        addView(ui.hbox {
            addView(sectionLabel("Límite diario en feeds", "Tu brújula amable en el panel diario.").apply { lp(0, WRAP, 1f) })
            addView(ui.text("${prefs.dailyGoalMinutes} min", 14f, Palette.PRIMARY, W.SEMIBOLD))
        })
        val goals = listOf(15, 30, 45, 60, 90)
        addView(ui.segmented(goals.map { "${it}m" to null }, goals.indexOf(prefs.dailyGoalMinutes).coerceAtLeast(0), Palette.SURFACE_LOWEST, 99) {
            prefs.dailyGoalMinutes = goals[it]
            act.refreshAll()
        }.apply { lp(top = dp(12)) })
    }

    private fun nightCard() = ui.card(Palette.SURFACE_LOW, 32, 22) {
        cardHeader(R.drawable.ic_dark_mode, "Escudo Nocturno", "Protección del sueño natural", Palette.TERTIARY)
        val (row, _) = ui.toggleRow("Activar Protección Nocturna", "Mitiga los episodios de 'doomscrolling' en la cama.", prefs.nightModeEnabled) {
            prefs.nightModeEnabled = it
            NightSummary.schedule(act)
            act.refreshAll()
        }
        addView(row.apply { lp(bottom = dp(18)) })
        addView(ui.hbox {
            background = rounded(Palette.SURFACE_LOWEST, dp(18).toFloat())
            setPadding(dp(16), dp(14), dp(16), dp(14))
            addView(ui.icon(R.drawable.ic_schedule, Palette.ON_SURFACE, 22))
            addView(ui.vbox {
                addView(ui.small("Franja de reposo"))
                addView(ui.text("${HomeScreen.fmt(prefs.nightStartMinutes)} — ${HomeScreen.fmt(prefs.nightEndMinutes)}", 20f, Palette.ON_SURFACE, W.BOLD).apply { lp(top = dp(2)) })
            }.apply { lp(0, WRAP, 1f, start = dp(14)) })
            addView(ui.text("Editar", 14f, Palette.PRIMARY, W.SEMIBOLD).apply { setPadding(dp(8), dp(8), dp(4), dp(8)) })
            onTap { editNightWindow() }
            if (!prefs.nightModeEnabled) alpha = 0.55f
        }.apply { lp(bottom = dp(18)) })
        val (friction, _) = ui.toggleRow("Fricción ampliada", "Duplica el tiempo de respiración guiada durante el horario nocturno.",
            prefs.nightExtendedFriction, prefs.nightModeEnabled) { prefs.nightExtendedFriction = it }
        addView(friction)
    }

    private fun editNightWindow() {
        TimePickerDialog(act, { _, h, m ->
            prefs.nightStartMinutes = h * 60 + m
            TimePickerDialog(act, { _, h2, m2 ->
                prefs.nightEndMinutes = h2 * 60 + m2
                NightSummary.schedule(act)
                act.refreshAll()
            }, prefs.nightEndMinutes / 60, prefs.nightEndMinutes % 60, true).apply {
                setTitle("Fin del reposo")
            }.show()
        }, prefs.nightStartMinutes / 60, prefs.nightStartMinutes % 60, true).apply {
            setTitle("Inicio del reposo")
        }.show()
    }

    private fun appsCard() = ui.card(Palette.SURFACE_LOW, 32, 22) {
        val active = AppMeta.ALL.count { it.isInstalled(act) && prefs.isAppProtected(it.packageName) }
        cardHeader(R.drawable.ic_apps, "Apps Supervisadas", "Espacios con atención consciente",
            trailing = ui.pill("$active activas", Palette.ON_SURFACE, Palette.HIGH, sp = 11f))
        AppMeta.ALL.forEach { meta ->
            val installed = meta.isInstalled(act)
            addView(ui.hbox {
                setPadding(0, dp(6), 0, dp(6))
                addView(ui.appIcon(meta, if (installed) Palette.ON_SURFACE else Palette.OUTLINE, 40, 20, cornerDp = 12))
                addView(ui.vbox {
                    addView(ui.text(meta.name, 16f, if (installed) Palette.ON_SURFACE else Palette.OUTLINE, W.SEMIBOLD))
                    addView(ui.small(
                        if (!installed) "No instalada en este móvil"
                        else "${meta.company.substringBefore(' ')} · " + if (AppTargets.isTikTok(meta.packageName)) {
                            if (prefs.blockTikTokScroll) "Modo estricto" else if (prefs.tiktokVideoQuota == 0) "Sin cupo de vídeos" else "Cupo de ${prefs.tiktokVideoQuota} vídeos"
                        } else if (meta.kind == AppMeta.Kind.TEXT_FEED) {
                            "Pausa y temporizador"
                        } else "Filtro ${meta.shortForm} ${if (prefs.isShortFormBlockingEnabled(meta.packageName)) "activo" else "en pausa"}"
                    ).apply { lp(top = dp(2)) })
                }.apply { lp(0, WRAP, 1f, start = dp(12)) })
                addView(ui.switch(installed && prefs.isAppProtected(meta.packageName), installed) { on ->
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
                if (!installed) alpha = 0.6f
            }.apply { lp(bottom = dp(8)) })
        }
    }

    private fun privacyCard() = ui.card(Palette.SURFACE_LOW, 32, 22) {
        cardHeader(R.drawable.ic_restart_alt, "Privacidad y Motor On-Device", "Control local y estado de permisos")
        addView(ui.label("Permisos del sistema Android", Palette.ON_VARIANT).apply { lp(bottom = dp(12)) })
        addView(permLine("Servicio de Accesibilidad", Perms.isAccessibilityEnabled(act), "Concedido", "Activar") { Perms.openAccessibilitySettings(act) })
        addView(permLine("Superposición sobre otras apps", Perms.canDrawOverlays(act), "Concedido", "Activar") { Perms.openOverlaySettings(act) })
        val notifOn = prefs.sereneNotifications && Perms.notificationsGranted(act)
        addView(permLine("Notificaciones serenas", notifOn, "Activas", "Opcional") {
            if (notifOn) {
                prefs.sereneNotifications = false
                NightSummary.schedule(act)
                act.refreshAll()
            } else {
                act.requestNotifications { granted ->
                    prefs.sereneNotifications = granted
                    NightSummary.schedule(act)
                    if (!granted) Toast.makeText(act, "Puedes activarlas desde los ajustes de Android", Toast.LENGTH_SHORT).show()
                    act.refreshAll()
                }
            }
        })

        addView(ui.hbox {
            addView(ui.secondaryButton("Exportar JSON", R.drawable.ic_download, Palette.ON_SURFACE, Palette.HIGH) {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_SUBJECT, "Halia · informe local")
                    putExtra(Intent.EXTRA_TEXT, stats.exportJson(prefs))
                }
                act.startActivity(Intent.createChooser(send, "Exportar informe local"))
            }.apply { lp(0, WRAP, 1f, end = dp(6)) })
            addView(ui.secondaryButton("Restablecer", R.drawable.ic_restart_alt, Palette.ON_SURFACE, Palette.HIGH) {
                MaterialAlertDialogBuilder(act)
                    .setTitle("¿Restablecer estadísticas?")
                    .setMessage("Se borrará tu historial local de pausas, bloqueos y rachas. Tus ajustes se mantienen.")
                    .setPositiveButton("Restablecer") { _, _ ->
                        stats.resetAll()
                        Toast.makeText(act, "Estadísticas restablecidas", Toast.LENGTH_SHORT).show()
                        act.refreshAll()
                    }
                    .setNegativeButton("Cancelar", null)
                    .show()
            }.apply { lp(0, WRAP, 1f, start = dp(6)) })
        }.apply { lp(top = dp(16)) })

        addView(ui.secondaryButton("Repetir configuración guiada", R.drawable.ic_tune, Palette.PRIMARY, Palette.CONTAINER) {
            act.startActivity(Intent(act, OnboardingActivity::class.java))
            act.finish()
        }.apply { lp(top = dp(10)) })

        addView(ui.hbox(Gravity.TOP) {
            background = rounded(Palette.SURFACE_LOWEST, dp(18).toFloat())
            setPadding(dp(16), dp(16), dp(16), dp(16))
            addView(ui.icon(R.drawable.ic_shield_person, Palette.PRIMARY, 20))
            addView(ui.small("Halia nunca pedirá conexión a internet ni recopilará datos personales. Creado para devolverte tu tiempo con respeto y calma.")
                .apply { lp(0, WRAP, 1f, start = dp(12)) })
        }.apply { lp(top = dp(18)) })

        addView(ui.text("Halia v${BuildConfig.VERSION_NAME} · Motor On-Device Activo", 12f, Palette.ON_VARIANT, W.MEDIUM, gravity = Gravity.CENTER).apply { lp(top = dp(18)) })
        addView(ui.text("Diseñado con calma para Android", 12f, Palette.PRIMARY, gravity = Gravity.CENTER).apply { lp(top = dp(4)) })
    }

    private fun permLine(title: String, ok: Boolean, okText: String, offText: String, action: () -> Unit) = ui.hbox {
        setPadding(0, dp(8), 0, dp(8))
        addView(ui.icon(if (ok) R.drawable.ic_check_circle_fill else R.drawable.ic_radio_button_unchecked, if (ok) Palette.PRIMARY else Palette.ON_VARIANT, 20))
        addView(ui.text(title, 14f, Palette.ON_SURFACE).apply { lp(0, WRAP, 1f, start = dp(10)) })
        addView(ui.text(okText.takeIf { ok } ?: offText, 12.5f, if (ok) Palette.PRIMARY else Palette.ON_VARIANT, W.SEMIBOLD))
        onTap { action() }
    }
}
