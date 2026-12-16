package app.halia

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import app.halia.data.settings.FocusSchedule
import app.halia.domain.history.Block
import app.halia.domain.history.Stop
import app.halia.domain.pause.PauseRules
import app.halia.domain.quota.VideoQuota
import app.halia.domain.usage.DailyUsage
import app.halia.ui.BreathRingView
import app.halia.ui.HaliaActivity
import app.halia.ui.MATCH
import app.halia.ui.Palette
import app.halia.ui.Ui
import app.halia.ui.W
import app.halia.ui.WRAP
import app.halia.ui.lp
import app.halia.ui.onTap
import app.halia.ui.ripple
import app.halia.ui.rounded

/**
 * Mindful interception shown before opening a supervised app (and when its time runs out).
 * A short breathing countdown must finish before the 5 / 10 / 15 min options unlock.
 */
class TimePromptActivity : HaliaActivity() {

    private lateinit var prefs: PrefsManager
    private lateinit var stats: StatsManager
    private lateinit var ui: Ui
    private val handler = Handler(Looper.getMainLooper())

    private var targetPackage: String = AppTargets.INSTAGRAM
    private var isTimeUp = false
    private var isPractice = false

    /** A focus window with "bloqueo total" covers this app right now. */
    private var focusBlock = false

    /** Active focus window (block or long pause) for this app, if any. */
    private var focus: FocusSchedule? = null

    /** TikTok: number of videos watched when the session quota interrupted (0 = not a quota stop). */
    private var videoQuota = 0
    private var unlocked = false

    private lateinit var scroll: ScrollView
    private var tiles: List<View> = emptyList()
    private var phaseText: TextView? = null
    private var lockHint: TextView? = null
    private var emergencyLink: View? = null
    private var ring: BreathRingView? = null
    private var ringSeconds: TextView? = null
    private var unlockLabel: TextView? = null

    /** How many interceptions of this app in the last 10 min (escalating friction). */
    private var repeatCount = 1

    /** Real usage today already exceeds the daily goal. */
    private var overGoal = false

    override fun onReady(savedInstanceState: Bundle?) {
        super.onReady(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        prefs = PrefsManager()
        stats = StatsManager(this)
        ui = Ui(this)

        scroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setBackgroundColor(Palette.SURFACE)
        }
        setContentView(scroll)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(ui.dp(20), bars.top + ui.dp(12), ui.dp(20), bars.bottom + ui.dp(16))
            insets
        }

