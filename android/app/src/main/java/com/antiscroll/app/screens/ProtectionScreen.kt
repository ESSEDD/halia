package com.antiscroll.app.screens

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.antiscroll.app.AntiScrollAccessibilityService
import com.antiscroll.app.AppTargets
import com.antiscroll.app.MainActivity
import com.antiscroll.app.Perms
import com.antiscroll.app.R
import com.antiscroll.app.ui.AppMeta
import com.antiscroll.app.ui.Palette
import com.antiscroll.app.ui.W
import com.antiscroll.app.ui.WRAP
import com.antiscroll.app.ui.lp
import com.antiscroll.app.ui.onTap
import com.antiscroll.app.ui.rounded

/** Per-app protection controls + system permissions. */
class ProtectionScreen(act: MainActivity) : Screen(act) {

    private val sessionLabels = mutableMapOf<String, TextView>()

    override fun render(root: LinearLayout) {
        root.removeAllViews()
        sessionLabels.clear()
        root.screenTitle(
            "Bloqueo quirúrgico · On-Device", "Protección",
            "Filtramos el veneno sin tocar la utilidad: oculta Reels y Shorts pero conserva mensajes directos y búsquedas útiles."
        )

        root.addView(permissionsCard().apply { lp(bottom = dp(20)) })
        root.addView(focusCard().apply { lp(bottom = dp(20)) })

        AppMeta.ALL.sortedByDescending { it.isInstalled(act) }.forEach { meta ->
            root.addView(appCard(meta).apply { lp(bottom = dp(16)) })
        }
        root.addView(addAppCard().apply { lp(bottom = dp(16)) })

        root.addView(ui.secondaryButton("Reiniciar temporizadores activos", R.drawable.ic_restart_alt, Palette.PRIMARY, Palette.SURFACE_LOW) {
            prefs.clearAllSessions()
            AntiScrollAccessibilityService.onSessionsCleared()
            Toast.makeText(act, "Temporizadores reiniciados", Toast.LENGTH_SHORT).show()
            act.refreshAll()
        }.apply { lp(top = dp(4), bottom = dp(20)) })

        root.addView(ui.card(Palette.SURFACE_LOWEST, 24, 20, Palette.alpha(Palette.OUTLINE_VARIANT, 0.5f)) {
            addView(ui.hbox {
                addView(ui.icon(R.drawable.ic_lightbulb, Palette.TERTIARY, 20))
                addView(ui.text("Cómo funciona", 15f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(WRAP, WRAP, start = dp(10)) })
            }.apply { lp(bottom = dp(12)) })
            listOf(
                "El botón de Reels/Shorts queda tapado con un escudo: no puedes entrar al carrusel infinito.",
                "Si abres un Reel o Short desde un chat privado, podrás verlo entero; si deslizas al siguiente, se cierra solo.",
                "Antes de entrar a una app vigilada, una pausa de respiración te pregunta cuánto tiempo quieres: 5, 10 o 15 min.",
                "Una línea sutil arriba de la pantalla te indica cuánto tiempo te queda.",
                "Si apagas el temporizador de una app, solo harás la pausa de respiración y entrarás sin límite."
            ).forEach { line ->
                addView(ui.hbox(Gravity.TOP) {
                    addView(ui.icon(R.drawable.ic_check, Palette.PRIMARY, 16).apply { lp(WRAP, WRAP, top = dp(2)) })
                    addView(ui.small(line).apply { lp(0, WRAP, 1f, start = dp(10)) })
                }.apply { lp(bottom = dp(8)) })
            }
        })
    }

    override fun onTick() {
        sessionLabels.forEach { (pkg, tv) ->
            val r = prefs.getRemainingSeconds(pkg)
            tv.text = if (prefs.isOpenSession(pkg)) "Sesión abierta · sin temporizador"
            else if (r > 0) String.format("Sesión activa · quedan %dm %02ds", r / 60, r % 60) else "Sin sesión activa · en calma"
            tv.setTextColor(if (r > 0) Palette.PRIMARY else Palette.ON_VARIANT)
        }
    }

    private fun focusCard() = ui.card(Palette.SURFACE_LOW, 28, 20) {
        val list = com.antiscroll.app.FocusStore.load(act)
        val active = com.antiscroll.app.FocusStore.activeAny(act)
        cardHeader(R.drawable.ic_event_repeat, "Horarios de foco",
            when {
                active != null -> "Foco activo · ${active.name} · hasta las ${com.antiscroll.app.FocusSchedule.fmt(active.end)}"
                list.isEmpty() -> "Franjas para trabajar o estudiar sin redes"
                else -> "${list.count { it.enabled }} de ${list.size} activos"
            },
            iconColor = if (active != null) Palette.TERTIARY else Palette.PRIMARY)
        addView(ui.secondaryButton(if (list.isEmpty()) "Crear mi primer horario" else "Gestionar horarios", R.drawable.ic_tune, Palette.PRIMARY, Palette.CONTAINER) {
            act.startActivity(android.content.Intent(act, com.antiscroll.app.FocusSchedulesActivity::class.java))
        })
    }

