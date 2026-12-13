package com.antiscroll.app.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.LinearInterpolator
import kotlin.math.min

/**
 * Soft glowing breathing orb (concentric emerald halos) used in onboarding and the pause screen.
 * The orb scales between [minScale] and 1 following a breathing rhythm.
 */
class OrbView(context: Context) : View(context) {

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var scale = 0.85f
    private var animator: ValueAnimator? = null

    var coreColor: Int = Palette.alpha(Palette.PRIMARY_CONTAINER, 0.55f)
    var minScale = 0.78f

    /** Called on each animation frame with breathing phase (true = inhaling). */
    var onPhase: ((Boolean) -> Unit)? = null
    private var lastInhale: Boolean? = null

    fun startBreathing(halfCycleMs: Long = 4000L) {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(minScale, 1f).apply {
            duration = halfCycleMs
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            var previous = minScale
            addUpdateListener {
                val v = it.animatedValue as Float
                val inhale = v >= previous
                previous = v
                scale = v
                if (inhale != lastInhale) {
                    lastInhale = inhale
                    onPhase?.invoke(inhale)
                }
                invalidate()
            }
            start()
        }
    }

    fun stop() {
        animator?.cancel()
        animator = null
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val maxR = min(width, height) / 2f

        // Outer ambient glow
        glowPaint.shader = RadialGradient(
            cx, cy, maxR,
            intArrayOf(Palette.alpha(Palette.PRIMARY, 0.20f), Palette.alpha(Palette.PRIMARY, 0.06f), 0),
            floatArrayOf(0f, 0.65f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, maxR, glowPaint)

        // Halo rings
        ringPaint.style = Paint.Style.FILL
        ringPaint.color = Palette.alpha(Palette.PRIMARY_CONTAINER, 0.08f)
        canvas.drawCircle(cx, cy, maxR * 0.86f * scale, ringPaint)
        ringPaint.color = Palette.alpha(Palette.PRIMARY_CONTAINER, 0.12f)
        canvas.drawCircle(cx, cy, maxR * 0.70f * scale, ringPaint)

        // Core
        val coreR = maxR * 0.52f * scale
        corePaint.shader = RadialGradient(
            cx, cy - coreR * 0.3f, coreR * 1.3f,
            intArrayOf(Palette.alpha(Palette.PRIMARY, 0.55f), coreColor),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, coreR, corePaint)
    }
}

/**
 * Circular progress ring with glow, used for the mandatory breathing pause countdown.
 */
class BreathRingView(context: Context) : View(context) {

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Palette.alpha(Palette.OUTLINE_VARIANT, 0.45f)
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Palette.PRIMARY_CONTAINER
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.SURFACE_LOWEST }
    private val rect = RectF()
    private var progress = 0f
    private var pulse = 0f
    private var progressAnimator: ValueAnimator? = null
    private var pulseAnimator: ValueAnimator? = null

    /** Arc / glow accent (emerald by default, amber when the daily goal is exceeded). */
    var accent: Int = Palette.PRIMARY_CONTAINER
        set(value) { field = value; arcPaint.color = value; invalidate() }

    fun animateProgress(durationMs: Long, onEnd: () -> Unit) {
        progressAnimator?.cancel()
        progressAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = LinearInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: android.animation.Animator) { cancelled = true }
                override fun onAnimationEnd(animation: android.animation.Animator) { if (!cancelled) onEnd() }
            })
            start()
        }
        startPulse()
    }

    fun setComplete() {
        progressAnimator?.cancel()
        progress = 1f
        invalidate()
    }

    fun startPulse(halfCycleMs: Long = 2000L) {
        if (pulseAnimator != null) return
        pulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = halfCycleMs
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                pulse = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        progressAnimator?.cancel()
        pulseAnimator?.cancel()
        pulseAnimator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val maxR = min(width, height) / 2f
        val stroke = maxR * 0.05f

        glowPaint.shader = RadialGradient(
            cx, cy, maxR,
            intArrayOf(Palette.alpha(accent, 0.10f + 0.10f * pulse), Palette.alpha(accent, 0.04f), 0),
            floatArrayOf(0.35f, 0.75f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, maxR, glowPaint)

        val ringR = maxR * 0.78f
        trackPaint.strokeWidth = stroke
        arcPaint.strokeWidth = stroke
        rect.set(cx - ringR, cy - ringR, cx + ringR, cy + ringR)
        canvas.drawCircle(cx, cy, ringR, trackPaint)
        canvas.drawArc(rect, -90f, 360f * progress, false, arcPaint)

        canvas.drawCircle(cx, cy, maxR * (0.50f + 0.03f * pulse), corePaint)
    }
}

/**
 * Paired bar chart: rescued presence (primary) vs measured use (tertiary/brown) per day.
 */
class BarChartView(context: Context) : View(context) {

    data class Bar(val label: String, val primary: Int, val secondary: Int, val highlight: Boolean)

    private val primaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.PRIMARY_CONTAINER }
    private val secondaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.parseColor("#7A6142") }
    private val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.alpha(Palette.PRIMARY_CONTAINER, 0.35f) }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Palette.ON_VARIANT
    }
    private val rect = RectF()
    var bars: List<Bar> = emptyList()
        set(value) { field = value; invalidate() }

    init {
        labelPaint.textSize = 12f * resources.displayMetrics.scaledDensity
        labelPaint.typeface = context.font(W.MEDIUM)
    }

    override fun onDraw(canvas: Canvas) {
        if (bars.isEmpty()) return
        val labelH = labelPaint.textSize * 1.9f
        val chartH = height - labelH
        val maxV = bars.maxOf { maxOf(it.primary, it.secondary) }.coerceAtLeast(1)
        val slot = width / bars.size.toFloat()
        val barW = slot * 0.22f
        val gap = slot * 0.08f
        val radius = barW / 2f
        val minH = barW

        bars.forEachIndexed { i, b ->
            val cx = slot * i + slot / 2f
            val ph = if (b.primary > 0) (chartH * b.primary / maxV).coerceAtLeast(minH) else minH * 0.6f
            val sh = if (b.secondary > 0) (chartH * b.secondary / maxV).coerceAtLeast(minH) else minH * 0.6f
            rect.set(cx - gap / 2 - barW, chartH - ph, cx - gap / 2, chartH)
            canvas.drawRoundRect(rect, radius, radius, if (b.primary > 0) primaryPaint else dimPaint)
            rect.set(cx + gap / 2, chartH - sh, cx + gap / 2 + barW, chartH)
            canvas.drawRoundRect(rect, radius, radius, secondaryPaint)

            labelPaint.color = if (b.highlight) Palette.PRIMARY else Palette.ON_VARIANT
            labelPaint.typeface = context.font(if (b.highlight) W.BOLD else W.MEDIUM)
            canvas.drawText(b.label, cx, height - labelPaint.textSize * 0.35f, labelPaint)
        }
    }
}
