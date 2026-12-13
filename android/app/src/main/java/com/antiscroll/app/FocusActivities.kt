package com.antiscroll.app

import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.antiscroll.app.ui.AppMeta
import com.antiscroll.app.ui.MATCH
import com.antiscroll.app.ui.Palette
import com.antiscroll.app.ui.Ui
import com.antiscroll.app.ui.W
import com.antiscroll.app.ui.WRAP
import com.antiscroll.app.ui.font
import com.antiscroll.app.ui.lp
import com.antiscroll.app.ui.onTap
import com.antiscroll.app.ui.ripple
import com.antiscroll.app.ui.rounded
import java.time.LocalDateTime

/** Shared scaffold: scrollable obsidian page with system-bar insets and the mindful lock. */
abstract class FocusBaseActivity : AppCompatActivity() {
    protected lateinit var ui: Ui
    protected lateinit var prefs: PrefsManager
    protected lateinit var content: LinearLayout
    private var pendingLocked: (() -> Unit)? = null

    private val lockLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) pendingLocked?.invoke()
        pendingLocked = null
        render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ui = Ui(this)
        prefs = PrefsManager(this)
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Palette.SURFACE)
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        content = ui.vbox()
        scroll.addView(content, FrameLayout.LayoutParams(MATCH, WRAP))
        setContentView(scroll)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(ui.dp(20), bars.top + ui.dp(10), ui.dp(20), bars.bottom + ui.dp(24))
            insets
        }
    }

    abstract fun render()

    /** Runs [action] directly, or after the 30 s mindful lock when it lowers active protection. */
    protected fun guarded(what: String, needsLock: Boolean, action: () -> Unit) {
        if (!needsLock || !prefs.protectionLock) {
            action()
            render()
            return
        }
        pendingLocked = action
        lockLauncher.launch(Intent(this, ProtectionLockActivity::class.java).putExtra(ProtectionLockActivity.EXTRA_WHAT, what))
    }

    protected fun topBar(title: String, trailing: View? = null) {
        content.addView(ui.hbox {
            addView(ui.iconCircle(R.drawable.ic_arrow_back, Palette.ON_SURFACE, Palette.CONTAINER, 40, 20).apply {
                onTap { finish() }
                contentDescription = "Volver"
            })
            addView(ui.text(title, 18f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(0, WRAP, 1f, start = dp(14)) })
            if (trailing != null) addView(trailing)
        }.apply { lp(bottom = dp(20)) })
    }

    protected fun dp(v: Number) = ui.dp(v)

    protected fun dayCircles(days: Int, sizeDp: Int = 30, onToggle: ((Int) -> Unit)? = null) = ui.hbox {
        for (d in 0..6) {
            val on = days and (1 shl d) != 0
            addView(ui.text(FocusSchedule.DAY_LETTERS[d], if (sizeDp > 34) 15f else 12f, if (on) Palette.ON_PRIMARY else Palette.ON_VARIANT, W.SEMIBOLD, gravity = Gravity.CENTER).apply {
                background = rounded(if (on) Palette.PRIMARY else Palette.HIGH, dp(sizeDp / 2).toFloat())
                if (onToggle != null) onTap { onToggle(d) }
            }, LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { if (d > 0) marginStart = dp(if (sizeDp > 34) 8 else 5) })
        }
    }

    protected fun appIcons(apps: Set<String>) = ui.hbox {
        AppMeta.ALL.filter { it.packageName in apps }.forEach { meta ->
            addView(ui.appIcon(meta, meta.brandColor, 26, 14).apply { lp(dp(26), dp(26), end = dp(5)) })
        }
    }
}

// =============================================================================
// List
// =============================================================================

