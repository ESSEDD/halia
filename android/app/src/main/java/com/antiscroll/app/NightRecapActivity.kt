package com.antiscroll.app

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.antiscroll.app.screens.HomeScreen
import com.antiscroll.app.ui.MATCH
import com.antiscroll.app.ui.OrbView
import com.antiscroll.app.ui.Palette
import com.antiscroll.app.ui.Ui
import com.antiscroll.app.ui.W
import com.antiscroll.app.ui.WRAP
import com.antiscroll.app.ui.lp
import com.antiscroll.app.ui.onTap
import com.antiscroll.app.ui.rounded

/** "Tu día en calma" — end-of-day recap opened from the serene notification or the dashboard. */
class NightRecapActivity : AppCompatActivity() {

    private val reflections = listOf(
        "«El scroll infinito solo promete lo que nunca entrega: plenitud. Deja que tu mente repose en lo que hoy ya fue suficiente.»",
        "«Lo que hoy no viste no te quitó nada. Lo que hoy viviste sin pantalla, te lo quedas.»",
        "«Tu atención es el regalo más valioso que tienes. Hoy decidiste a quién dárselo.»",
        "«El silencio también es contenido. Y es el único que descansa.»"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val ui = Ui(this)
        val prefs = PrefsManager(this)
        val stats = StatsManager(this)
        val today = stats.today()
        val yesterday = stats.lastDays(1, java.time.LocalDate.now().minusDays(1)).first()
        val goal = prefs.dailyGoalMinutes.coerceAtLeast(1)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Palette.SURFACE)
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val content = ui.vbox()
        scroll.addView(content, FrameLayout.LayoutParams(MATCH, WRAP))
        setContentView(scroll)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(ui.dp(20), bars.top + ui.dp(10), ui.dp(20), bars.bottom + ui.dp(20))
            insets
        }

        // Header
        content.addView(ui.hbox {
            addView(ui.iconCircle(R.drawable.ic_bedtime, Palette.PRIMARY, Palette.CONTAINER, 40, 20))
            addView(ui.text("RESUMEN NOCTURNO", 14f, Palette.ON_SURFACE, W.SEMIBOLD, letterSpacing = 0.06f).apply { lp(0, WRAP, 1f, start = ui.dp(12)) })
            addView(ui.iconCircle(R.drawable.ic_close, Palette.ON_SURFACE, Palette.CONTAINER, 40, 20).apply {
                onTap { finish() }
                contentDescription = "Cerrar"
            })
        }.apply { lp(bottom = ui.dp(24)) })

        content.addView(ui.hbox {
            addView(ui.pill("Notificación Serena · ${HomeScreen.fmt(if (prefs.nightModeEnabled) prefs.nightStartMinutes else 22 * 60 + 30)}",
                Palette.PRIMARY, Palette.HIGH, iconRes = R.drawable.ic_bedtime))
            addView(View(this@NightRecapActivity).apply { lp(0, 1, 1f) })
            addView(ui.pill("Ritmo Zen", Palette.ON_SURFACE, Palette.SURFACE_LOW, iconRes = R.drawable.ic_eco, sp = 11f))
        })
        content.addView(ui.text("Tu día en calma", 30f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(top = ui.dp(16)) })
        content.addView(ui.body("El ruido digital ha terminado por hoy. Reconoce tu presencia y prepárate para un descanso profundo.")
            .apply { lp(top = ui.dp(8), bottom = ui.dp(22)) })

        // Rescued time card
        val card = FrameLayout(this).apply {
            background = rounded(Palette.SURFACE_LOW, ui.dp(32).toFloat())
            clipToOutline = true
        }
        card.addView(OrbView(this).apply { alpha = 0.5f; startBreathing(5000L) },
            FrameLayout.LayoutParams(ui.dp(170), ui.dp(170), Gravity.TOP or Gravity.END).apply { topMargin = -ui.dp(20); marginEnd = -ui.dp(30) })
        card.addView(ui.vbox {
            setPadding(ui.dp(22), ui.dp(22), ui.dp(22), ui.dp(22))
            addView(ui.hbox {
                addView(ui.text("USO REAL HOY", 11.5f, Palette.PRIMARY, W.SEMIBOLD, letterSpacing = 0.06f).apply { lp(0, WRAP, 1f) })
                // Less real usage than yesterday is the good direction
                val delta = today.usedMinutes - yesterday.usedMinutes
                if (delta != 0 && yesterday.usedMinutes > 0) addView(ui.pill((if (delta > 0) "+" else "−") + StatsManager.formatMinutes(kotlin.math.abs(delta)) + " vs. ayer",
                    if (delta < 0) Palette.PRIMARY else Palette.TERTIARY, Palette.alpha(Palette.PRIMARY, 0.10f), sp = 11f))
            })
            addView(ui.hbox(Gravity.BOTTOM) {
                addView(ui.text(StatsManager.formatMinutes(today.usedMinutes), 40f, Palette.PRIMARY, W.BOLD, letterSpacing = -0.02f))
                addView(ui.text("en tus apps vigiladas", 15f, Palette.ON_VARIANT).apply { lp(WRAP, WRAP, start = ui.dp(8), bottom = ui.dp(6)) })
            }.apply { lp(top = ui.dp(10)) })
            val withinGoal = today.usedMinutes <= goal
            addView(ui.progress(today.usedMinutes / goal.toFloat(), 6,
                if (withinGoal) intArrayOf(Palette.PRIMARY, Palette.SECONDARY) else intArrayOf(Palette.TERTIARY, Palette.ERROR)).apply { lp(MATCH, ui.dp(6), top = ui.dp(16)) })
            addView(ui.hbox {
                addView(ui.text("Límite diario: $goal min", 12f, Palette.ON_VARIANT).apply { lp(0, WRAP, 1f) })
                addView(ui.text("${today.usedMinutes} min de uso real", 12f, if (withinGoal) Palette.ON_VARIANT else Palette.TERTIARY))
            }.apply { lp(top = ui.dp(8)) })
            addView(ui.body(
                when {
                    today.prompts == 0 && today.usedMinutes == 0 -> "Hoy no has abierto ninguna app vigilada. Un día tranquilo."
                    today.resists > 0 -> "Hoy elegiste salir ${today.resists} ${if (today.resists == 1) "vez" else "veces"} de ${today.prompts} aperturas. Cada una fue una decisión tuya."
                    else -> "Hoy entraste en todas las aperturas. Mañana, la próxima pausa es una nueva oportunidad."
                },
                Palette.ON_SURFACE
            ).apply { lp(top = ui.dp(18)) })
        }, FrameLayout.LayoutParams(MATCH, WRAP))
        content.addView(card.apply { lp(bottom = ui.dp(26)) })

        // Balance of the day
        content.addView(ui.hbox {
            addView(ui.headline("Equilibrio del día", 17f).apply { lp(0, WRAP, 1f) })
            addView(ui.text("Sin culpas ni prisa", 12.5f, Palette.PRIMARY, W.MEDIUM))
        }.apply { lp(bottom = ui.dp(12)) })
        val prompts = today.hours.sum()
        val closedPct = if (prompts > 0) today.resists * 100 / prompts else 0
        fun row(icon: Int, iconColor: Int, title: String, sub: String, value: Int, valueColor: Int) = ui.hbox {
            background = rounded(Palette.SURFACE_LOW, ui.dp(18).toFloat())
            setPadding(ui.dp(14), ui.dp(14), ui.dp(18), ui.dp(14))
            addView(ui.iconCircle(icon, iconColor, Palette.HIGH, 38, 20))
            addView(ui.vbox {
                addView(ui.text(title, 15f, Palette.ON_SURFACE, W.SEMIBOLD))
                addView(ui.small(sub).apply { lp(top = ui.dp(2)) })
            }.apply { lp(0, WRAP, 1f, start = ui.dp(14)) })
            addView(ui.text(value.toString(), 22f, valueColor, W.SEMIBOLD))
        }.apply { lp(bottom = ui.dp(10)) }
        content.addView(row(R.drawable.ic_self_improvement, Palette.PRIMARY, "Aperturas interceptadas",
            if (prompts > 0) "En el $closedPct% elegiste salir" else "Sin aperturas interceptadas hoy", prompts, Palette.PRIMARY))
        content.addView(row(R.drawable.ic_pause_circle, Palette.PRIMARY, "Bloqueos de Reels y scroll",
            "Toques en el escudo, scrolls cortados y cupos", today.blocks, Palette.PRIMARY))
        content.addView(row(R.drawable.ic_shield, Palette.TERTIARY, "Aperturas evitadas",
            "Veces que elegiste «Mejor lo dejo»", today.resists, Palette.TERTIARY))

        // Night shield
        content.addView(ui.card(Palette.SURFACE_LOW, 28, 20) {
            addView(ui.hbox {
                addView(ui.iconCircle(R.drawable.ic_shield_fill, Palette.PRIMARY, Palette.HIGH, 44, 22))
                addView(ui.vbox {
                    addView(ui.text("Escudo Nocturno ${if (prefs.nightModeEnabled) "en vigor" else "en pausa"}", 16f, Palette.ON_SURFACE, W.SEMIBOLD))
                    addView(ui.text("${HomeScreen.fmt(prefs.nightStartMinutes)} — ${HomeScreen.fmt(prefs.nightEndMinutes)}", 13f, Palette.PRIMARY, W.SEMIBOLD).apply { lp(top = ui.dp(2)) })
                }.apply { lp(0, WRAP, 1f, start = ui.dp(12)) })
                addView(if (prefs.nightModeEnabled) ui.pill("Activo", Palette.PRIMARY, Palette.alpha(Palette.PRIMARY, 0.10f), dotColor = Palette.PRIMARY)
                else ui.pill("Inactivo", Palette.ON_VARIANT, Palette.HIGH))
            }.apply { lp(bottom = ui.dp(14)) })
            addView(ui.hbox(Gravity.TOP) {
                addView(ui.icon(R.drawable.ic_hourglass_top, Palette.PRIMARY, 16).apply { lp(ui.dp(16), ui.dp(16), top = ui.dp(2)) })
                addView(ui.small(if (prefs.nightExtendedFriction) "Fricción ampliada a ${prefs.pauseSeconds * 2}s antes de abrir cualquier app vigilada." else "La pausa de ${prefs.pauseSeconds}s sigue activa durante la noche.")
                    .apply { lp(0, WRAP, 1f, start = ui.dp(10)) })
            }.apply { lp(bottom = ui.dp(8)) })
            addView(ui.hbox(Gravity.TOP) {
                addView(ui.icon(R.drawable.ic_visibility_off, Palette.PRIMARY, 16).apply { lp(ui.dp(16), ui.dp(16), top = ui.dp(2)) })
                addView(ui.small("Reels y Shorts permanecen tapados para cuidar tu melatonina.").apply { lp(0, WRAP, 1f, start = ui.dp(10)) })
            })
            if (!prefs.nightModeEnabled) {
                addView(ui.secondaryButton("Activar Escudo Nocturno", R.drawable.ic_dark_mode, Palette.PRIMARY, Palette.CONTAINER) {
                    prefs.nightModeEnabled = true
                    recreate()
                }.apply { lp(top = ui.dp(14)) })
            }
        }.apply { lp(top = ui.dp(14), bottom = ui.dp(16)) })

        // Reflection
        content.addView(ui.card(Palette.SURFACE_LOW, 28, 22) {
            addView(ui.hbox {
                addView(ui.icon(R.drawable.ic_format_quote, Palette.PRIMARY, 18))
                addView(ui.text("REFLEXIÓN DE CIERRE", 11.5f, Palette.PRIMARY, W.SEMIBOLD, letterSpacing = 0.08f).apply { lp(WRAP, WRAP, start = ui.dp(8)) })
            })
            val quote = reflections[java.time.LocalDate.now().dayOfYear % reflections.size]
            addView(ui.text(quote, 18f, Palette.ON_SURFACE, W.MEDIUM, lineSpacingSp = 7f).apply {
                setTypeface(typeface, android.graphics.Typeface.ITALIC)
                lp(top = ui.dp(14))
            })
        }.apply { lp(bottom = ui.dp(24)) })

        content.addView(ui.primaryButton("Dejar el móvil y descansar", leading = R.drawable.ic_bedtime) {
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
        })
        content.addView(ui.hbox(Gravity.CENTER) {
            addView(ui.icon(R.drawable.ic_lock, Palette.OUTLINE, 14).apply { lp(ui.dp(14), ui.dp(14), end = ui.dp(6)) })
            addView(ui.text(
                if (prefs.nightModeEnabled) "Halia cuidará de tu silencio hasta las ${HomeScreen.fmt(prefs.nightEndMinutes)} · 100% On-Device"
                else "100% On-Device · Ningún dato sale de tu móvil",
                12f, Palette.OUTLINE, gravity = Gravity.CENTER
            ))
        }.apply { lp(top = ui.dp(14)) })
    }
}