    private fun permissionsCard() = ui.card(Palette.SURFACE_LOW, 28, 20) {
        cardHeader(R.drawable.ic_verified_user_fill, "Permisos del sistema", "Necesarios para interceptar el scroll")
        addView(permRow(R.drawable.ic_touch_app, "Servicio de Accesibilidad", "Detecta la app abierta y tapa Reels/Shorts", Perms.isAccessibilityEnabled(act)) {
            Perms.openAccessibilitySettings(act)
        })
        addView(permRow(R.drawable.ic_layers, "Superposición (Overlay)", "Muestra el escudo y la línea de tiempo", Perms.canDrawOverlays(act)) {
            Perms.openOverlaySettings(act)
        }.apply { lp(top = dp(10)) })
    }

    private fun permRow(icon: Int, title: String, subtitle: String, granted: Boolean, open: () -> Unit) = ui.hbox {
        background = rounded(Palette.CONTAINER, dp(18).toFloat())
        setPadding(dp(14), dp(12), dp(12), dp(12))
        addView(ui.icon(icon, if (granted) Palette.PRIMARY else Palette.TERTIARY, 22))
        addView(ui.vbox {
            addView(ui.text(title, 14f, Palette.ON_SURFACE, W.SEMIBOLD))
            addView(ui.small(subtitle).apply { lp(top = dp(2)) })
        }.apply { lp(0, WRAP, 1f, start = dp(12), end = dp(8)) })
        if (granted) addView(ui.pill("Concedido", Palette.PRIMARY, Palette.alpha(Palette.PRIMARY, 0.10f), iconRes = R.drawable.ic_check))
        else addView(ui.secondaryButton("Activar", null, Palette.ON_PRIMARY, Palette.PRIMARY_CONTAINER) { open() }.apply {
            minimumHeight = dp(36); setPadding(dp(16), dp(7), dp(16), dp(7))
        })
    }