class FocusSchedulesActivity : FocusBaseActivity() {

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun render() {
        content.removeAllViews()
        topBar("Horarios de foco")
        val list = FocusStore.load(this)
        val now = LocalDateTime.now()

        content.addView(ui.pill("Ritmo intencional", Palette.PRIMARY, Palette.HIGH, iconRes = R.drawable.ic_event_repeat, sp = 11.5f, caps = true))
        content.addView(ui.text("Franjas en las que tus apps vigiladas descansan para darte paz.", 15f, Palette.ON_VARIANT, lineSpacingSp = 4f).apply { lp(top = dp(10), bottom = dp(20)) })

        content.addView(statusCard(list, now).apply { lp(bottom = dp(24)) })

        content.addView(ui.hbox {
            addView(ui.headline("Tus franjas programadas", 18f))
            addView(ui.pill("${list.size}", Palette.ON_SURFACE, Palette.HIGH, sp = 11f).apply { lp(WRAP, WRAP, start = dp(8)) })
            addView(View(this@FocusSchedulesActivity).apply { lp(0, 1, 1f) })
            addView(ui.text("Solo en tu móvil", 12f, Palette.ON_VARIANT))
        }.apply { lp(bottom = dp(14)) })

        if (list.isEmpty()) {
            content.addView(ui.card(Palette.SURFACE_LOW, 28, 22) {
                gravity = Gravity.CENTER_HORIZONTAL
                addView(ui.iconCircle(R.drawable.ic_event_repeat, Palette.PRIMARY, Palette.HIGH, 48, 24))
                addView(ui.text("Aún no tienes horarios", 16f, Palette.ON_SURFACE, W.SEMIBOLD, gravity = Gravity.CENTER).apply { lp(top = dp(12)) })
                addView(ui.small("Crea uno para trabajar o estudiar sin que las redes te interrumpan.").apply { gravity = Gravity.CENTER; lp(top = dp(4)) })
            }.apply { lp(bottom = dp(16)) })
        }
        list.forEach { s -> content.addView(scheduleCard(s, now).apply { lp(bottom = dp(14)) }) }

        content.addView(ui.primaryButton("Nuevo horario", leading = R.drawable.ic_add) {
            startActivity(Intent(this, FocusEditActivity::class.java))
        }.apply { lp(top = dp(8)) })
        content.addView(ui.hbox(Gravity.CENTER) {
            addView(ui.icon(R.drawable.ic_lock, Palette.OUTLINE, 14).apply { lp(dp(14), dp(14), end = dp(6)) })
            addView(ui.text("Los horarios funcionan en local y nunca envían datos fuera.", 12f, Palette.OUTLINE, gravity = Gravity.CENTER))
        }.apply { lp(top = dp(16)) })
    }

