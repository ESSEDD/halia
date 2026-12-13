package com.antiscroll.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.antiscroll.app.ui.AppMeta
import com.antiscroll.app.ui.MATCH
import com.antiscroll.app.ui.OrbView
import com.antiscroll.app.ui.Palette
import com.antiscroll.app.ui.Ui
import com.antiscroll.app.ui.W
import com.antiscroll.app.ui.WRAP
import com.antiscroll.app.ui.font
import com.antiscroll.app.ui.lp
import com.antiscroll.app.ui.onTap
import com.antiscroll.app.ui.ripple
import com.antiscroll.app.ui.rounded
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class OnboardingActivity : AppCompatActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var ui: Ui
    private val handler = Handler(Looper.getMainLooper())

    private var step = 0
    private lateinit var header: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var footer: LinearLayout
    private var nameInput: EditText? = null

    // Local, uncommitted choices
    private var userName = ""
    private val patterns = mutableSetOf<Int>()
    private val pauseOn = mutableMapOf<String, Boolean>()
    private val blockOn = mutableMapOf<String, Boolean>()
    private var pauseSeconds = 2
    private var tone = PrefsManager.TONE_EMPATHIC
    private var mantra = ""
    private var emergency = true

    private data class Pattern(val icon: Int, val title: String, val body: String, val profile: String)

    private val patternOptions = listOf(
        Pattern(R.drawable.ic_dark_mode, "El scroll nocturno en la cama", "Abrir redes a oscuras antes de dormir y perder 1 hora de descanso reparador.", "Descanso Protegido"),
        Pattern(R.drawable.ic_bolt, "Aperturas compulsivas en micro-pausas", "Mirar el móvil en ascensores, semáforos o descansos de 2 minutos sin pensar.", "Pausa Consciente"),
        Pattern(R.drawable.ic_smart_display, "Los agujeros negros de vídeo corto", "Entrar a buscar algo concreto y quedar atrapado en el carrusel infinito de Reels & Shorts.", "Cortafuegos de Bucle"),
        Pattern(R.drawable.ic_psychology_alt, "Procrastinación por fatiga mental", "Evadir una tarea densa buscando un estímulo rápido y artificial en redes sociales.", "Modo Selectivo")
    )

    private val notificationLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            prefs.sereneNotifications = granted
            NightSummary.schedule(this)
            render(animate = false)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        prefs = PrefsManager(this)
        ui = Ui(this)
        loadInitialChoices()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Palette.SURFACE)
        }
        header = ui.vbox()
        scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            isFillViewport = true
        }
        footer = ui.vbox(Gravity.CENTER_HORIZONTAL)
        root.addView(header, LinearLayout.LayoutParams(MATCH, WRAP))
        root.addView(scroll, LinearLayout.LayoutParams(MATCH, 0, 1f))
        root.addView(footer, LinearLayout.LayoutParams(MATCH, WRAP))
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            header.setPadding(ui.dp(20), bars.top + ui.dp(8), ui.dp(20), ui.dp(8))
            footer.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), bars.bottom + ui.dp(12))
            insets
        }

        step = savedInstanceState?.getInt("step") ?: 0
        render(animate = false)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    step > 0 -> goTo(step - 1)
                    prefs.onboardingCompleted -> {
                        // Redoing the guided setup: leave without changes, back to Tu Espacio
                        startActivity(Intent(this@OnboardingActivity, MainActivity::class.java))
                        finish()
                    }
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("step", step)
    }

    override fun onResume() {
        super.onResume()
        if (step == 4) render(animate = false)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun loadInitialChoices() {
        userName = prefs.userName
        patterns.addAll(prefs.attentionPatterns.mapNotNull { it.toIntOrNull() })
        if (patterns.isEmpty()) patterns.addAll(listOf(0, 1, 2))
        val redo = prefs.onboardingCompleted
        AppMeta.ALL.forEach { meta ->
            val installed = meta.isInstalled(this)
            pauseOn[meta.packageName] = installed && (if (redo) prefs.isTimePromptEnabled(meta.packageName) else true)
            blockOn[meta.packageName] = installed && (if (redo) prefs.isShortFormBlockingEnabled(meta.packageName) else true)
        }
        pauseSeconds = prefs.pauseSeconds
        tone = prefs.promptTone
        mantra = prefs.customMantra
        emergency = prefs.emergencyTolerance
    }

    // -------------------------------------------------------------------------
    // Navigation & chrome
    // -------------------------------------------------------------------------

    private fun goTo(target: Int) {
        captureName()
        step = target.coerceIn(0, 4)
        render(animate = true)
        scroll.scrollTo(0, 0)
    }

    private fun captureName() {
        nameInput?.let { userName = it.text?.toString().orEmpty().trim() }
    }

    private val stepNames = listOf("Bienvenida", "Diagnóstico", "Apps a proteger", "Tu pausa", "Activación")

    private fun render(animate: Boolean) {
        handler.removeCallbacksAndMessages(null)
        nameInput = null
        renderHeader()
        val content = ui.vbox().apply { setPadding(ui.dp(20), ui.dp(8), ui.dp(20), ui.dp(16)) }
        footer.removeAllViews()
        when (step) {
            0 -> stepWelcome(content)
            1 -> stepDiagnosis(content)
            2 -> stepApps(content)
            3 -> stepPause(content)
            4 -> stepPermissions(content)
        }
        scroll.removeAllViews()
        scroll.addView(content, FrameLayout.LayoutParams(MATCH, WRAP))
        if (animate) {
            content.alpha = 0f
            content.translationY = ui.dp(18).toFloat()
            content.animate().alpha(1f).translationY(0f).setDuration(300L).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun renderHeader() {
        header.removeAllViews()
        header.addView(ui.hbox {
            val back = ui.iconCircle(R.drawable.ic_arrow_back, Palette.ON_SURFACE, Palette.CONTAINER, 40, 20).apply {
                visibility = if (step > 0) View.VISIBLE else View.INVISIBLE
                onTap { goTo(step - 1) }
                contentDescription = "Volver atrás"
            }
            addView(back)
            addView(ui.text(
                if (step == 0) "PASO 1 DE 5 — BIENVENIDA" else "Paso ${step + 1} de 5 · ${stepNames[step]}",
                if (step == 0) 12f else 14f, if (step == 0) Palette.PRIMARY else Palette.ON_SURFACE,
                W.SEMIBOLD, letterSpacing = if (step == 0) 0.08f else 0f, gravity = Gravity.CENTER
            ).apply { lp(0, WRAP, 1f) })
            if (step == 1) {
                addView(ui.text("Saltar", 15f, Palette.ON_VARIANT, W.SEMIBOLD).apply {
                    setPadding(ui.dp(6), ui.dp(10), ui.dp(4), ui.dp(10))
                    onTap { goTo(2) }
                })
            } else {
                addView(ui.text("${(step + 1) * 20}%", 13f, Palette.ON_VARIANT, W.MEDIUM, gravity = Gravity.END).apply { lp(ui.dp(40), WRAP) })
            }
        })
        header.addView(ui.hbox {
            for (i in 0 until 5) {
                addView(View(this@OnboardingActivity).apply {
                    background = rounded(if (i <= step) Palette.PRIMARY else Palette.HIGHEST, ui.dp(3).toFloat())
                }, LinearLayout.LayoutParams(0, ui.dp(5), 1f).apply {
                    if (i > 0) marginStart = ui.dp(3)
                    if (i < 4) marginEnd = ui.dp(3)
                })
            }
        }.apply { lp(top = ui.dp(12)) })
    }

    private fun footerButton(text: String, caption: String?, captionIcon: Int? = R.drawable.ic_lock, onClick: () -> Unit) {
        footer.addView(ui.primaryButton(text, trailing = R.drawable.ic_arrow_forward) { onClick() })
        if (caption != null) {
            footer.addView(ui.hbox(Gravity.CENTER) {
                if (captionIcon != null) addView(ui.icon(captionIcon, Palette.ON_VARIANT, 14).apply { lp(ui.dp(14), ui.dp(14), end = ui.dp(6)) })
                addView(ui.text(caption, 12.5f, Palette.ON_VARIANT, W.MEDIUM))
            }.apply { lp(WRAP, WRAP, top = ui.dp(12)) })
        }
    }

    private fun kickerPill(text: String, icon: Int? = null) = ui.pill(text, Palette.PRIMARY, Palette.HIGH, dotColor = if (icon == null) Palette.PRIMARY else null, iconRes = icon, sp = 12f)

    // -------------------------------------------------------------------------
    // Step 1 · Welcome
    // -------------------------------------------------------------------------

    private fun stepWelcome(c: LinearLayout) {
        val orbCard = FrameLayout(this).apply { background = rounded(Palette.SURFACE_LOW, ui.dp(36).toFloat()) }
        val orbArea = FrameLayout(this)
        val orb = OrbView(this)
        orbArea.addView(orb, FrameLayout.LayoutParams(MATCH, MATCH))
        val phase = ui.text("INHALA", 13f, Palette.PRIMARY, W.SEMIBOLD, letterSpacing = 0.14f)
        orbArea.addView(ui.vbox(Gravity.CENTER) {
            addView(ui.icon(R.drawable.ic_spa, Palette.PRIMARY, 34))
            addView(phase.apply { lp(WRAP, WRAP, top = ui.dp(10)) })
        }, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
        orb.onPhase = { inhale -> phase.text = if (inhale) "INHALA" else "EXHALA" }
        orb.startBreathing(4000L)
        orbCard.addView(ui.vbox(Gravity.CENTER_HORIZONTAL) {
            setPadding(0, ui.dp(16), 0, ui.dp(20))
            addView(orbArea, LinearLayout.LayoutParams(ui.dp(230), ui.dp(230)))
            addView(ui.text(
                android.text.SpannableStringBuilder("Suelta la urgencia… ").apply {
                    val s = length
                    append("reencuentra tu ritmo")
                    setSpan(android.text.style.ForegroundColorSpan(Palette.PRIMARY), s, length, 0)
                }, 13.5f, Palette.ON_VARIANT, W.MEDIUM, gravity = Gravity.CENTER
            ).apply { lp(WRAP, WRAP, top = ui.dp(8)) })
        }, FrameLayout.LayoutParams(MATCH, WRAP))
        c.addView(orbCard.apply { lp(top = ui.dp(8)) })

        c.addView(ui.text("Recupera tu atención sin aislarte del mundo", 31f, Palette.ON_SURFACE, W.SEMIBOLD, lineSpacingSp = 3f).apply { lp(top = ui.dp(24)) })
        c.addView(ui.body("Halia no es un bloqueador agresivo ni te juzga. Es una pausa serena de unos segundos entre el impulso automático y tu decisión consciente.", sp = 15f).apply { lp(top = ui.dp(10)) })
        c.addView(com.antiscroll.app.ui.FlowLayout(this, ui.dp(8), ui.dp(8)).apply {
            addView(ui.pill("🌱  Cero culpa", Palette.ON_SURFACE, Palette.CONTAINER, sp = 12.5f))
            addView(ui.pill("🛡️  Bloqueo quirúrgico de Reels", Palette.ON_SURFACE, Palette.CONTAINER, sp = 12.5f))
            addView(ui.pill("🔒  100% Offline y Privado", Palette.PRIMARY, Palette.CONTAINER, sp = 12.5f))
        }.apply { lp(top = ui.dp(16)) })

        c.addView(ui.vbox {
            background = rounded(Palette.SURFACE_LOW, ui.dp(20).toFloat())
            setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(14))
            addView(ui.hbox {
                addView(ui.text("¿Cómo quieres que te llamemos?", 14f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(0, WRAP, 1f) })
                addView(ui.text("Opcional", 12f, Palette.ON_VARIANT))
            })
            val input = EditText(this@OnboardingActivity).apply {
                setText(userName)
                hint = "Tu nombre (opcional)"
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
                setSingleLine()
                setTextColor(Palette.ON_SURFACE)
                setHintTextColor(Palette.OUTLINE)
                typeface = context.font(W.MEDIUM)
                textSize = 15f
                background = rounded(Palette.SURFACE_LOWEST, ui.dp(99).toFloat())
                setPadding(ui.dp(18), ui.dp(14), ui.dp(18), ui.dp(14))
            }
            nameInput = input
            addView(input.apply { lp(top = ui.dp(12)) })
            addView(ui.hbox {
                addView(ui.icon(R.drawable.ic_verified_user_fill, Palette.PRIMARY, 14).apply { lp(ui.dp(14), ui.dp(14), end = ui.dp(6)) })
                addView(ui.text("Se guarda solo en tu móvil", 12f, Palette.ON_VARIANT))
            }.apply { lp(top = ui.dp(10)) })
        }.apply { lp(top = ui.dp(22)) })

        footer.addView(ui.primaryButton("Comenzar diagnóstico (2 min)", trailing = R.drawable.ic_arrow_forward) { goTo(1) })
        footer.addView(ui.text("O configurar manualmente", 14f, Palette.ON_SURFACE, W.MEDIUM, gravity = Gravity.CENTER).apply {
            setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(4))
            lp(WRAP, WRAP, top = ui.dp(2))
            onTap { goTo(2) }
        })
    }

    // -------------------------------------------------------------------------
    // Step 2 · Diagnosis
    // -------------------------------------------------------------------------

    private fun stepDiagnosis(c: LinearLayout) {
        c.addView(kickerPill("Cero juicios · Reflexión personal").apply { lp(WRAP, WRAP, top = ui.dp(10)) })
        c.addView(ui.text("¿Dónde sientes que tu atención se dispersa más?", 22f, Palette.ON_SURFACE, W.SEMIBOLD, lineSpacingSp = 3f).apply { lp(top = ui.dp(16)) })
        c.addView(ui.body("Halia no prohíbe nada. Solo coloca un instante de serenidad antes del acto reflejo. Selecciona lo que resuene contigo:", sp = 15f).apply { lp(top = ui.dp(10), bottom = ui.dp(20)) })

        val list = ui.vbox()
        fun renderOptions() {
            list.removeAllViews()
            patternOptions.forEachIndexed { i, p ->
                val sel = i in patterns
                list.addView(ui.hbox(Gravity.TOP) {
                    ripple(
                        rounded(if (sel) Palette.SURFACE_LOW else Palette.alpha(Palette.SURFACE_LOW, 0.55f), ui.dp(20).toFloat(),
                            if (sel) Palette.alpha(Palette.PRIMARY, 0.35f) else null, ui.dp(1)),
                        ui.dp(20).toFloat()
                    )
                    setPadding(ui.dp(16), ui.dp(18), ui.dp(16), ui.dp(18))
                    addView(ui.iconCircle(p.icon, if (sel) Palette.PRIMARY else Palette.OUTLINE, Palette.HIGH, 40, 20))
                    addView(ui.vbox {
                        addView(ui.text(p.title, 16f, if (sel) Palette.ON_SURFACE else Palette.ON_VARIANT, W.SEMIBOLD, lineSpacingSp = 3f))
                        addView(ui.small(p.body).apply { lp(top = ui.dp(4)) })
                    }.apply { lp(0, WRAP, 1f, start = ui.dp(14), end = ui.dp(10)) })
                    addView(
                        if (sel) ui.iconCircle(R.drawable.ic_check, Palette.ON_PRIMARY, Palette.PRIMARY, 26, 18)
                        else View(this@OnboardingActivity).apply {
                            background = rounded(Palette.HIGHEST, ui.dp(13).toFloat())
                            layoutParams = LinearLayout.LayoutParams(ui.dp(26), ui.dp(26))
                        }
                    )
                    if (!sel) alpha = 0.8f
                    onTap {
                        if (sel) patterns.remove(i) else patterns.add(i)
                        renderOptions()
                    }
                }.apply { lp(bottom = ui.dp(12)) })
            }
        }
        renderOptions()
        c.addView(list)

        c.addView(ui.hbox(Gravity.TOP) {
            background = rounded(Palette.SURFACE_LOW, ui.dp(18).toFloat())
            setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16))
            addView(ui.iconCircle(R.drawable.ic_lightbulb, Palette.TERTIARY, Palette.HIGH, 34, 18))
            addView(ui.text(
                android.text.SpannableStringBuilder("Dato sereno: ").apply {
                    setSpan(android.text.style.ForegroundColorSpan(Palette.TERTIARY), 0, length, 0)
                    append("7 de cada 10 aperturas son reflejos motores involuntarios, no elecciones conscientes.")
                }, 13.5f, Palette.ON_SURFACE, lineSpacingSp = 4f
            ).apply { lp(0, WRAP, 1f, start = ui.dp(12)) })
        }.apply { lp(top = ui.dp(8)) })

        footerButton("Continuar al Paso 3", "Podrás ajustar esto en cualquier momento") { goTo(2) }
    }

    // -------------------------------------------------------------------------
    // Step 3 · Apps
    // -------------------------------------------------------------------------

    private fun stepApps(c: LinearLayout) {
        c.addView(kickerPill("Bloqueo Quirúrgico vs Pausa Consciente", R.drawable.ic_tune).apply { lp(WRAP, WRAP, top = ui.dp(10)) })
        c.addView(ui.text("¿Qué aplicaciones deseas supervisar con calma?", 30f, Palette.ON_SURFACE, W.SEMIBOLD, lineSpacingSp = 3f).apply { lp(top = ui.dp(16)) })
        c.addView(ui.body("Filtramos el veneno sin tocar la utilidad: oculta Reels y Shorts pero conserva mensajes directos y búsquedas útiles.", sp = 15f).apply { lp(top = ui.dp(10), bottom = ui.dp(20)) })

        AppMeta.ALL.sortedByDescending { it.isInstalled(this) }.forEach { meta ->
            val installed = meta.isInstalled(this)
            val isTikTok = AppTargets.isTikTok(meta.packageName)
            c.addView(ui.card(Palette.SURFACE_LOW, 32, 22) {
                addView(ui.hbox {
                    addView(ui.appIcon(meta, meta.brandColor, 48, 24, cornerDp = 16))
                    addView(ui.vbox {
                        addView(ui.hbox {
                            addView(ui.text(meta.name, 19f, Palette.ON_SURFACE, W.SEMIBOLD))
                            when {
                                !installed -> addView(ui.pill("No instalada", Palette.OUTLINE, Palette.HIGH, sp = 10.5f).apply { lp(WRAP, WRAP, start = ui.dp(8)) })
                                meta.packageName == AppTargets.INSTAGRAM -> addView(ui.pill("Recomendado", Palette.PRIMARY, Palette.alpha(Palette.PRIMARY, 0.10f), sp = 10.5f).apply { lp(WRAP, WRAP, start = ui.dp(8)) })
                            }
                        })
                        addView(ui.small(meta.company).apply { lp(top = ui.dp(2)) })
                    }.apply { lp(0, WRAP, 1f, start = ui.dp(14)) })
                }.apply { lp(bottom = ui.dp(18)) })
                val (pauseRow, _) = ui.toggleRow(
                    if (meta.packageName == AppTargets.INSTAGRAM) "Pausa consciente de ${pauseSeconds}s antes de abrir" else meta.pauseTitle,
                    meta.pauseSubtitle, pauseOn[meta.packageName] == true, installed
                ) { pauseOn[meta.packageName] = it }
                addView(pauseRow)
                if (meta.kind == AppMeta.Kind.SHORTS) {
                    val (blockRow, _) = ui.toggleRow(meta.blockTitle, meta.blockSubtitle, blockOn[meta.packageName] == true, installed,
                        subtitleColor = Palette.PRIMARY, trailingTitleIcon = R.drawable.ic_shield) { blockOn[meta.packageName] = it }
                    addView(blockRow.apply { lp(top = ui.dp(16)) })
                }
                if (!installed) addView(ui.small("No se detectó esta app en tu dispositivo.").apply { lp(top = ui.dp(12)) })
            }.apply { lp(bottom = ui.dp(14)) })
        }

        c.addView(ui.hbox(Gravity.TOP) {
            background = rounded(Palette.SURFACE_LOWEST, ui.dp(20).toFloat())
            setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16))
            addView(ui.icon(R.drawable.ic_lock, Palette.PRIMARY, 20))
            addView(ui.small("Todo se procesa en el chip de tu móvil vía Accessibility Service. Cero datos enviados al exterior.")
                .apply { lp(0, WRAP, 1f, start = ui.dp(12)) })
        }.apply { lp(top = ui.dp(6)) })

        footerButton("Confirmar y calibrar pausas", "No bloqueamos tus llamadas ni mensajería prioritaria", R.drawable.ic_verified_user_fill) { goTo(3) }
    }

    // -------------------------------------------------------------------------
    // Step 4 · Pause calibration
    // -------------------------------------------------------------------------

    private fun stepPause(c: LinearLayout) {
        c.addView(kickerPill("Fricción Sensorial Amable", R.drawable.ic_spa_fill).apply { lp(WRAP, WRAP, top = ui.dp(10)) })
        c.addView(ui.text("Diseña tu instante de oxígeno", 30f, Palette.ON_SURFACE, W.SEMIBOLD, lineSpacingSp = 3f).apply { lp(top = ui.dp(16)) })
        c.addView(ui.body("El latido previo a la apertura. Elige el tiempo que necesita tu mente para volver al presente antes de que se ejecute la app.", sp = 15f).apply { lp(top = ui.dp(10), bottom = ui.dp(20)) })

        // Interactive preview
        val preview = ui.vbox(Gravity.CENTER_HORIZONTAL) {
            background = rounded(Palette.SURFACE_LOW, ui.dp(32).toFloat())
            setPadding(ui.dp(20), ui.dp(18), ui.dp(20), ui.dp(22))
        }
        preview.addView(ui.hbox {
            addView(ui.pill("Vista previa interactiva", Palette.PRIMARY, Palette.HIGH, dotColor = Palette.PRIMARY, sp = 11.5f))
            addView(View(this@OnboardingActivity).apply { lp(0, 1, 1f) })
            addView(ui.text("Ritmo: ${pauseSeconds}.0s", 13f, Palette.ON_SURFACE, W.MEDIUM))
        })
        val orbArea = FrameLayout(this)
        val orb = OrbView(this).apply { coreColor = Palette.PRIMARY_CONTAINER; minScale = 0.7f }
        orbArea.addView(orb, FrameLayout.LayoutParams(MATCH, MATCH))
        orbArea.addView(ui.icon(R.drawable.ic_air, Palette.ON_PRIMARY, 30).apply {
            layoutParams = FrameLayout.LayoutParams(ui.dp(30), ui.dp(30), Gravity.CENTER)
        })
        preview.addView(orbArea, LinearLayout.LayoutParams(ui.dp(220), ui.dp(220)).apply { topMargin = ui.dp(8) })
        val phase = ui.text("Inhala lentamente…", 19f, Palette.ON_SURFACE, W.SEMIBOLD, gravity = Gravity.CENTER)
        preview.addView(phase)
        preview.addView(ui.text("“¿Esta apertura es una elección consciente o un impulso?”", 12.5f, Palette.ON_VARIANT, W.MEDIUM, gravity = Gravity.CENTER).apply { lp(top = ui.dp(6)) })
        orb.onPhase = { inhale -> phase.text = if (inhale) "Inhala lentamente…" else "Exhala despacio…" }
        orb.startBreathing(pauseSeconds * 1000L)
        c.addView(preview.apply { lp(bottom = ui.dp(24)) })

        // Duration list
        c.addView(ui.hbox {
            addView(ui.text("Duración de la pausa", 15f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(0, WRAP, 1f) })
            addView(ui.text("Micro-hábito", 13f, Palette.PRIMARY, W.MEDIUM))
        }.apply { lp(bottom = ui.dp(10)) })
        val durations = listOf(
            Triple(2, "2 segundos — Recomendado", "Rápida disipación del reflejo compulsivo. Ideal para comenzar sin frustración."),
            Triple(4, "4 segundos — Reflexivo", "Espacio para una respiración consciente completa diafragmática."),
            Triple(6, "6 segundos — Zen Profundo", "Máxima claridad mental. Ideal para pausas nocturnas o sesiones de estudio.")
        )
        durations.forEach { (sec, title, body) ->
            val sel = sec == pauseSeconds
            c.addView(ui.hbox(Gravity.TOP) {
                ripple(rounded(if (sel) Palette.CONTAINER else Palette.SURFACE_LOW, ui.dp(18).toFloat(),
                    if (sel) Palette.alpha(Palette.PRIMARY, 0.3f) else null, ui.dp(1)), ui.dp(18).toFloat())
                setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16))
                addView(radio(sel).apply { lp(ui.dp(22), ui.dp(22), top = ui.dp(1)) })
                addView(ui.vbox {
                    addView(ui.hbox {
                        addView(ui.text(title, 15.5f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(0, WRAP, 1f) })
                        if (sec == 2) addView(ui.pill("Suave", Palette.PRIMARY, Palette.alpha(Palette.PRIMARY, 0.10f), sp = 10.5f))
                    })
                    addView(ui.small(body).apply { lp(top = ui.dp(4)) })
                }.apply { lp(0, WRAP, 1f, start = ui.dp(14)) })
                onTap { pauseSeconds = sec; render(animate = false) }
            }.apply { lp(bottom = ui.dp(8)) })
        }

        // Tone
        c.addView(ui.card(Palette.SURFACE_LOW, 28, 18) {
            addView(ui.text("Mensaje en pantalla durante la pausa", 15f, Palette.ON_SURFACE, W.SEMIBOLD))
            addView(ui.small("Palabras que calman el circuito de dopamina antes del desbloqueo:").apply { lp(top = ui.dp(4), bottom = ui.dp(12)) })
            listOf("Empático y sereno", "Directo y claro", if (mantra.isNotBlank()) "Personalizado: “$mantra”" else "Personalizado (Mantra propio)")
                .forEachIndexed { i, label ->
                    val sel = i == tone
                    addView(ui.hbox {
                        ripple(rounded(if (sel) Palette.CONTAINER else Palette.SURFACE_LOW, ui.dp(14).toFloat()), ui.dp(14).toFloat())
                        setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
                        addView(ui.text(label, 14f, if (sel) Palette.PRIMARY else Palette.ON_SURFACE, W.MEDIUM, maxLines = 1).apply { lp(0, WRAP, 1f, end = ui.dp(8)) })
                        addView(radio(sel).apply { lp(ui.dp(20), ui.dp(20)) })
                        onTap {
                            if (i == PrefsManager.TONE_CUSTOM) askMantra() else { tone = i; render(animate = false) }
                        }
                    }.apply { lp(bottom = ui.dp(6)) })
                }
        }.apply { lp(top = ui.dp(16), bottom = ui.dp(16)) })

        // Emergency
        c.addView(ui.hbox(Gravity.TOP) {
            background = rounded(Palette.SURFACE_LOW, ui.dp(28).toFloat())
            setPadding(ui.dp(18), ui.dp(18), ui.dp(18), ui.dp(18))
            addView(ui.iconCircle(R.drawable.ic_bolt, Palette.TERTIARY, Palette.alpha(Palette.TERTIARY, 0.15f), 34, 18))
            addView(ui.vbox {
                addView(ui.text("Tolerancia de emergencia", 15f, Palette.ON_SURFACE, W.SEMIBOLD))
                addView(ui.small("Acceso instantáneo de 1 toque si tienes prisa real o urgencia laboral. Sin culpas ni penalizaciones.").apply { lp(top = ui.dp(3)) })
            }.apply { lp(0, WRAP, 1f, start = ui.dp(12), end = ui.dp(10)) })
            addView(ui.switch(emergency) { emergency = it })
        })

        footerButton("Guardar ritmo y continuar", "100% privado y procesado localmente en tu teléfono", R.drawable.ic_verified_user_fill) { goTo(4) }
    }

    private fun radio(selected: Boolean): View =
        if (selected) ui.iconCircle(R.drawable.ic_check, Palette.ON_PRIMARY, Palette.PRIMARY, 22, 15)
        else View(this).apply { background = rounded(0, ui.dp(11).toFloat(), Palette.OUTLINE, ui.dp(2)) }

    private fun askMantra() {
        val input = EditText(this).apply {
            setText(mantra)
            hint = "Ej: Mi tiempo vale más que un scroll"
            setTextColor(Palette.ON_SURFACE)
            setHintTextColor(Palette.OUTLINE)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Tu mantra propio")
            .setView(FrameLayout(this).apply { setPadding(ui.dp(22), ui.dp(8), ui.dp(22), 0); addView(input) })
            .setPositiveButton("Guardar") { _, _ ->
                val text = input.text?.toString().orEmpty().trim()
                if (text.isNotEmpty()) {
                    mantra = text
                    tone = PrefsManager.TONE_CUSTOM
                }
                render(animate = false)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // -------------------------------------------------------------------------
    // Step 5 · Permissions
    // -------------------------------------------------------------------------

    private fun stepPermissions(c: LinearLayout) {
        val acc = Perms.isAccessibilityEnabled(this)
        val ovl = Perms.canDrawOverlays(this)
        c.gravity = Gravity.CENTER_HORIZONTAL
        c.addView(ui.iconCircle(R.drawable.ic_verified_user_fill, Palette.ON_PRIMARY, Palette.PRIMARY_CONTAINER, 60, 30).apply {
            background = rounded(Palette.PRIMARY_CONTAINER, ui.dp(30).toFloat(), Palette.alpha(Palette.PRIMARY, 0.25f), ui.dp(6))
            lp(ui.dp(60), ui.dp(60), top = ui.dp(12))
        })
        c.addView(ui.text("Último paso: Concede el escudo a tu móvil", 28f, Palette.ON_SURFACE, W.SEMIBOLD, gravity = Gravity.CENTER, lineSpacingSp = 3f).apply { lp(top = ui.dp(16)) })
        c.addView(ui.text("Para interceptar el scroll y neutralizar Reels sin tocar tus datos privados, Halia necesita 2 permisos estándar del sistema Android:",
            14.5f, Palette.ON_VARIANT, gravity = Gravity.CENTER, lineSpacingSp = 4f).apply { lp(top = ui.dp(10), bottom = ui.dp(22)) })

        c.addView(permissionCard(
            1, R.drawable.ic_touch_app, R.drawable.ic_shield_fill, "Servicio de Accesibilidad",
            "Detecta cuándo se abre Instagram, YouTube, TikTok, X o Reddit para mostrar la pausa, tapar el botón de Reels/Shorts y contar tu tiempo de sesión.",
            "Habilitar en Ajustes de Android", R.drawable.ic_settings,
            "Nunca lee contraseñas, mensajes privados ni datos bancarios.", acc
        ) { Perms.openAccessibilitySettings(this) }.apply { lp(bottom = ui.dp(14)) })

        c.addView(permissionCard(
            2, R.drawable.ic_layers, R.drawable.ic_visibility, "Superposición (Overlay)",
            "Permite proyectar el escudo sobre Reels/Shorts y la línea sutil de permanencia encima de tus apps.",
            "Conceder permiso de pantalla", R.drawable.ic_open_in_new,
            "Solo se muestra mientras usas una app vigilada.", ovl
        ) { Perms.openOverlaySettings(this) }.apply { lp(bottom = ui.dp(14)) })

        val notifOn = prefs.sereneNotifications && Perms.notificationsGranted(this)
        c.addView(ui.hbox(Gravity.TOP) {
            background = rounded(Palette.SURFACE_LOW, ui.dp(28).toFloat())
            setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(20))
            addView(ui.icon(R.drawable.ic_dark_mode, Palette.TERTIARY, 22).apply { lp(ui.dp(22), ui.dp(22), top = ui.dp(2)) })
            addView(ui.vbox {
                addView(ui.hbox {
                    addView(ui.text("Notificaciones Serenas", 17f, Palette.ON_SURFACE, W.SEMIBOLD))
                    addView(ui.pill("Opcional", Palette.ON_VARIANT, Palette.HIGH, sp = 10.5f).apply { lp(WRAP, WRAP, start = ui.dp(8)) })
                })
                addView(ui.small("Un resumen suave al final del día sin vibraciones bruscas ni sonidos invasivos.").apply { lp(top = ui.dp(4)) })
            }.apply { lp(0, WRAP, 1f, start = ui.dp(12), end = ui.dp(10)) })
            addView(ui.switch(notifOn) { on ->
                if (on) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Perms.notificationsGranted(this@OnboardingActivity)) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        prefs.sereneNotifications = true
                        NightSummary.schedule(this@OnboardingActivity)
                    }
                } else {
                    prefs.sereneNotifications = false
                    NightSummary.schedule(this@OnboardingActivity)
                }
            })
        }.apply { lp(bottom = ui.dp(14)) })

        c.addView(ui.vbox {
            background = rounded(Palette.SURFACE_LOWEST, ui.dp(28).toFloat(), Palette.alpha(Palette.OUTLINE_VARIANT, 0.5f), ui.dp(1))
            setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(20))
            addView(ui.hbox {
                addView(ui.icon(R.drawable.ic_verified_user_fill, Palette.PRIMARY, 18).apply { lp(ui.dp(18), ui.dp(18), end = ui.dp(8)) })
                addView(ui.text("Compromiso de Privacidad 100% Local", 15f, Palette.PRIMARY, W.SEMIBOLD))
            })
            addView(ui.small("Halia NO tiene permiso de conexión a Internet en su manifiesto de Android. Es técnicamente imposible que tus hábitos, pulsaciones o contenidos salgan de este teléfono.")
                .apply { lp(top = ui.dp(10)) })
            addView(ui.hbox {
                listOf(R.drawable.ic_cloud_off to "Sin Nube", R.drawable.ic_lock to "Cifrado Local", R.drawable.ic_verified_user_fill to "Código Transparente").forEach { (ic, t) ->
                    addView(ui.hbox {
                        addView(ui.icon(ic, Palette.PRIMARY, 16).apply { lp(ui.dp(16), ui.dp(16), end = ui.dp(6)) })
                        addView(ui.text(t, 12f, Palette.ON_SURFACE, W.MEDIUM))
                    }.apply { lp(0, WRAP, 1f) })
                }
            }.apply { lp(top = ui.dp(14)) })
        })

        footer.addView(ui.primaryButton("Activar Halia y entrar a Tu Espacio") { finishOnboarding() })
        footer.addView(ui.hbox(Gravity.CENTER) {
            addView(View(this@OnboardingActivity).apply {
                background = rounded(if (acc && ovl) Palette.PRIMARY else Palette.TERTIARY, ui.dp(3).toFloat())
            }, LinearLayout.LayoutParams(ui.dp(6), ui.dp(6)).apply { marginEnd = ui.dp(8) })
            addView(ui.text(
                if (acc && ovl) "Listo para acompañarte en tu ritmo diario" else "Puedes concederlos después desde Tu Espacio",
                12.5f, Palette.ON_VARIANT, W.MEDIUM
            ))
        }.apply { lp(WRAP, WRAP, top = ui.dp(12)) })
    }

    private fun permissionCard(
        index: Int, icon: Int, cornerIcon: Int, title: String, body: String,
        action: String, actionIcon: Int, note: String, granted: Boolean, open: () -> Unit
    ): View = ui.card(Palette.SURFACE_LOW, 28, 20, if (granted) Palette.alpha(Palette.PRIMARY, 0.35f) else null) {
        addView(ui.hbox(Gravity.TOP) {
            addView(ui.iconCircle(icon, Palette.ON_SURFACE, Palette.HIGH, 40, 20))
            addView(ui.vbox {
                addView(ui.text("PERMISO ESENCIAL $index", 11.5f, Palette.PRIMARY, W.SEMIBOLD, letterSpacing = 0.06f))
                addView(ui.text(title, 19f, Palette.ON_SURFACE, W.SEMIBOLD).apply { lp(top = ui.dp(3)) })
            }.apply { lp(0, WRAP, 1f, start = ui.dp(12)) })
            addView(ui.icon(if (granted) R.drawable.ic_check_circle_fill else cornerIcon, Palette.PRIMARY, 20))
        })
        addView(ui.small(body).apply { lp(top = ui.dp(12)) })
        if (granted) {
            addView(ui.hbox(Gravity.CENTER) {
                background = rounded(Palette.alpha(Palette.PRIMARY, 0.12f), ui.dp(99).toFloat())
                minimumHeight = ui.dp(50)
                addView(ui.icon(R.drawable.ic_check_circle_fill, Palette.PRIMARY, 20).apply { lp(ui.dp(20), ui.dp(20), end = ui.dp(8)) })
                addView(ui.text("Concedido", 15f, Palette.PRIMARY, W.SEMIBOLD))
            }.apply { lp(top = ui.dp(16)) })
        } else {
            addView(ui.hbox {
                ripple(rounded(if (index == 1) Palette.PRIMARY else Palette.PRIMARY_CONTAINER, ui.dp(99).toFloat()), ui.dp(99).toFloat())
                minimumHeight = ui.dp(50)
                setPadding(ui.dp(18), ui.dp(12), ui.dp(18), ui.dp(12))
                addView(ui.icon(actionIcon, Palette.ON_PRIMARY, 18).apply { lp(ui.dp(18), ui.dp(18), end = ui.dp(12)) })
                addView(ui.text(action, 15f, Palette.ON_PRIMARY, W.SEMIBOLD).apply { lp(0, WRAP, 1f) })
                addView(ui.icon(R.drawable.ic_arrow_forward, Palette.ON_PRIMARY, 18))
                onTap { open() }
            }.apply { lp(top = ui.dp(16)) })
        }
        addView(ui.hbox(Gravity.TOP) {
            background = rounded(Palette.SURFACE_LOWEST, ui.dp(6).toFloat())
            setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
            addView(ui.icon(R.drawable.ic_check_circle_fill, Palette.PRIMARY, 14).apply { lp(ui.dp(14), ui.dp(14), top = ui.dp(1)) })
            addView(ui.text(note, 12f, Palette.ON_VARIANT).apply { lp(0, WRAP, 1f, start = ui.dp(8)) })
        }.apply { lp(top = ui.dp(12)) })
    }

    // -------------------------------------------------------------------------

    private fun finishOnboarding() {
        captureName()
        prefs.userName = userName
        prefs.attentionPatterns = patterns.map { it.toString() }.toSet()
        AppMeta.ALL.forEach { meta ->
            val installed = meta.isInstalled(this)
            prefs.setTimePrompt(meta.packageName, installed && pauseOn[meta.packageName] == true)
            prefs.setShortFormBlocking(
                meta.packageName,
                installed && blockOn[meta.packageName] == true && meta.kind == AppMeta.Kind.SHORTS
            )
        }
        prefs.pauseSeconds = pauseSeconds
        prefs.promptTone = tone
        prefs.customMantra = mantra
        prefs.emergencyTolerance = emergency
        prefs.profileTitle = patterns.minOrNull()?.let { patternOptions[it].profile } ?: "Pausa Consciente"
        prefs.onboardingCompleted = true
        NightSummary.schedule(this)
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