    private fun appCard(meta: AppMeta): View {
        val installed = meta.isInstalled(act)
        val pkg = meta.packageName
        val isTikTok = AppTargets.isTikTok(pkg)
        return ui.card(Palette.SURFACE_LOW, 32, 22) {
            addView(ui.hbox {
                addView(ui.appIcon(meta, meta.brandColor, 48, 24, cornerDp = 16))
                addView(ui.vbox {
                    addView(ui.hbox {
                        addView(ui.text(meta.name, 19f, Palette.ON_SURFACE, W.SEMIBOLD))
                        if (!installed) addView(ui.pill("No instalada", Palette.OUTLINE, Palette.HIGH, sp = 10.5f).apply { lp(WRAP, WRAP, start = dp(8)) })
                    })
                    addView(ui.small(meta.company).apply { lp(top = dp(2)) })
                }.apply { lp(0, WRAP, 1f, start = dp(14)) })
            }.apply { lp(bottom = dp(18)) })

            val (pauseRow, _) = ui.toggleRow(meta.pauseTitle, meta.pauseSubtitle, installed && prefs.isTimePromptEnabled(pkg), installed) { on ->
                if (on) {
                    prefs.setTimePrompt(pkg, true)
                    act.refreshAll()
                } else {
                    act.guardDisable("la pausa consciente de ${meta.name}") {
                        prefs.setTimePrompt(pkg, false)
                        prefs.clearSession(pkg)
                    }
                }
            }
            addView(pauseRow)

            val pauseOn = installed && prefs.isTimePromptEnabled(pkg)
            val (timerRow, _) = ui.toggleRow(
                "Temporizador de sesión",
                if (prefs.isSessionTimerEnabled(pkg)) "Al entrar eliges 5, 10 o 15 min y la sesión se cierra al cumplirse."
                else "Apagado · solo harás la pausa de respiración y entrarás sin límite de tiempo.",
                pauseOn && prefs.isSessionTimerEnabled(pkg), pauseOn
            ) { on ->
                if (on) {
                    prefs.setSessionTimerEnabled(pkg, true)
                    if (prefs.isOpenSession(pkg)) {
                        prefs.clearSession(pkg)
                        AntiScrollAccessibilityService.onSessionsCleared()
                    }
                    act.refreshAll()
                } else {
                    act.guardDisable("el temporizador de ${meta.name}") { prefs.setSessionTimerEnabled(pkg, false) }
                }
            }
            if (!pauseOn) timerRow.alpha = 0.45f
            addView(timerRow.apply { lp(top = dp(18)) })

            if (meta.kind == AppMeta.Kind.TEXT_FEED) {
                // Pause + session timer only: reading a feed should stay comfortable
            } else if (isTikTok) {
                // Video quota per session (only meaningful with the mindful pause on)
                val quotaEnabled = installed && prefs.isTimePromptEnabled(pkg) && !prefs.blockTikTokScroll
                addView(ui.vbox {
                    addView(ui.hbox {
                        addView(ui.vbox {
                            addView(ui.text("Cupo de vídeos por sesión", 15f, Palette.ON_SURFACE, W.SEMIBOLD))
                            addView(ui.small("Al llegar al cupo, la pausa te pregunta si seguir o dejarlo.").apply { lp(top = dp(3)) })
                        }.apply { lp(0, WRAP, 1f, end = dp(8)) })
                        val q = prefs.tiktokVideoQuota
                        addView(ui.text(if (q == 0) "Sin cupo" else "$q vídeos", 14f, Palette.PRIMARY, W.SEMIBOLD))
                    })
                    val quotas = listOf(5, 10, 20, 0)
                    addView(ui.segmented(
                        listOf("5" to null, "10" to null, "20" to null, "Sin cupo" to null),
                        quotas.indexOf(prefs.tiktokVideoQuota).let { if (it < 0) 1 else it }, Palette.SURFACE_LOWEST, 99
                    ) { idx ->
                        val value = quotas[idx]
                        val loosening = value == 0 || (prefs.tiktokVideoQuota != 0 && value > prefs.tiktokVideoQuota)
                        if (loosening) act.guardDisable("el cupo de vídeos de TikTok") { prefs.tiktokVideoQuota = value }
                        else { prefs.tiktokVideoQuota = value; act.refreshAll() }
                    }.apply { lp(top = dp(12)) })
                    if (!quotaEnabled) alpha = 0.45f
                }.apply { lp(top = dp(18)) })

                val (strictRow, _) = ui.toggleRow(
                    "Modo estricto sin scroll",
                    "Deslizar al siguiente vídeo te saca de TikTok. Solo verás lo que te envían o buscas.",
                    installed && prefs.blockTikTokScroll, installed,
                    subtitleColor = Palette.TERTIARY, trailingTitleIcon = R.drawable.ic_shield
                ) { on ->
                    if (on) {
                        prefs.blockTikTokScroll = true
                        act.refreshAll()
                    } else {
                        act.guardDisable("el modo estricto de TikTok") { prefs.blockTikTokScroll = false }
                    }
                }
                addView(strictRow.apply { lp(top = dp(18)) })
            } else {
                val (blockRow, _) = ui.toggleRow(
                    meta.blockTitle, meta.blockSubtitle, installed && prefs.isShortFormBlockingEnabled(pkg), installed,
                    subtitleColor = Palette.PRIMARY, trailingTitleIcon = R.drawable.ic_shield
                ) { on ->
                    if (on) {
                        prefs.setShortFormBlocking(pkg, true)
                        act.refreshAll()
                    } else {
                        act.guardDisable("el bloqueo de ${meta.shortForm}") { prefs.setShortFormBlocking(pkg, false) }
                    }
                }
                addView(blockRow.apply { lp(top = dp(18)) })
                if (pkg == AppTargets.INSTAGRAM) {
                    val (exploreRow, _) = ui.toggleRow(
                        "Ocultar Explorar", "Tapa la cuadrícula de recomendaciones · la búsqueda sigue disponible",
                        installed && prefs.blockInstagramExplore, installed,
                        subtitleColor = Palette.PRIMARY, trailingTitleIcon = R.drawable.ic_shield
                    ) { on ->
                        if (on) {
                            prefs.blockInstagramExplore = true
                            AntiScrollAccessibilityService.onIndicatorStyleChanged()
                            act.refreshAll()
                        } else {
                            act.guardDisable("el bloqueo de Explorar") { prefs.blockInstagramExplore = false }
                        }
                    }
                    addView(exploreRow.apply { lp(top = dp(18)) })
                }
            }

            if (installed && prefs.isTimePromptEnabled(pkg)) {
                addView(ui.hbox {
                    background = rounded(Palette.CONTAINER, dp(16).toFloat())
                    setPadding(dp(14), dp(10), dp(10), dp(10))
                    addView(ui.icon(R.drawable.ic_timer, Palette.PRIMARY, 18))
                    val label = ui.text("", 13f, Palette.ON_VARIANT, W.MEDIUM).apply { lp(0, WRAP, 1f, start = dp(10)) }
                    sessionLabels[pkg] = label
                    addView(label)
                    if (prefs.getRemainingSeconds(pkg) > 0) {
                        addView(ui.secondaryButton("Terminar", null, Palette.PRIMARY, Palette.HIGH) {
                            prefs.clearSession(pkg)
                            AntiScrollAccessibilityService.onSessionsCleared()
                            act.refreshAll()
                        }.apply { minimumHeight = dp(34); setPadding(dp(14), dp(6), dp(14), dp(6)) })
                    }
                }.apply { lp(top = dp(18)) })
            }

            if (meta.isCustom) {
                addView(ui.secondaryButton("Quitar de Halia", R.drawable.ic_delete, Palette.ON_VARIANT, Palette.CONTAINER) {
                    act.guardDisable("la protección de ${meta.name}") {
                        prefs.removeCustomApp(act, pkg)
                        AntiScrollAccessibilityService.onSessionsCleared()
                    }
                }.apply { lp(top = dp(14)) })
            }
        }.also { onTick() }
    }