    private fun statusCard(list: List<FocusSchedule>, now: LocalDateTime): View {
        val active = list.filter { it.isActiveAt(now) }.maxByOrNull { if (it.block) 1 else 0 }
        return ui.card(Palette.SURFACE_LOW, 32, 22) {
            if (active != null) {
                addView(ui.hbox {
                    addView(ui.pill("En curso", Palette.PRIMARY, Palette.alpha(Palette.PRIMARY, 0.12f), dotColor = Palette.PRIMARY, caps = true, sp = 11f))
                    addView(View(this@FocusSchedulesActivity).apply { lp(0, 1, 1f) })
                    val m = now.hour * 60 + now.minute
                    val left = ((active.end - m) + 1440) % 1440
                    addView(ui.text("Quedan ${StatsManager.formatMinutes(left)}", 12.5f, Palette.ON_VARIANT, W.MEDIUM))
                })
                addView(ui.hbox(Gravity.BOTTOM) {
                    addView(ui.text("Foco activo · ${active.name}", 21f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(0, WRAP, 1f) })
                    addView(ui.text("Hasta ${FocusSchedule.fmt(active.end)}", 13f, Palette.PRIMARY, W.SEMIBOLD))
                }.apply { lp(top = dp(14)) })
                val total = ((active.end - active.start) + 1440) % 1440
                val m = now.hour * 60 + now.minute
                val elapsed = ((m - active.start) + 1440) % 1440
                addView(ui.progress(elapsed / total.coerceAtLeast(1).toFloat(), 6).apply { lp(MATCH, dp(6), top = dp(14)) })
                addView(ui.hbox {
                    addView(ui.text(FocusSchedule.fmt(active.start), 11.5f, Palette.ON_VARIANT).apply { lp(0, WRAP, 1f) })
                    addView(ui.text(if (active.block) "Bloqueo total" else "Pausa larga", 11.5f, if (active.block) Palette.TERTIARY else Palette.PRIMARY, W.SEMIBOLD))
                    addView(ui.text(FocusSchedule.fmt(active.end), 11.5f, Palette.ON_VARIANT, gravity = Gravity.END).apply { lp(0, WRAP, 1f) })
                }.apply { lp(top = dp(6)) })
                val names = AppMeta.ALL.filter { it.packageName in active.apps }.joinToString(", ") { it.name }
                addView(ui.hbox(Gravity.TOP) {
                    background = rounded(Palette.CONTAINER, dp(16).toFloat())
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    addView(ui.icon(R.drawable.ic_spa_fill, Palette.PRIMARY, 18))
                    addView(ui.small("$names en ${if (active.block) "pausa total" else "pausa larga"}. Tu atención está a salvo.").apply { lp(0, WRAP, 1f, start = dp(10)) })
                }.apply { lp(top = dp(14)) })
            } else {
                val next = list.mapNotNull { s -> s.millisUntilNextStart(now)?.let { s to it } }.minByOrNull { it.second }
                addView(ui.hbox {
                    addView(ui.iconCircle(R.drawable.ic_schedule, Palette.PRIMARY, Palette.HIGH, 40, 20))
                    addView(ui.vbox {
                        addView(ui.text(if (next == null) "Sin franjas programadas" else "Próximo: ${next.first.name}", 16f, Palette.ON_SURFACE, W.SEMIBOLD))
                        addView(ui.small(
                            if (next == null) "Crea un horario para proteger tus horas de trabajo o estudio."
                            else {
                                val startAt = now.plusNanos(next.second * 1_000_000)
                                val dayLabel = when (java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(), startAt.toLocalDate())) {
                                    0L -> "hoy"
                                    1L -> "mañana"
                                    else -> FocusSchedule.DAY_LETTERS[startAt.dayOfWeek.value - 1].let { "el " + listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")[startAt.dayOfWeek.value - 1] }
                                }
                                "Empieza $dayLabel a las ${FocusSchedule.fmt(next.first.start)}"
                            }
                        ).apply { lp(top = dp(2)) })
                    }.apply { lp(0, WRAP, 1f, start = dp(12)) })
                })
            }
        }
    }

    private fun scheduleCard(s: FocusSchedule, now: LocalDateTime): View = ui.card(Palette.SURFACE_LOW, 28, 20) {
        ripple(rounded(Palette.SURFACE_LOW, dp(28).toFloat()), dp(28).toFloat())
        addView(ui.hbox(Gravity.TOP) {
            addView(ui.iconCircle(FocusSchedule.ICONS.getOrElse(s.icon) { R.drawable.ic_work }, Palette.PRIMARY, Palette.HIGH, 44, 22, cornerDp = 14))
            addView(ui.vbox {
                addView(ui.hbox {
                    addView(ui.text(s.name, 16f, Palette.ON_SURFACE, W.SEMIBOLD, maxLines = 1))
                    if (s.isActiveAt(now)) addView(View(this@FocusSchedulesActivity).apply { background = rounded(Palette.PRIMARY, dp(4).toFloat()) },
                        LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginStart = dp(8) })
                })
                addView(ui.text("${FocusSchedule.fmt(s.start)} — ${FocusSchedule.fmt(s.end)}", 26f, if (s.enabled) Palette.ON_SURFACE else Palette.OUTLINE, W.BOLD).apply { lp(top = dp(4)) })
            }.apply { lp(0, WRAP, 1f, start = dp(14)) })
            addView(ui.switch(s.enabled) { on ->
                if (on) {
                    s.enabled = true
                    FocusStore.upsert(this@FocusSchedulesActivity, s)
                    render()
                } else {
                    guarded("el horario de foco «${s.name}»", s.isActiveAt(LocalDateTime.now())) {
                        s.enabled = false
                        FocusStore.upsert(this@FocusSchedulesActivity, s)
                    }
                    content.post { render() }
                }
            })
        })
        addView(ui.hbox {
            addView(dayCircles(s.days, 26).apply { lp(0, WRAP, 1f) })
            addView(ui.pill(
                if (s.block) "Bloqueo total" else "Pausa larga",
                if (s.block) Palette.TERTIARY else Palette.PRIMARY,
                Palette.alpha(if (s.block) Palette.TERTIARY else Palette.PRIMARY, 0.14f),
                iconRes = if (s.block) R.drawable.ic_lock else R.drawable.ic_air, sp = 11f
            ))
        }.apply { lp(top = dp(14)) })
        addView(ui.hbox {
            background = rounded(Palette.CONTAINER, dp(14).toFloat())
            setPadding(dp(12), dp(8), dp(12), dp(8))
            addView(appIcons(s.apps))
            addView(ui.text("${s.apps.size} ${if (s.apps.size == 1) "app vigilada" else "apps vigiladas"}", 12.5f, Palette.ON_VARIANT).apply { lp(0, WRAP, 1f, start = dp(4)) })
            addView(ui.icon(R.drawable.ic_chevron_right, Palette.ON_VARIANT, 18))
        }.apply { lp(top = dp(12)) })
        if (!s.enabled) alpha = 0.6f
        onTap { startActivity(Intent(this@FocusSchedulesActivity, FocusEditActivity::class.java).putExtra(FocusEditActivity.EXTRA_ID, s.id)) }
    }
}

