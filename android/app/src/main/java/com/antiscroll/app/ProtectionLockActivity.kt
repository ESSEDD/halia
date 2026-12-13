package com.antiscroll.app

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.antiscroll.app.ui.BreathRingView
import com.antiscroll.app.ui.MATCH
import com.antiscroll.app.ui.Palette
import com.antiscroll.app.ui.Ui
import com.antiscroll.app.ui.W
import com.antiscroll.app.ui.WRAP
import com.antiscroll.app.ui.lp
import com.antiscroll.app.ui.onTap
import com.antiscroll.app.ui.ripple
import com.antiscroll.app.ui.rounded

/**
 * "Candado consciente": lowering a protection requires a 30-second mindful wait.
 * RESULT_OK only when the user waits it out and explicitly confirms.
 */
class ProtectionLockActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var ui: Ui
    private var remaining = LOCK_SECONDS
    private var secondsText: TextView? = null
    private var phaseText: TextView? = null
    private var disableButton: LinearLayout? = null
    private var disableLabel: TextView? = null
    private var unlocked = false

    private val patternTitles = listOf(
        "Frenar el scroll nocturno en la cama para descansar mejor y levantarme con energía.",
        "Dejar de abrir el móvil en piloto automático en cada micro-pausa.",
        "No volver a perder media hora en el carrusel infinito de Reels y Shorts.",
        "Dejar de procrastinar con estímulos rápidos cuando una tarea me cuesta."
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ui = Ui(this)
        val prefs = PrefsManager(this)
        val stats = StatsManager(this)
        val today = stats.today()
        val what = intent.getStringExtra(EXTRA_WHAT) ?: "tu protección"
        setResult(RESULT_CANCELED)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Palette.SURFACE)
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val content = ui.vbox(Gravity.CENTER_HORIZONTAL)
        scroll.addView(content, FrameLayout.LayoutParams(MATCH, WRAP))
        setContentView(scroll)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(ui.dp(20), bars.top + ui.dp(10), ui.dp(20), bars.bottom + ui.dp(16))
            insets
        }

        // Top bar
        content.addView(ui.hbox {
            addView(ui.iconCircle(R.drawable.ic_close, Palette.ON_SURFACE, Palette.CONTAINER, 40, 20).apply {
                onTap { keepProtection() }
                contentDescription = "Mantener protección y cerrar"
            })
            addView(ui.hbox {
                background = rounded(Palette.CONTAINER, ui.dp(99).toFloat())
                setPadding(ui.dp(12), ui.dp(7), ui.dp(14), ui.dp(7))
                addView(ui.icon(R.drawable.ic_shield_fill, Palette.PRIMARY, 14).apply { lp(ui.dp(14), ui.dp(14), end = ui.dp(6)) })
                addView(ui.text("CANDADO CONSCIENTE", 11f, Palette.PRIMARY, W.SEMIBOLD, letterSpacing = 0.08f))
                addView(ui.text("Fricción saludable", 11f, Palette.ON_VARIANT, W.MEDIUM).apply { lp(WRAP, WRAP, start = ui.dp(12)) })
            }.apply { lp(WRAP, WRAP, start = ui.dp(10)) })
        })

        // Lock icon
        val lockIcon = FrameLayout(this).apply {
            addView(ui.iconCircle(R.drawable.ic_lock, Palette.PRIMARY, Palette.CONTAINER, 64, 30), FrameLayout.LayoutParams(ui.dp(64), ui.dp(64), Gravity.CENTER))
            addView(ui.iconCircle(R.drawable.ic_shield_fill, Palette.ON_PRIMARY, Palette.PRIMARY, 24, 14),
                FrameLayout.LayoutParams(ui.dp(24), ui.dp(24), Gravity.BOTTOM or Gravity.END))
        }
        content.addView(lockIcon, LinearLayout.LayoutParams(ui.dp(72), ui.dp(72)).apply { topMargin = ui.dp(26) })

        content.addView(ui.text("¿Seguro que quieres bajar la guardia?", 24f, Palette.ON_SURFACE, W.SEMIBOLD, gravity = Gravity.CENTER, lineSpacingSp = 3f)
            .apply { lp(top = ui.dp(18)) })
        content.addView(ui.text(
            "Vas a desactivar $what. Esta pequeña pausa de $LOCK_SECONDS segundos no busca juzgarte, sino regalarte un instante para notar si es una elección o solo un hábito en piloto automático.",
            14.5f, Palette.ON_VARIANT, gravity = Gravity.CENTER, lineSpacingSp = 4f
        ).apply { lp(top = ui.dp(10)) })

        // Countdown ring
        val ringFrame = FrameLayout(this)
        val ring = BreathRingView(this)
        ringFrame.addView(ring, FrameLayout.LayoutParams(MATCH, MATCH))
        ringFrame.addView(ui.vbox(Gravity.CENTER) {
            secondsText = ui.text("${LOCK_SECONDS}s", 40f, Palette.ON_SURFACE, W.BOLD, gravity = Gravity.CENTER)
            addView(secondsText)
            phaseText = ui.text("INHALA CON CALMA…", 11.5f, Palette.PRIMARY, W.SEMIBOLD, letterSpacing = 0.1f, gravity = Gravity.CENTER).apply { lp(WRAP, WRAP, top = ui.dp(4)) }
            addView(phaseText)
            addView(ui.text("Pausa deliberada", 11f, Palette.OUTLINE, gravity = Gravity.CENTER).apply { lp(WRAP, WRAP, top = ui.dp(3)) })
        }, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
        content.addView(ringFrame, LinearLayout.LayoutParams(ui.dp(230), ui.dp(230)).apply { topMargin = ui.dp(18) })

        // What you're protecting
        val goal = prefs.dailyGoalMinutes
        content.addView(ui.card(Palette.SURFACE_LOW, 28, 18) {
            addView(ui.hbox {
                addView(ui.icon(R.drawable.ic_verified_user_fill, Palette.PRIMARY, 16).apply { lp(ui.dp(16), ui.dp(16), end = ui.dp(8)) })
                addView(ui.text("Lo que estás protegiendo hoy", 13.5f, Palette.ON_SURFACE, W.MEDIUM).apply { lp(0, WRAP, 1f) })
                addView(ui.pill("En tu dispositivo", Palette.PRIMARY, Palette.alpha(Palette.PRIMARY, 0.10f), sp = 10.5f))
            })
            addView(ui.hbox(Gravity.TOP) {
                addView(metric(stats.getTotalResists().toString(), "Aperturas\nevitadas").apply { lp(0, WRAP, 1f) })
                addView(metric(stats.getStreakDays(goal).let { if (it == 1) "1 día" else "$it días" }, "Dentro de\ntu meta").apply { lp(0, WRAP, 1f) })
                addView(metric(StatsManager.formatMinutes(today.usedMinutes), "Uso real\nhoy").apply { lp(0, WRAP, 1f) })
            }.apply { lp(top = ui.dp(16)) })
        }.apply { lp(top = ui.dp(22)) })

        // Personal motive
        val pattern = prefs.attentionPatterns.mapNotNull { it.toIntOrNull() }.minOrNull()
        val motive = pattern?.let { patternTitles.getOrNull(it) } ?: "Recuperar mi atención y mi tiempo para lo que de verdad importa."
        content.addView(ui.hbox(Gravity.TOP) {
            background = rounded(Palette.SURFACE_LOW, ui.dp(24).toFloat())
            setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16))
            addView(ui.iconCircle(R.drawable.ic_bedtime, Palette.TERTIARY, Palette.HIGH, 36, 18))
            addView(ui.vbox {
                addView(ui.text("TU MOTIVO PRINCIPAL", 11f, Palette.TERTIARY, W.SEMIBOLD, letterSpacing = 0.08f))
                addView(ui.text("“$motive”", 14.5f, Palette.ON_SURFACE, W.MEDIUM, lineSpacingSp = 4f).apply {
                    setTypeface(typeface, android.graphics.Typeface.ITALIC)
                    lp(top = ui.dp(6))
                })
            }.apply { lp(0, WRAP, 1f, start = ui.dp(12)) })
        }.apply { lp(top = ui.dp(12)) })

        content.addView(View(this).apply { lp(MATCH, 0, 1f) })

        // Actions
        content.addView(ui.primaryButton("Mantener mi protección", leading = R.drawable.ic_shield_fill) { keepProtection() }.apply { lp(top = ui.dp(22)) })
        disableLabel = ui.text("", 14f, Palette.ON_VARIANT, W.SEMIBOLD, gravity = Gravity.CENTER)
        disableButton = ui.hbox(Gravity.CENTER) {
            background = rounded(0, ui.dp(99).toFloat(), Palette.OUTLINE_VARIANT, ui.dp(1))
            minimumHeight = ui.dp(48)
            setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10))
            addView(disableLabel)
            onTap { if (unlocked) confirmDisable() }
            alpha = 0.45f
        }
        content.addView(disableButton!!.apply { lp(top = ui.dp(10)) })

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = keepProtection()
        })

        content.alpha = 0f
        content.animate().alpha(1f).setDuration(300L).setInterpolator(DecelerateInterpolator()).start()

        ring.animateProgress(LOCK_SECONDS * 1000L) { unlock() }
        startCountdown()
        schedulePhase(true)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun metric(value: String, label: String) = ui.vbox(Gravity.CENTER_HORIZONTAL) {
        addView(ui.text(value, 19f, Palette.PRIMARY, W.SEMIBOLD, gravity = Gravity.CENTER))
        addView(ui.text(label, 11f, Palette.ON_VARIANT, W.MEDIUM, gravity = Gravity.CENTER).apply { lp(WRAP, WRAP, top = ui.dp(4)) })
    }

    private fun startCountdown() {
        updateCountdownTexts()
        handler.postDelayed(object : Runnable {
            override fun run() {
                if (unlocked) return
                remaining = (remaining - 1).coerceAtLeast(0)
                updateCountdownTexts()
                if (remaining > 0) handler.postDelayed(this, 1000L)
            }
        }, 1000L)
    }

    private fun updateCountdownTexts() {
        secondsText?.text = "${remaining}s"
        disableLabel?.text = if (unlocked) "Desactivar igualmente" else "Desactivar igualmente (${remaining}s)"
    }

    private fun schedulePhase(inhale: Boolean) {
        phaseText?.text = if (inhale) "INHALA CON CALMA…" else "EXHALA CON CALMA…"
        handler.postDelayed({ schedulePhase(!inhale) }, 4000L)
    }

    private fun unlock() {
        unlocked = true
        remaining = 0
        updateCountdownTexts()
        secondsText?.apply {
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 30f)
            text = "Listo"
            requestLayout()
            (parent as? View)?.requestLayout()
        }
        disableButton?.apply {
            animate().alpha(1f).setDuration(250L).start()
            ripple(rounded(Palette.CONTAINER, ui.dp(99).toFloat(), Palette.OUTLINE_VARIANT, ui.dp(1)), ui.dp(99).toFloat())
        }
        disableLabel?.setTextColor(Palette.ON_SURFACE)
    }

    private fun keepProtection() {
        setResult(RESULT_CANCELED)
        finish()
    }

    private fun confirmDisable() {
        setResult(RESULT_OK)
        finish()
    }

    companion object {
        const val EXTRA_WHAT = "extra_what"
        const val LOCK_SECONDS = 30
    }
}