    // -------------------------------------------------------------------------
    // Custom apps
    // -------------------------------------------------------------------------

    private fun addAppCard() = ui.card(Palette.SURFACE_LOWEST, 32, 22, Palette.alpha(Palette.OUTLINE_VARIANT, 0.5f)) {
        cardHeader(R.drawable.ic_add_circle, "Añadir otra app",
            "Cualquier app que te atrape: pausa consciente al abrir y límite de tiempo por sesión")
        addView(ui.small("Halia solo sabrá cuándo la abres y cierras, nunca lo que ves dentro.").apply { lp(bottom = dp(14)) })
        addView(ui.secondaryButton("Elegir app", R.drawable.ic_add, Palette.ON_PRIMARY, Palette.PRIMARY_CONTAINER) { showAppPicker() })
    }

    private fun showAppPicker() {
        val list = ui.vbox()
        val status = ui.small("Cargando apps…").apply { lp(top = dp(12), bottom = dp(12)) }
        list.addView(status)
        val search = android.widget.EditText(act).apply {
            hint = "Buscar app"
            setSingleLine()
            setTextColor(Palette.ON_SURFACE)
            setHintTextColor(Palette.OUTLINE)
        }
        val content = ui.vbox {
            setPadding(dp(22), dp(4), dp(22), 0)
            addView(search)
            addView(android.widget.ScrollView(act).apply { addView(list) }, LinearLayout.LayoutParams(com.antiscroll.app.ui.MATCH, dp(380)))
        }
        val dialog = com.google.android.material.dialog.MaterialAlertDialogBuilder(act)
            .setTitle("Añadir una app")
            .setView(content)
            .setNegativeButton("Cancelar", null)
            .show()

        var all: List<com.antiscroll.app.CustomApps.Entry> = emptyList()
        fun renderList(query: String) {
            list.removeAllViews()
            val q = query.trim().lowercase()
            val shown = all.filter { q.isEmpty() || it.label.lowercase().contains(q) }
            if (shown.isEmpty()) {
                list.addView(ui.small(if (all.isEmpty()) "No hay más apps para añadir." else "Ninguna app coincide.").apply { lp(top = dp(12)) })
                return
            }
            shown.forEach { e ->
                list.addView(ui.hbox {
                    setPadding(0, dp(10), 0, dp(10))
                    addView(ui.appIcon(AppMeta.custom(e), sizeDp = 36, iconDp = 20, cornerDp = 12))
                    addView(ui.text(e.label, 15f, Palette.ON_SURFACE, W.MEDIUM, maxLines = 1).apply { lp(0, WRAP, 1f, start = dp(12), end = dp(8)) })
                    addView(ui.icon(R.drawable.ic_add, Palette.PRIMARY, 20))
                    onTap {
                        prefs.addCustomApp(act, e.packageName, e.label)
                        dialog.dismiss()
                        Toast.makeText(act, "${e.label} añadida · la pausa saltará al abrirla", Toast.LENGTH_SHORT).show()
                        act.refreshAll()
                    }
                })
            }
        }
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { renderList(s?.toString().orEmpty()) }
        })
        // Querying installed apps can take a moment: do it off the main thread
        Thread {
            val candidates = com.antiscroll.app.CustomApps.candidates(act)
            act.runOnUiThread {
                if (!dialog.isShowing) return@runOnUiThread
                all = candidates
                renderList(search.text?.toString().orEmpty())
            }
        }.start()
    }
}