// =============================================================================
// Editor
// =============================================================================

class FocusEditActivity : FocusBaseActivity() {

    private var original: FocusSchedule? = null
    private lateinit var draft: FocusSchedule
    private var nameInput: EditText? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra(EXTRA_ID)
        original = id?.let { i -> FocusStore.load(this).firstOrNull { it.id == i } }
        draft = original?.copy(apps = original!!.apps.toMutableSet())
            ?: FocusSchedule(apps = AppMeta.ALL.filter { it.isInstalled(this) }.map { it.packageName }.toMutableSet())
        render()
    }

    override fun render() {
        nameInput?.let { draft.name = it.text?.toString().orEmpty().trim() }
        content.removeAllViews()
        topBar(if (original == null) "Nuevo horario" else "Editar horario",
            ui.secondaryButton("Guardar", R.drawable.ic_check, Palette.ON_PRIMARY, Palette.PRIMARY_CONTAINER) { save() }.apply {
                minimumHeight = dp(38); setPadding(dp(14), dp(7), dp(16), dp(7))
            })

        // Name
        content.addView(sectionLabel("Nombre de la franja"))
        nameInput = EditText(this).apply {
            setText(draft.name)
            hint = "Ej: Trabajo profundo"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setSingleLine()
            setTextColor(Palette.ON_SURFACE)
            setHintTextColor(Palette.OUTLINE)
            typeface = context.font(W.MEDIUM)
            textSize = 16f
            background = rounded(Palette.SURFACE_LOW, dp(18).toFloat())
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        content.addView(nameInput!!.apply { lp(bottom = dp(22)) })

        // Icon
        content.addView(sectionLabel("Icono representativo"))
        content.addView(ui.hbox {
            FocusSchedule.ICONS.forEachIndexed { i, res ->
                val sel = i == draft.icon
                addView(ui.vbox(Gravity.CENTER_HORIZONTAL) {
                    background = rounded(if (sel) Palette.alpha(Palette.PRIMARY_CONTAINER, 0.2f) else Palette.SURFACE_LOW, dp(18).toFloat(),
                        if (sel) Palette.alpha(Palette.PRIMARY, 0.4f) else null, dp(1))
                    setPadding(dp(4), dp(12), dp(4), dp(10))
                    addView(ui.icon(res, if (sel) Palette.PRIMARY else Palette.ON_VARIANT, 22))
                    addView(ui.text(FocusSchedule.ICON_LABELS[i], 11f, if (sel) Palette.PRIMARY else Palette.ON_VARIANT, W.MEDIUM).apply { lp(WRAP, WRAP, top = dp(6)) })
                    onTap {
                        val wasDefault = draft.name.isBlank() || draft.name in FocusSchedule.ICON_LABELS
                        draft.icon = i
                        if (wasDefault) { draft.name = FocusSchedule.ICON_LABELS[i]; nameInput?.setText(draft.name) }
                        render()
                    }
                }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { if (i > 0) marginStart = dp(6) })
            }
        }.apply { lp(bottom = dp(22)) })

        // Days
        content.addView(ui.hbox {
            addView(sectionLabel("Repetir días").apply { lp(0, WRAP, 1f) })
            val n = Integer.bitCount(draft.days)
            addView(ui.text("$n ${if (n == 1) "seleccionado" else "seleccionados"}", 12.5f, Palette.PRIMARY, W.MEDIUM).apply { lp(WRAP, WRAP, bottom = dp(10)) })
        })
        content.addView(ui.card(Palette.SURFACE_LOW, 22, 16) {
            addView(dayCircles(draft.days, 38) { d -> draft.days = draft.days xor (1 shl d); render() })
        }.apply { lp(bottom = dp(22)) })

        // Time
        content.addView(sectionLabel("Intervalo de tiempo"))
        content.addView(ui.hbox {
            addView(timeCard("Desde", draft.start) { draft.start = it; render() }.apply { lp(0, WRAP, 1f, end = dp(6)) })
            addView(timeCard("Hasta", draft.end) { draft.end = it; render() }.apply { lp(0, WRAP, 1f, start = dp(6)) })
        })
        val dur = ((draft.end - draft.start) + 1440) % 1440
        content.addView(ui.hbox(Gravity.CENTER) {
            background = rounded(Palette.SURFACE_LOW, dp(99).toFloat())
            setPadding(dp(14), dp(10), dp(14), dp(10))
            addView(ui.icon(R.drawable.ic_timelapse, Palette.PRIMARY, 16).apply { lp(dp(16), dp(16), end = dp(8)) })
            addView(ui.text(
                if (dur == 0) "Elige una hora de inicio y fin distintas"
                else "Duración total: ${StatsManager.formatMinutes(dur)}" + if (draft.end < draft.start) " · cruza la medianoche" else "",
                13f, Palette.ON_SURFACE, W.MEDIUM
            ))
        }.apply { lp(top = dp(10), bottom = dp(22)) })

        // Mode
        content.addView(sectionLabel("Nivel de fricción"))
        content.addView(modeCard(true, "Bloqueo total", "No podrás abrir las apps en esta franja. Cada intento te devuelve con calma al inicio.", Palette.TERTIARY, R.drawable.ic_lock))
        content.addView(modeCard(false, "Pausa larga", "Respiración guiada de 20 s y solo 5 minutos por apertura.", Palette.PRIMARY, R.drawable.ic_air).apply { lp(top = dp(10), bottom = dp(22)) })

        // Apps
        content.addView(sectionLabel("Apps que descansan"))
        content.addView(ui.card(Palette.SURFACE_LOW, 24, 16) {
            AppMeta.ALL.forEachIndexed { i, meta ->
                val installed = meta.isInstalled(this@FocusEditActivity)
                addView(ui.hbox {
                    setPadding(0, dp(6), 0, dp(6))
                    addView(ui.appIcon(meta, meta.brandColor, 36, 18, cornerDp = 12))
                    addView(ui.text(meta.name, 15f, if (installed) Palette.ON_SURFACE else Palette.OUTLINE, W.SEMIBOLD).apply { lp(0, WRAP, 1f, start = dp(12)) })
                    addView(ui.switch(meta.packageName in draft.apps, installed) { on ->
                        if (on) draft.apps.add(meta.packageName) else draft.apps.remove(meta.packageName)
                    })
                    if (!installed) alpha = 0.5f
                }.apply { if (i > 0) lp(top = dp(4)) })
            }
        }.apply { lp(bottom = dp(24)) })

        content.addView(ui.primaryButton("Guardar horario", leading = R.drawable.ic_check) { save() })
        if (original != null) {
            content.addView(ui.secondaryButton("Eliminar este horario", R.drawable.ic_delete, Palette.ERROR, Palette.SURFACE_LOW) {
                val o = original!!
                guarded("el horario de foco «${o.name}»", o.isActiveAt(LocalDateTime.now())) {
                    FocusStore.delete(this, o.id)
                    Toast.makeText(this, "Horario eliminado", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }.apply { lp(top = dp(10)) })
        }
    }

    private fun sectionLabel(text: String) =
        ui.text(text.uppercase(), 11.5f, Palette.ON_VARIANT, W.SEMIBOLD, letterSpacing = 0.08f).apply { lp(bottom = dp(10)) }

    private fun timeCard(label: String, minutes: Int, onPick: (Int) -> Unit) = ui.vbox {
        ripple(rounded(Palette.SURFACE_LOW, dp(22).toFloat()), dp(22).toFloat())
        setPadding(dp(16), dp(14), dp(16), dp(16))
        addView(ui.hbox {
            addView(ui.text(label.uppercase(), 11f, Palette.ON_VARIANT, W.SEMIBOLD, letterSpacing = 0.06f).apply { lp(0, WRAP, 1f) })
            addView(ui.icon(R.drawable.ic_schedule, Palette.PRIMARY, 16))
        })
        addView(ui.text(FocusSchedule.fmt(minutes), 32f, Palette.ON_SURFACE, W.BOLD).apply { lp(top = dp(6)) })
        onTap {
            TimePickerDialog(this@FocusEditActivity, { _, h, m -> onPick(h * 60 + m) }, minutes / 60, minutes % 60, true).show()
        }
    }

    private fun modeCard(block: Boolean, title: String, body: String, accent: Int, icon: Int): View {
        val sel = draft.block == block
        return ui.hbox(Gravity.TOP) {
            ripple(rounded(if (sel) Palette.alpha(accent, 0.10f) else Palette.SURFACE_LOW, dp(22).toFloat(),
                if (sel) Palette.alpha(accent, 0.5f) else null, dp(1)), dp(22).toFloat())
            setPadding(dp(16), dp(16), dp(16), dp(16))
            addView(ui.iconCircle(icon, accent, Palette.alpha(accent, 0.15f), 40, 20))
            addView(ui.vbox {
                addView(ui.text(title, 16f, if (sel) accent else Palette.ON_SURFACE, W.SEMIBOLD))
                addView(ui.small(body).apply { lp(top = dp(4)) })
            }.apply { lp(0, WRAP, 1f, start = dp(12), end = dp(8)) })
            addView(if (sel) ui.iconCircle(R.drawable.ic_check, Palette.ON_PRIMARY, accent, 22, 15)
            else View(this@FocusEditActivity).apply { background = rounded(0, dp(11).toFloat(), Palette.OUTLINE, dp(2)); layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)) })
            onTap { draft.block = block; render() }
        }
    }

    private fun save() {
        nameInput?.let { draft.name = it.text?.toString().orEmpty().trim() }
        if (draft.name.isBlank()) draft.name = FocusSchedule.ICON_LABELS.getOrElse(draft.icon) { "Foco" }
        when {
            draft.days == 0 -> { toast("Elige al menos un día"); return }
            draft.start == draft.end -> { toast("La hora de inicio y fin deben ser distintas"); return }
            draft.apps.isEmpty() -> { toast("Elige al menos una app"); return }
        }
        val o = original
        val now = LocalDateTime.now()
        // Weakening a window that is protecting you right now needs the mindful lock
        val weakens = o != null && o.isActiveAt(now) && (
            (o.block && !draft.block) || !draft.apps.containsAll(o.apps) || !draft.isActiveAt(now)
            )
        guarded("el horario de foco «${o?.name ?: draft.name}»", weakens) {
            FocusStore.upsert(this, draft)
            toast("Horario guardado")
            finish()
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    companion object {
        const val EXTRA_ID = "extra_schedule_id"
    }
}