        readIntent(intent)
        if (!isPractice) {
            if (savedInstanceState == null) {
                registerPrompt()
            } else {
                repeatCount = savedInstanceState.getInt(STATE_REPEAT, 1)
            }
        }
        bindUi()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (isPractice) {
                        finish()
                    } else {
                        exitToHome(
                            recordResist = !isTimeUp && !focusBlock
                        )
                    }
                }
            }
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!isReady) return // onReady will read it
        readIntent(intent)
        if (!isPractice) registerPrompt()
        bindUi()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_REPEAT, repeatCount)
    }

    private fun registerPrompt() {
        if (focusBlock) {
            // A blocked opening is a real block event, not a voluntary pause
            stats.recordBlocked(targetPackage, Block.FOCUS)
            repeatCount = 1
            return
        }
        if (isTimeUp) {
            repeatCount = 1
            return
        }
        // Only real opening interceptions are counted (time-up / quota stops are not openings)
        stats.recordPromptShown(targetPackage)
        repeatCount = prefs.registerOpenAttempt(targetPackage)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun readIntent(intent: Intent) {
        targetPackage = intent.getStringExtra(EXTRA_PACKAGE) ?: AppTargets.INSTAGRAM
        isTimeUp = intent.getBooleanExtra(EXTRA_IS_TIME_UP, false)
        isPractice = intent.getBooleanExtra(EXTRA_PRACTICE, false)
        focusBlock = intent.getBooleanExtra(EXTRA_FOCUS_BLOCK, false)
        videoQuota = intent.getIntExtra(EXTRA_VIDEO_QUOTA, 0)
    }

    // -------------------------------------------------------------------------

    private fun bindUi() {
        handler.removeCallbacksAndMessages(null)
        unlocked = false
        tiles = emptyList()
        lockHint = null
        emergencyLink = null
        ringSeconds = null
        unlockLabel = null
        val appName = AppTargets.getDisplayName(targetPackage)
        focus = if (isPractice) null else FocusStore.activeFor(targetPackage)
        if (focusBlock && focus?.block != true) focusBlock = false // window ended meanwhile
        overGoal =
            !isPractice &&
            focus == null &&
            DailyUsage.isOverGoal(stats.today().usedMinutes, prefs.dailyGoalMinutes)
        val content = ui.vbox(Gravity.CENTER_HORIZONTAL)

        // --- Top pills ---------------------------------------------------------
        content.addView(
            ui.hbox {
                addView(
                    ui.hbox {
                        background = rounded(Palette.CONTAINER, ui.dp(99).toFloat())
                        setPadding(ui.dp(8), ui.dp(6), ui.dp(14), ui.dp(6))
                        addView(
                            ui.iconCircle(
                                R.drawable.ic_spa_fill,
                                Palette.PRIMARY,
                                Palette.HIGH,
                                24,
                                14
                            )
                        )
                        val label = if (isPractice) {
                            SpannableStringBuilder("Momento de calma")
                        } else {
                            SpannableStringBuilder(
                                if (isTimeUp) "Sesión en " else "Abriendo "
                            ).apply {
                                val start = length
                                append(appName)
                                setSpan(
                                    ForegroundColorSpan(Palette.PRIMARY),
                                    start,
                                    length,
                                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                                )
                            }
                        }
                        addView(
                            ui.text(label, 13.5f, Palette.ON_SURFACE, W.SEMIBOLD).apply {
                                lp(WRAP, WRAP, start = ui.dp(8))
                            }
                        )
                        if (overGoal) {
                            addView(
                                ui.pill(
                                    "Límite alcanzado",
                                    Palette.TERTIARY,
                                    Palette.alpha(Palette.TERTIARY, 0.15f),
                                    sp = 10.5f
                                )
                                    .apply { lp(WRAP, WRAP, start = ui.dp(8)) }
                            )
                        }
                    }
                )
                addView(View(this@TimePromptActivity).apply { lp(0, 1, 1f) })
                val f = focus
                if (f !=
                    null
                ) {
                    addView(
                        ui.pill(
                            "Foco · ${f.name}",
                            Palette.TERTIARY,
                            Palette.alpha(Palette.TERTIARY, 0.15f),
                            iconRes = FocusStore.ICONS.getOrElse(f.icon) {
                                R.drawable.ic_work
                            },
                            sp = 12f
                        )
                    )
                } else if (!overGoal) {
                    addView(
                        ui.pill(
                            "100% On-Device",
                            Palette.PRIMARY,
                            Palette.SURFACE_LOW,
                            iconRes = R.drawable.ic_lock,
                            sp = 12f
                        )
                    )
                }
            }
        )

        when (PauseRules.screen(focusBlock, overGoal, untimed())) {
            PauseRules.Screen.FOCUS_BLOCK -> buildFocusBlock(content, appName)
            PauseRules.Screen.OVER_GOAL -> buildOverGoal(content)
            PauseRules.Screen.STANDARD -> buildStandard(content, appName)
        }

        scroll.removeAllViews()
        scroll.addView(content, FrameLayout.LayoutParams(MATCH, WRAP))

        content.alpha = 0f
        content.translationY = ui.dp(12).toFloat()
        content.animate().alpha(
            1f
        ).translationY(0f).setDuration(320L).setInterpolator(DecelerateInterpolator()).start()

        startBreathing()
    }

    private fun buildStandard(content: LinearLayout, appName: String) {
        // --- Breathing ring ------------------------------------------------------
        val ringFrame = FrameLayout(this)
        val ringView = BreathRingView(this)
        ring = ringView
        ringFrame.addView(ringView, FrameLayout.LayoutParams(MATCH, MATCH))
        val center = ui.vbox(Gravity.CENTER) {
            addView(ui.icon(R.drawable.ic_air, Palette.PRIMARY, 30))
            phaseText =
                ui.text("INHALA", 12f, Palette.PRIMARY, W.SEMIBOLD, letterSpacing = 0.14f).apply {
                    lp(WRAP, WRAP, top = ui.dp(8))
                }
            addView(phaseText)
        }
        ringFrame.addView(center, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
        content.addView(
            ringFrame,
            LinearLayout.LayoutParams(ui.dp(250), ui.dp(250)).apply {
                topMargin =
                    ui.dp(20)
            }
        )

        // --- Title & question -----------------------------------------------------
        val (title, subtitle) = copyFor(appName)
        content.addView(
            ui.text(
                title,
                27f,
                Palette.ON_SURFACE,
                W.SEMIBOLD,
                gravity = Gravity.CENTER,
                lineSpacingSp = 4f
            ).apply {
                lp(top = ui.dp(20))
            }
        )
        content.addView(
            ui.text(
                subtitle,
                16f,
                Palette.ON_VARIANT,
                gravity = Gravity.CENTER,
                lineSpacingSp = 5f
            ).apply {
                lp(top = ui.dp(10), bottom = ui.dp(22))
            }
        )

        if (isPractice) {
            buildPractice(content)
        } else {
            buildIntercept(content)
        }
    }

    /** Timer turned off for this app: breathe, then enter without a time limit (focus windows stay timed). */
    private fun untimed(): Boolean = PauseRules.isUntimed(
        practice = isPractice,
        focusActive = focus != null,
        sessionTimerEnabled = prefs.isSessionTimerEnabled(targetPackage)
    )

    private fun copyFor(appName: String): Pair<String, String> {
        val name = prefs.userName
        val prefix = if (name.isNotBlank()) "$name, " else ""
        if (isPractice) {
            return "Respira con el orbe" to
                "Inhala 4 segundos, exhala otros 4. Repite hasta que el impulso pase por sí solo."
        }
        focus?.let { f ->
            if (!isTimeUp) {
                return "Horario de foco · ${f.name}" to
                    "${prefix.replaceFirstChar {
                        it.uppercase()
                    }}estás en tu franja de foco hasta las ${FocusStore.fmt(
                        f.end
                    )}. ¿De verdad lo necesitas ahora?"
            }
        }
        if (isTimeUp &&
            videoQuota > 0 &&
            AppTargets.isTextFeed(targetPackage)
        ) {
            return "Has deslizado $videoQuota pantallas" to
                "${prefix}tu cupo de scroll de esta sesión en $appName se ha completado. ¿Lo dejamos aquí o necesitas un poco más?"
        }
        if (isTimeUp && videoQuota > 0) {
            return "Has visto $videoQuota vídeos" to
                "${prefix}tu cupo de esta sesión en $appName se ha completado. ¿Lo dejamos aquí o necesitas otra tanda?"
        }
        if (isTimeUp &&
            untimed()
        ) {
            return "Sesión en $appName" to "${prefix}respira un momento antes de seguir."
        }
        if (isTimeUp) {
            return "Tiempo cumplido en $appName" to
                "${prefix}has completado tu sesión. ¿Cerramos por ahora o necesitas unos minutos más?"
        }
        return when (prefs.promptTone) {
            PrefsManager.TONE_DIRECT ->
                "Vas a abrir $appName" to
                    "$prefix¿entras con un motivo concreto o por inercia? Tú decides tu tiempo."
            PrefsManager.TONE_CUSTOM -> (
                prefs.customMantra.ifBlank {
                    "Tómate un respiro profundo"
                }
                ) to
                "Respira y decide con calma si de verdad quieres entrar."
            else ->
                "Tómate un respiro profundo" to
                    if (prefix.isEmpty()) {
                        "¿Realmente necesitas entrar ahora o es sólo memoria muscular?"
                    } else {
                        "$prefix¿realmente necesitas entrar ahora o es sólo memoria muscular?"
                    }
        }
    }

    private fun buildIntercept(content: LinearLayout) {
        val goal = prefs.dailyGoalMinutes
        val streak = stats.getStreakDays(goal)
        val today = stats.today()
        val withinGoal = !DailyUsage.isOverGoal(today.usedMinutes, goal)

        if (repeatCount >= 2) content.addView(loopCard().apply { lp(bottom = ui.dp(14)) })

        // Balance card
        content.addView(
            ui.hbox {
                background = rounded(Palette.SURFACE_LOW, ui.dp(28).toFloat())
                setPadding(ui.dp(18), ui.dp(16), ui.dp(16), ui.dp(16))
                addView(
                    ui.iconCircle(
                        R.drawable.ic_local_fire_department_fill,
                        Palette.TERTIARY,
                        Palette.HIGH,
                        44,
                        22
                    )
                )
                addView(
                    ui.vbox {
                        addView(
                            ui.text(
                                "$streak ${if (streak == 1) "día" else "días"} dentro de tu meta",
                                16f,
                                Palette.ON_SURFACE,
                                W.SEMIBOLD
                            )
                        )
                        addView(
                            ui.small("${today.resists} aperturas evitadas hoy").apply {
                                lp(top = ui.dp(3))
                            }
                        )
                    }.apply { lp(0, WRAP, 1f, start = ui.dp(14), end = ui.dp(8)) }
                )
                addView(
                    if (withinGoal) {
                        ui.pill(
                            "Intacta",
                            Palette.ON_SURFACE,
                            Palette.HIGH,
                            iconRes = R.drawable.ic_done_all,
                            sp = 12f
                        )
                    } else {
                        ui.pill("Meta superada", Palette.TERTIARY, Palette.HIGH, sp = 12f)
                    }
                )
            }.apply { lp(bottom = ui.dp(18)) }
        )

        // Primary: leave
        content.addView(
            ui.primaryButton(
                if (isTimeUp) "Cerrar y volver a lo mío" else "Mejor lo dejo (Volver al inicio)",
                leading = R.drawable.ic_eco_fill
            ) { exitToHome(recordResist = !isTimeUp) }.apply { lp(bottom = ui.dp(18)) }
        )

        // Divider label
        content.addView(
            ui.hbox {
                addView(ui.divider().apply { lp(0, 1, 1f) })
                addView(
                    ui.text(
                        when {
                            videoQuota > 0 -> "¿Una tanda más?"
                            untimed() -> "O si vienes con un propósito claro:"
                            isTimeUp -> "¿Necesitas unos minutos más?"
                            else -> "O si vienes con un propósito claro:"
                        },
                        13f,
                        Palette.ON_VARIANT,
                        W.MEDIUM
                    )
                        .apply { lp(WRAP, WRAP, start = ui.dp(10), end = ui.dp(10)) }
                )
                addView(ui.divider().apply { lp(0, 1, 1f) })
            }.apply { lp(bottom = ui.dp(14)) }
        )

        // Time tiles
        if (videoQuota > 0) {
            buildVideoRounds(content)
            return
        }
        if (untimed()) {
            buildUntimedEntry(content)
        } else {
            val specs = listOf(
                Triple(5, "Mensaje rápido", "Responder DM") to R.drawable.ic_quickreply,
                Triple(10, "Consulta", "Ver un perfil") to R.drawable.ic_person_search,
                Triple(15, "Máximo", "Límite sano") to R.drawable.ic_hourglass_top
            )
            val offered = PauseRules.sessionMinutes(focusActive = focus != null)
            val shown = specs.filter { it.first.first in offered }
            val row = ui.hbox(Gravity.TOP)
            tiles = shown.mapIndexed { i, (spec, icon) ->
                val (minutes, title, sub) = spec
                val accent = if (minutes == 15) Palette.TERTIARY else Palette.PRIMARY
                ui.vbox {
                    ripple(rounded(Palette.CONTAINER, ui.dp(24).toFloat()), ui.dp(24).toFloat())
                    setPadding(ui.dp(12), ui.dp(14), ui.dp(10), ui.dp(16))
                    addView(
                        ui.hbox {
                            addView(
                                ui.text("${minutes}m", 18f, accent, W.BOLD).apply {
                                    lp(0, WRAP, 1f)
                                }
                            )
                            addView(ui.icon(icon, Palette.ON_VARIANT, 18))
                        }
                    )
                    addView(
                        ui.text(title, 14f, Palette.ON_SURFACE, W.SEMIBOLD, maxLines = 2).apply {
                            lp(top = ui.dp(20))
                        }
                    )
                    addView(
                        ui.text(sub, 12f, Palette.ON_VARIANT, maxLines = 1).apply {
                            lp(top = ui.dp(3))
                        }
                    )
                    onTap { if (unlocked) grantTimeAndReturn(minutes) }
                    contentDescription = "$minutes minutos · $title"
                }.also {
                    row.addView(
                        it,
                        LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                            if (i > 0) marginStart = ui.dp(5)
                            if (i < 2) marginEnd = ui.dp(5)
                        }
                    )
                }
            }
            content.addView(row)
        }

        lockHint =
            ui.text("", 12.5f, Palette.ON_VARIANT, W.MEDIUM, gravity = Gravity.CENTER).apply {
                lp(top = ui.dp(12))
            }
        content.addView(lockHint)

        if (PauseRules.offersEmergencySkip(prefs.emergencyTolerance, focusActive = focus != null)) {
            emergencyLink = ui.hbox(Gravity.CENTER) {
                setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8))
                addView(
                    ui.icon(R.drawable.ic_bolt, Palette.TERTIARY, 16).apply {
                        lp(ui.dp(16), ui.dp(16), end = ui.dp(6))
                    }
                )
                addView(
                    ui.text(
                        "Tengo prisa real · acceso inmediato",
                        13f,
                        Palette.TERTIARY,
                        W.SEMIBOLD
                    )
                )
                onTap { unlockTiles() }
            }.apply { lp(WRAP, WRAP, top = ui.dp(4), gravity = Gravity.CENTER_HORIZONTAL) }
            content.addView(emergencyLink)
        }

        // Footer
        val blocks =
            prefs.isShortFormBlockingEnabled(targetPackage) && !AppTargets.isTikTok(targetPackage)
        content.addView(View(this).apply { lp(MATCH, 0, 1f) })
        content.addView(
            ui.hbox(Gravity.CENTER) {
                background = rounded(Palette.SURFACE_LOW, ui.dp(99).toFloat())
                setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12))
                addView(
                    ui.icon(R.drawable.ic_shield, Palette.PRIMARY, 18).apply {
                        lp(ui.dp(18), ui.dp(18), end = ui.dp(10))
                    }
                )
                addView(
                    ui.text(
                        if (blocks) {
                            "${AppTargets.getShortFormName(
                                targetPackage
                            )} permanecerán desactivados quirúrgicamente"
                        } else if (untimed()) {
                            "Sin temporizador · la sesión acaba cuando sales de la app"
                        } else {
                            "Una línea sutil te recordará el tiempo restante"
                        },
                        13f,
                        Palette.ON_VARIANT,
                        W.MEDIUM,
                        gravity = Gravity.CENTER
                    ).apply { lp(0, WRAP, 1f) }
                )
            }.apply { lp(top = ui.dp(20)) }
        )

        lockTiles()
    }

    /** Single entry option when the session timer is off: no minutes to pick, no countdown inside. */
    private fun buildUntimedEntry(content: LinearLayout) {
        val enter = ui.hbox {
            ripple(rounded(Palette.CONTAINER, ui.dp(24).toFloat()), ui.dp(24).toFloat())
            setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16))
            addView(ui.iconCircle(R.drawable.ic_air, Palette.PRIMARY, Palette.HIGH, 44, 22))
            addView(
                ui.vbox {
                    addView(ui.text("Entrar con intención", 16f, Palette.ON_SURFACE, W.SEMIBOLD))
                    addView(
                        ui.small("Sin límite de tiempo · tú decides cuándo salir").apply {
                            lp(top = ui.dp(3))
                        }
                    )
                }.apply { lp(0, WRAP, 1f, start = ui.dp(14)) }
            )
            onTap { if (unlocked) grantOpenAndReturn() }
            contentDescription = "Entrar sin temporizador"
        }
        content.addView(enter)
        tiles = listOf(enter)
    }

    private fun buildFocusBlock(content: LinearLayout, appName: String) {
        val f = focus ?: return
        val name = prefs.userName
        val ringFrame = FrameLayout(this)
        val ringView = BreathRingView(this).apply { accent = Palette.TERTIARY }
        ring = ringView
        ringFrame.addView(ringView, FrameLayout.LayoutParams(MATCH, MATCH))
        ringFrame.addView(
            ui.vbox(Gravity.CENTER) {
                addView(
                    ui.icon(
                        FocusStore.ICONS.getOrElse(f.icon) {
                            R.drawable.ic_work
                        },
                        Palette.TERTIARY,
                        30
                    )
                )
                phaseText =
                    ui.text(
                        "INHALA",
                        12f,
                        Palette.TERTIARY,
                        W.SEMIBOLD,
                        letterSpacing = 0.14f
                    ).apply {
                        lp(WRAP, WRAP, top = ui.dp(8))
                    }
                addView(phaseText)
            },
            FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER)
        )
        content.addView(
            ringFrame,
            LinearLayout.LayoutParams(ui.dp(230), ui.dp(230)).apply {
                topMargin =
                    ui.dp(20)
            }
        )
        content.addView(
            ui.text(
                "Foco activo · ${f.name}",
                27f,
                Palette.ON_SURFACE,
                W.SEMIBOLD,
                gravity = Gravity.CENTER,
                lineSpacingSp = 4f
            ).apply {
                lp(top = ui.dp(20))
            }
        )
        content.addView(
            ui.text(
                (if (name.isNotBlank()) "$name, " else "") +
                    "$appName descansa hasta las ${FocusStore.fmt(
                        f.end
                    )}. Es la franja que elegiste para tu foco.",
                16f,
                Palette.ON_VARIANT,
                gravity = Gravity.CENTER,
                lineSpacingSp = 5f
            ).apply { lp(top = ui.dp(10), bottom = ui.dp(22)) }
        )
        content.addView(
            ui.hbox {
                background = rounded(Palette.SURFACE_LOW, ui.dp(28).toFloat())
                setPadding(ui.dp(18), ui.dp(16), ui.dp(16), ui.dp(16))
                addView(
                    ui.iconCircle(
                        FocusStore.ICONS.getOrElse(f.icon) {
                            R.drawable.ic_work
                        },
                        Palette.TERTIARY,
                        Palette.alpha(Palette.TERTIARY, 0.15f),
                        44,
                        22
                    )
                )
                addView(
                    ui.vbox {
                        addView(
                            ui.text(
                                "${FocusStore.fmt(f.start)} — ${FocusStore.fmt(f.end)}",
                                18f,
                                Palette.ON_SURFACE,
                                W.BOLD
                            )
                        )
                        addView(
                            ui.small(
                                "Bloqueo total · " +
                                    (0..6).filter {
                                        f.hasDay(it)
                                    }.joinToString(" ") {
                                        FocusStore.DAY_LETTERS[it]
                                    }
                            ).apply { lp(top = ui.dp(3)) }
                        )
                    }.apply { lp(0, WRAP, 1f, start = ui.dp(14)) }
                )
            }.apply { lp(bottom = ui.dp(18)) }
        )
        content.addView(
            ui.primaryButton("Volver al inicio", leading = R.drawable.ic_eco_fill) {
                exitToHome(recordResist = false)
            }
        )
        content.addView(
            ui.text(
                "Puedes editar tus horarios en Halia → Protección.",
                12f,
                Palette.OUTLINE,
                gravity = Gravity.CENTER
            ).apply {
                lp(top = ui.dp(14))
            }
        )
    }

    private fun buildPractice(content: LinearLayout) {
        content.addView(
            ui.primaryButton("Ya estoy en calma", leading = R.drawable.ic_eco_fill) {
                finish()
            }.apply { lp(top = ui.dp(10)) }
        )
        content.addView(
            ui.text(
                "Ningún dato sale de tu móvil · Halia",
                12f,
                Palette.OUTLINE,
                gravity = Gravity.CENTER
            ).apply {
                lp(top = ui.dp(16))
            }
        )
    }

    // -------------------------------------------------------------------------
    // Breathing / unlocking
    // -------------------------------------------------------------------------

    private fun startBreathing() {
        val ringView = ring ?: return
        if (focusBlock) {
            ringView.startPulse(4000L)
            ringView.setComplete()
            schedulePhase(true, 4000L)
            return
        }
        val halfCycle = if (isPractice) 4000L else 2000L
        if (prefs.breathingOrbEnabled || isPractice) ringView.startPulse(halfCycle)
        schedulePhase(true, halfCycle)

        if (isPractice) {
            ringView.setComplete()
            return
        }
        val seconds = PauseRules.withFocus(
            prefs.interceptPauseSeconds(repeatCount, overGoal),
            focusActive = focus != null
        )
        var remaining = seconds
        updateLockHint(remaining)
        val countdown = object : Runnable {
            override fun run() {
                if (unlocked) return
                remaining--
                if (remaining > 0) {
                    updateLockHint(remaining)
                    handler.postDelayed(this, 1000L)
                }
            }
        }
        handler.postDelayed(countdown, 1000L)
        ringView.animateProgress(seconds * 1000L) { unlockTiles() }
    }

    private fun schedulePhase(inhale: Boolean, halfCycle: Long) {
        phaseText?.text = if (inhale) "INHALA" else "EXHALA"
        handler.postDelayed({ schedulePhase(!inhale, halfCycle) }, halfCycle)
    }

    private fun updateLockHint(remaining: Int) {
        lockHint?.text = "Respira… las opciones se abren en ${remaining}s"
        ringSeconds?.text = remaining.toString()
        unlockLabel?.text = "Respira para habilitar (${remaining}s)"
    }

    private fun lockTiles() {
        tiles.forEach { it.alpha = 0.35f }
    }

    private fun unlockTiles() {
        if (unlocked) return
        unlocked = true
        ring?.setComplete()
        tiles.forEachIndexed { i, t ->
            t.animate().alpha(1f).setStartDelay(i * 70L).setDuration(260L).start()
        }
        lockHint?.text = "Elige con intención. Puedes cerrar en cualquier momento."
        emergencyLink?.visibility = View.GONE
        ringSeconds?.apply {
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 24f)
            text = "Listo"
            requestLayout()
            (parent as? View)?.requestLayout()
        }
        unlockLabel?.text = "Entrar 5 minutos · solo lo imprescindible"
        unlockLabel?.setTextColor(Palette.TERTIARY)
    }

    // -------------------------------------------------------------------------
    // Escalation / over-goal UI
    // -------------------------------------------------------------------------

    private fun loopCard(accent: Int = Palette.TERTIARY): View = ui.hbox(Gravity.TOP) {
        background = rounded(Palette.SURFACE_LOW, ui.dp(24).toFloat())
        setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16))
        addView(
            ui.iconCircle(
                R.drawable.ic_restart_alt,
                accent,
                Palette.alpha(accent, 0.15f),
                40,
                20,
                cornerDp = 14
            )
        )
        addView(
            ui.vbox {
                addView(
                    ui.hbox {
                        addView(
                            ui.text(
                                "Bucle impulsivo detectado",
                                14.5f,
                                Palette.ON_SURFACE,
                                W.SEMIBOLD
                            ).apply {
                                lp(0, WRAP, 1f, end = ui.dp(6))
                            }
                        )
                        addView(
                            ui.pill(
                                "${repeatCount}ª vez en 10 min",
                                accent,
                                Palette.alpha(accent, 0.15f),
                                sp = 10.5f
                            )
                        )
                    }
                )
                addView(
                    ui.small(
                        "¿Realmente necesitas entrar ahora o es la inercia buscando un estímulo rápido sin darte cuenta? La pausa se alarga cada vez que vuelves."
                    )
                        .apply { lp(top = ui.dp(6)) }
                )
            }.apply { lp(0, WRAP, 1f, start = ui.dp(12)) }
        )
    }

    private fun buildOverGoal(content: LinearLayout) {
        val goal = prefs.dailyGoalMinutes
        val used = stats.today().usedMinutes
        val amber = Palette.TERTIARY

        // Goal exceeded card
        content.addView(
            ui.card(Palette.SURFACE_LOW, 28, 18) {
                addView(
                    ui.hbox(Gravity.TOP) {
                        addView(
                            ui.iconCircle(
                                R.drawable.ic_hourglass_top,
                                amber,
                                Palette.alpha(amber, 0.15f),
                                44,
                                22,
                                cornerDp = 14
                            )
                        )
                        addView(
                            ui.vbox {
                                addView(
                                    ui.text(
                                        "Has superado tu meta de hoy",
                                        19f,
                                        Palette.ON_SURFACE,
                                        W.SEMIBOLD
                                    )
                                )
                                addView(
                                    ui.small(
                                        "Tu plan personal era desconectar antes. Es solo una pausa, no un regaño."
                                    ).apply {
                                        lp(top = ui.dp(4))
                                    }
                                )
                            }.apply { lp(0, WRAP, 1f, start = ui.dp(12)) }
                        )
                    }
                )
                addView(
                    ui.vbox {
                        background = rounded(Palette.SURFACE_LOWEST, ui.dp(16).toFloat())
                        setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12))
                        addView(
                            ui.hbox(Gravity.BOTTOM) {
                                addView(
                                    ui.text(
                                        "USO ACUMULADO HOY",
                                        11.5f,
                                        Palette.ON_VARIANT,
                                        W.SEMIBOLD,
                                        letterSpacing = 0.04f
                                    ).apply {
                                        lp(0, WRAP, 1f, bottom = ui.dp(2))
                                    }
                                )
                                addView(ui.text("$used min", 20f, amber, W.BOLD))
                                addView(
                                    ui.text(" / $goal min meta", 12f, Palette.ON_VARIANT).apply {
                                        lp(WRAP, WRAP, bottom = ui.dp(2))
                                    }
                                )
                            }
                        )
                        // Split bar: goal portion (emerald) + overtime (amber)
                        val goalShare = (
                            goal.toFloat() / used.coerceAtLeast(
                                1
                            )
                            ).coerceIn(0.05f, 0.95f)
                        addView(
                            ui.hbox {
                                addView(
                                    View(this@TimePromptActivity).apply {
                                        background =
                                            rounded(Palette.PRIMARY_CONTAINER, ui.dp(3).toFloat())
                                    },
                                    LinearLayout.LayoutParams(0, ui.dp(6), goalShare)
                                )
                                addView(
                                    View(this@TimePromptActivity).apply {
                                        background =
                                            rounded(amber, ui.dp(3).toFloat())
                                    },
                                    LinearLayout.LayoutParams(0, ui.dp(6), 1f - goalShare).apply {
                                        marginStart =
                                            ui.dp(2)
                                    }
                                )
                            }.apply { lp(top = ui.dp(10)) }
                        )
                        addView(
                            ui.hbox {
                                addView(
                                    ui.text(
                                        "● Meta cumplida (${goal}m)",
                                        11.5f,
                                        Palette.PRIMARY,
                                        W.MEDIUM
                                    ).apply {
                                        lp(0, WRAP, 1f)
                                    }
                                )
                                addView(
                                    ui.text(
                                        "● +${used - goal} min de sobretiempo",
                                        11.5f,
                                        amber,
                                        W.MEDIUM
                                    )
                                )
                            }.apply { lp(top = ui.dp(8)) }
                        )
                    }.apply { lp(top = ui.dp(14)) }
                )
            }.apply { lp(top = ui.dp(16), bottom = ui.dp(14)) }
        )

        // Mandatory breathing
        content.addView(
            ui.vbox(Gravity.CENTER_HORIZONTAL) {
                background = rounded(Palette.SURFACE_LOW, ui.dp(28).toFloat())
                setPadding(ui.dp(18), ui.dp(16), ui.dp(18), ui.dp(20))
                addView(
                    ui.pill(
                        "Pausa biológica obligada",
                        Palette.ON_SURFACE,
                        Palette.HIGH,
                        iconRes = R.drawable.ic_self_improvement,
                        sp = 11.5f
                    )
                )
                val ringFrame = FrameLayout(this@TimePromptActivity)
                val ringView = BreathRingView(this@TimePromptActivity).apply { accent = amber }
                ring = ringView
                ringFrame.addView(ringView, FrameLayout.LayoutParams(MATCH, MATCH))
                ringFrame.addView(
                    ui.vbox(Gravity.CENTER) {
                        ringSeconds =
                            ui.text("", 34f, Palette.ON_SURFACE, W.BOLD, gravity = Gravity.CENTER)
                        addView(ringSeconds)
                        phaseText =
                            ui.text(
                                "INHALA",
                                12f,
                                amber,
                                W.SEMIBOLD,
                                letterSpacing = 0.12f,
                                gravity = Gravity.CENTER
                            ).apply {
                                lp(WRAP, WRAP, top = ui.dp(4))
                            }
                        addView(phaseText)
                        addView(
                            ui.text(
                                "${prefs.interceptPauseSeconds(repeatCount, true)}s de calma",
                                11f,
                                Palette.OUTLINE,
                                gravity = Gravity.CENTER
                            ).apply {
                                lp(WRAP, WRAP, top = ui.dp(2))
                            }
                        )
                    },
                    FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER)
                )
                addView(
                    ringFrame,
                    LinearLayout.LayoutParams(ui.dp(200), ui.dp(200)).apply {
                        topMargin =
                            ui.dp(8)
                    }
                )
                addView(
                    ui.text(
                        "Respira hondo con el círculo. Rompe el impulso automático antes de elegir qué hacer.",
                        13.5f,
                        Palette.ON_VARIANT,
                        gravity = Gravity.CENTER,
                        lineSpacingSp = 4f
                    ).apply {
                        lp(top = ui.dp(6))
                    }
                )
            }.apply { lp(bottom = ui.dp(14)) }
        )

        if (repeatCount >= 2) content.addView(loopCard().apply { lp(bottom = ui.dp(14)) })

        // Only one option
        content.addView(
            ui.hbox {
                addView(
                    ui.text(
                        "TIEMPO EXCEPCIONAL",
                        11.5f,
                        Palette.ON_VARIANT,
                        W.SEMIBOLD,
                        letterSpacing = 0.06f
                    ).apply {
                        lp(0, WRAP, 1f)
                    }
                )
                addView(
                    ui.icon(R.drawable.ic_shield, amber, 14).apply {
                        lp(ui.dp(14), ui.dp(14), end = ui.dp(4))
                    }
                )
                addView(ui.text("1 opción habilitada", 12f, amber, W.SEMIBOLD))
            }.apply { lp(bottom = ui.dp(10)) }
        )

        val fiveCard = ui.hbox {
            ripple(
                rounded(
                    Palette.CONTAINER,
                    ui.dp(22).toFloat(),
                    Palette.alpha(amber, 0.35f),
                    ui.dp(1)
                ),
                ui.dp(22).toFloat()
            )
            setPadding(ui.dp(14), ui.dp(14), ui.dp(16), ui.dp(14))
            addView(ui.iconCircle(R.drawable.ic_timer, amber, Palette.alpha(amber, 0.15f), 44, 22))
            addView(
                ui.vbox {
                    addView(
                        ui.hbox {
                            addView(ui.text("5 minutos", 17f, Palette.ON_SURFACE, W.SEMIBOLD))
                            addView(
                                ui.pill(
                                    "Solo lo imprescindible",
                                    amber,
                                    Palette.alpha(amber, 0.15f),
                                    sp = 10.5f
                                ).apply {
                                    lp(WRAP, WRAP, start = ui.dp(8))
                                }
                            )
                        }
                    )
                    addView(
                        ui.small(
                            "Responder un mensaje o mirar algo concreto. La sesión se cerrará al cumplirse."
                        ).apply {
                            lp(top = ui.dp(3))
                        }
                    )
                }.apply { lp(0, WRAP, 1f, start = ui.dp(12)) }
            )
            onTap { if (unlocked) grantTimeAndReturn(5) }
        }
        content.addView(fiveCard)
        content.addView(
            ui.hbox(Gravity.TOP) {
                listOf("10 minutos", "15 minutos").forEachIndexed { i, label ->
                    addView(
                        ui.hbox {
                            background =
                                rounded(
                                    Palette.alpha(Palette.SURFACE_LOW, 0.6f),
                                    ui.dp(18).toFloat()
                                )
                            setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12))
                            alpha = 0.5f
                            addView(ui.icon(R.drawable.ic_lock, Palette.OUTLINE, 16))
                            addView(
                                ui.vbox {
                                    addView(ui.text(label, 13.5f, Palette.ON_VARIANT, W.SEMIBOLD))
                                    addView(
                                        ui.text("Bloqueado por meta", 11f, Palette.OUTLINE).apply {
                                            lp(top = ui.dp(2))
                                        }
                                    )
                                }.apply { lp(0, WRAP, 1f, start = ui.dp(10)) }
                            )
                        }.apply {
                            lp(
                                0,
                                WRAP,
                                1f,
                                start = if (i ==
                                    1
                                ) {
                                    ui.dp(5)
                                } else {
                                    0
                                },
                                end = if (i == 0) ui.dp(5) else 0
                            )
                        }
                    )
                }
            }.apply { lp(top = ui.dp(10)) }
        )

        content.addView(
            ui.primaryButton("Mejor lo dejo (Volver al inicio)", leading = R.drawable.ic_eco_fill) {
                exitToHome(recordResist = !isTimeUp)
            }.apply { lp(top = ui.dp(20)) }
        )

        unlockLabel = ui.text("", 14f, Palette.ON_VARIANT, W.SEMIBOLD, gravity = Gravity.CENTER)
        val unlockButton = ui.hbox(Gravity.CENTER) {
            ripple(rounded(Palette.CONTAINER, ui.dp(99).toFloat()), ui.dp(99).toFloat())
            minimumHeight = ui.dp(48)
            setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10))
            addView(
                ui.icon(R.drawable.ic_hourglass_top, Palette.ON_VARIANT, 16).apply {
                    lp(ui.dp(16), ui.dp(16), end = ui.dp(8))
                }
            )
            addView(unlockLabel)
            onTap { if (unlocked) grantTimeAndReturn(5) }
        }
        content.addView(unlockButton.apply { lp(top = ui.dp(10)) })
        tiles = listOf(fiveCard, unlockButton)

        content.addView(
            ui.hbox(Gravity.CENTER) {
                addView(
                    ui.icon(R.drawable.ic_spa, Palette.PRIMARY, 14).apply {
                        lp(ui.dp(14), ui.dp(14), end = ui.dp(6))
                    }
                )
                addView(
                    ui.text(
                        "Cuidar de tu atención también es saber decir «por hoy es suficiente».",
                        12f,
                        Palette.ON_VARIANT,
                        gravity = Gravity.CENTER
                    )
                        .apply { lp(0, WRAP, 1f) }
                )
            }.apply { lp(top = ui.dp(16)) }
        )

        lockTiles()
    }

    // -------------------------------------------------------------------------
    // Actions
    // -------------------------------------------------------------------------

    /**
     * TikTok quota reached: the choice is about videos, not minutes.
     * 1st extra round: 3 or 5 more · 2nd: only 3 · then no more rounds for now.
     */
    private fun buildVideoRounds(content: LinearLayout) {
        val feed = AppTargets.isTextFeed(targetPackage)
        val unit = if (feed) "pantallas" else "vídeos"
        val small = VideoQuota.smallRound(feed)
        val big = VideoQuota.bigRound(feed)
        val rounds = prefs.extraRounds(targetPackage)
        val copy = if (rounds == 0) {
            listOf("Solo un poco más" to "Cerrar el tema", "Última tanda" to "Y lo dejo")
        } else {
            listOf("De verdad, lo último" to "Sin más tandas")
        }
        val options = VideoQuota.extraRoundOptions(rounds, feed).mapIndexed { i, videos ->
            Triple(videos, copy[i].first, copy[i].second)
        }
        if (options.isEmpty()) {
            content.addView(
                ui.vbox(Gravity.CENTER_HORIZONTAL) {
                    background = rounded(Palette.SURFACE_LOW, ui.dp(24).toFloat())
                    setPadding(ui.dp(18), ui.dp(18), ui.dp(18), ui.dp(18))
                    addView(ui.icon(R.drawable.ic_spa_fill, Palette.PRIMARY, 26))
                    addView(
                        ui.text(
                            "Ya has tomado tus tandas extra",
                            16f,
                            Palette.ON_SURFACE,
                            W.SEMIBOLD,
                            gravity = Gravity.CENTER
                        ).apply {
                            lp(top = ui.dp(10))
                        }
                    )
                    addView(
                        ui.small(
                            "Por ahora el feed descansa. Podrás volver a entrar más tarde con calma."
                        ).apply {
                            gravity = Gravity.CENTER
                            lp(top = ui.dp(6))
                        }
                    )
                }
            )
            tiles = emptyList()
            return
        }
        val row = ui.hbox(Gravity.TOP)
        tiles = options.mapIndexed { i, (videos, title, sub) ->
            val accent = if (videos == big) Palette.TERTIARY else Palette.PRIMARY
            ui.vbox {
                ripple(rounded(Palette.CONTAINER, ui.dp(24).toFloat()), ui.dp(24).toFloat())
                setPadding(ui.dp(14), ui.dp(14), ui.dp(12), ui.dp(16))
                addView(
                    ui.hbox {
                        addView(
                            ui.text("+$videos $unit", 17f, accent, W.BOLD, maxLines = 1).apply {
                                lp(0, WRAP, 1f)
                            }
                        )
                        addView(
                            ui.icon(
                                if (feed) R.drawable.ic_layers else R.drawable.ic_smart_display,
                                Palette.ON_VARIANT,
                                18
                            )
                        )
                    }
                )
                addView(
                    ui.text(title, 14f, Palette.ON_SURFACE, W.SEMIBOLD, maxLines = 2).apply {
                        lp(top = ui.dp(18))
                    }
                )
                addView(
                    ui.text(sub, 12f, Palette.ON_VARIANT, maxLines = 1).apply {
                        lp(top = ui.dp(3))
                    }
                )
                onTap { if (unlocked) grantVideosAndReturn(videos) }
                contentDescription = "$videos $unit más · $title"
            }.also {
                row.addView(
                    it,
                    LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                        if (i > 0) marginStart = ui.dp(5)
                        if (i < options.size - 1) marginEnd = ui.dp(5)
                    }
                )
            }
        }
        content.addView(row)
        lockHint =
            ui.text("", 12.5f, Palette.ON_VARIANT, W.MEDIUM, gravity = Gravity.CENTER).apply {
                lp(top = ui.dp(12))
            }
        content.addView(lockHint)
        content.addView(
            ui.text(
                if (rounds ==
                    0
                ) {
                    "Después de esta tanda solo quedará una más, de $small $unit."
                } else {
                    "Es la última tanda extra por ahora."
                },
                12f,
                Palette.OUTLINE,
                gravity = Gravity.CENTER
            ).apply { lp(top = ui.dp(6)) }
        )
        lockTiles()
    }

    private fun grantVideosAndReturn(videos: Int) {
        prefs.grantExtraRound(targetPackage, videos)
        if (untimed()) {
            prefs.startOpenSession(
                targetPackage
            )
        } else {
            prefs.setSessionDurationMinutes(targetPackage, 10)
        }
        stats.recordSessionGranted(targetPackage, Stop.QUOTA, minutes = null)
        AntiScrollAccessibilityService.onSessionGranted(targetPackage)
        finishAndRemoveTask()
    }

    private fun grantTimeAndReturn(minutes: Int) {
        if (AppTargets.hasQuota(targetPackage)) {
            // A regular session resets the extra rounds and uses the normal quota again
            prefs.resetExtraRounds(targetPackage)
        }
        prefs.setSessionDurationMinutes(targetPackage, minutes)
        stats.recordSessionGranted(targetPackage, stoppedBy(), minutes)
        AntiScrollAccessibilityService.onSessionGranted(targetPackage)
        finishAndRemoveTask()
    }

    private fun grantOpenAndReturn() {
        if (AppTargets.hasQuota(targetPackage)) prefs.resetExtraRounds(targetPackage)
        prefs.startOpenSession(targetPackage)
        stats.recordSessionGranted(targetPackage, stoppedBy(), minutes = null)
        AntiScrollAccessibilityService.onSessionGranted(targetPackage)
        finishAndRemoveTask()
    }

    private fun stoppedBy(): Stop = when {
        videoQuota > 0 -> Stop.QUOTA
        isTimeUp -> Stop.TIME_UP
        else -> Stop.OPENING
    }

    private fun exitToHome(recordResist: Boolean) {
        if (recordResist) {
            stats.recordImpulseResisted(targetPackage)
            Toast.makeText(this, "Bien hecho · Apertura evitada", Toast.LENGTH_SHORT).show()
        }
        startActivity(
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        )
        finishAndRemoveTask()
    }

    companion object {
        const val EXTRA_PACKAGE = "extra_package"
        const val EXTRA_IS_TIME_UP = "extra_is_time_up"
        const val EXTRA_PRACTICE = "extra_practice"
        const val EXTRA_FOCUS_BLOCK = "extra_focus_block"
        const val EXTRA_VIDEO_QUOTA = "extra_video_quota"
        private const val STATE_REPEAT = "state_repeat"
    }
}
