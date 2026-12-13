package com.antiscroll.app.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.content.res.ResourcesCompat
import com.antiscroll.app.R
import com.google.android.material.materialswitch.MaterialSwitch

/** Serene Forest Obsidian palette (mirrors res/values/colors.xml). */
object Palette {
    val SURFACE = Color.parseColor("#101412")
    val SURFACE_LOWEST = Color.parseColor("#0B0F0D")
    val SURFACE_LOW = Color.parseColor("#181C1A")
    val CONTAINER = Color.parseColor("#1C201E")
    val HIGH = Color.parseColor("#272B29")
    val HIGHEST = Color.parseColor("#323633")
    val PRIMARY = Color.parseColor("#4EDEA3")
    val PRIMARY_CONTAINER = Color.parseColor("#10B981")
    val ON_PRIMARY = Color.parseColor("#003824")
    val SECONDARY = Color.parseColor("#62DCAD")
    val TERTIARY = Color.parseColor("#FFB95F")
    val ERROR = Color.parseColor("#FFB4AB")
    val ON_SURFACE = Color.parseColor("#E0E3DF")
    val ON_VARIANT = Color.parseColor("#BBCABF")
    val OUTLINE = Color.parseColor("#86948A")
    val OUTLINE_VARIANT = Color.parseColor("#3C4A42")
    val TIKTOK = Color.parseColor("#F48FB1")

    fun alpha(color: Int, a: Float): Int =
        Color.argb((a * 255).toInt().coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}

enum class W { REGULAR, MEDIUM, SEMIBOLD, BOLD, EXTRABOLD }

private val fontCache = HashMap<W, Typeface>()

fun Context.font(w: W): Typeface = fontCache.getOrPut(w) {
    val res = when (w) {
        W.REGULAR -> R.font.jakarta_regular
        W.MEDIUM -> R.font.jakarta_medium
        W.SEMIBOLD -> R.font.jakarta_semibold
        W.BOLD -> R.font.jakarta_bold
        W.EXTRABOLD -> R.font.jakarta_extrabold
    }
    ResourcesCompat.getFont(this, res) ?: Typeface.DEFAULT
}

fun Context.dp(v: Number): Int = (v.toFloat() * resources.displayMetrics.density + 0.5f).toInt()
fun View.dp(v: Number): Int = context.dp(v)

fun rounded(color: Int, radiusPx: Float, strokeColor: Int? = null, strokePx: Int = 0) =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = radiusPx
        if (strokeColor != null && strokePx > 0) setStroke(strokePx, strokeColor)
    }

fun gradient(colors: IntArray, radiusPx: Float, orientation: GradientDrawable.Orientation = GradientDrawable.Orientation.LEFT_RIGHT) =
    GradientDrawable(orientation, colors).apply { cornerRadius = radiusPx }

fun View.ripple(bg: android.graphics.drawable.Drawable?, radiusPx: Float) {
    val mask = rounded(Color.WHITE, radiusPx)
    background = RippleDrawable(ColorStateList.valueOf(Palette.alpha(Palette.PRIMARY, 0.18f)), bg, mask)
}

fun View.onTap(action: (View) -> Unit) {
    isClickable = true
    isFocusable = true
    setOnClickListener {
        it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        action(it)
    }
}

// ---------------------------------------------------------------------------
// Layout params helpers
// ---------------------------------------------------------------------------

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun View.lp(
    w: Int = MATCH, h: Int = WRAP, weight: Float = 0f,
    top: Int = 0, bottom: Int = 0, start: Int = 0, end: Int = 0,
    gravity: Int = -1
): View {
    layoutParams = LinearLayout.LayoutParams(w, h, weight).apply {
        topMargin = top; bottomMargin = bottom; marginStart = start; marginEnd = end
        if (gravity != -1) this.gravity = gravity
    }
    return this
}

// ---------------------------------------------------------------------------
// Builders
// ---------------------------------------------------------------------------

class Ui(val ctx: Context) {

    fun dp(v: Number) = ctx.dp(v)

    fun vbox(gravity: Int = Gravity.START, block: LinearLayout.() -> Unit = {}) =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            this.gravity = gravity
            block()
        }

    fun hbox(gravity: Int = Gravity.CENTER_VERTICAL, block: LinearLayout.() -> Unit = {}) =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            this.gravity = gravity
            block()
        }

    fun text(
        value: CharSequence,
        sp: Float = 14f,
        color: Int = Palette.ON_SURFACE,
        weight: W = W.REGULAR,
        lineSpacingSp: Float = 0f,
        letterSpacing: Float = 0f,
        caps: Boolean = false,
        maxLines: Int = Int.MAX_VALUE,
        gravity: Int = Gravity.START
    ) = TextView(ctx).apply {
        text = value
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        setTextColor(color)
        typeface = ctx.font(weight)
        includeFontPadding = false
        if (lineSpacingSp > 0f) setLineSpacing(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, lineSpacingSp, resources.displayMetrics), 1f)
        this.letterSpacing = letterSpacing
        isAllCaps = caps
        this.gravity = gravity
        if (maxLines != Int.MAX_VALUE) {
            this.maxLines = maxLines
            ellipsize = TextUtils.TruncateAt.END
        }
    }

    /** Design type scale. */
    fun label(value: CharSequence, color: Int = Palette.PRIMARY) =
        text(value, 11.5f, color, W.SEMIBOLD, letterSpacing = 0.12f, caps = true)

    fun headline(value: CharSequence, sp: Float = 18f, color: Int = Palette.ON_SURFACE) =
        text(value, sp, color, W.SEMIBOLD)

    fun body(value: CharSequence, color: Int = Palette.ON_VARIANT, sp: Float = 14f) =
        text(value, sp, color, W.REGULAR, lineSpacingSp = 5f)

    fun small(value: CharSequence, color: Int = Palette.ON_VARIANT) =
        text(value, 12f, color, W.REGULAR, lineSpacingSp = 3f)

    fun icon(@DrawableRes res: Int, color: Int = Palette.PRIMARY, sizeDp: Int = 20) =
        ImageView(ctx).apply {
            setImageResource(res)
            imageTintList = ColorStateList.valueOf(color)
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        }

    fun iconCircle(
        @DrawableRes res: Int,
        iconColor: Int = Palette.PRIMARY,
        bg: Int = Palette.HIGH,
        sizeDp: Int = 44,
        iconDp: Int = 22,
        cornerDp: Int? = null
    ) = FrameLayout(ctx).apply {
        background = rounded(bg, dp(cornerDp ?: (sizeDp / 2)).toFloat())
        val img = ImageView(ctx).apply {
            setImageResource(res)
            imageTintList = ColorStateList.valueOf(iconColor)
        }
        addView(img, FrameLayout.LayoutParams(dp(iconDp), dp(iconDp), Gravity.CENTER))
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    }

    /** App bubble: the real launcher icon for custom apps, the tinted glyph for built-ins. */
    fun appIcon(meta: AppMeta, iconColor: Int = meta.brandColor, sizeDp: Int = 44, iconDp: Int = 22, cornerDp: Int? = null): FrameLayout {
        val real = if (meta.isCustom) com.antiscroll.app.CustomApps.icon(ctx, meta.packageName) else null
        if (real == null) return iconCircle(meta.icon, iconColor, Palette.HIGH, sizeDp, iconDp, cornerDp)
        return FrameLayout(ctx).apply {
            background = rounded(Palette.HIGH, dp(cornerDp ?: (sizeDp / 2)).toFloat())
            val px = (sizeDp * 0.72f).toInt()
            addView(ImageView(ctx).apply { setImageDrawable(real) }, FrameLayout.LayoutParams(dp(px), dp(px), Gravity.CENTER))
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        }
    }

    fun card(
        bg: Int = Palette.SURFACE_LOW,
        radiusDp: Int = 28,
        padDp: Int = 20,
        stroke: Int? = null,
        block: LinearLayout.() -> Unit = {}
    ) = vbox {
        background = rounded(bg, dp(radiusDp).toFloat(), stroke, if (stroke != null) dp(1) else 0)
        setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp))
        block()
    }

    fun pill(
        value: CharSequence,
        textColor: Int = Palette.PRIMARY,
        bg: Int = Palette.HIGH,
        dotColor: Int? = null,
        @DrawableRes iconRes: Int? = null,
        sp: Float = 11f,
        caps: Boolean = false
    ) = hbox {
        background = rounded(bg, dp(99).toFloat())
        setPadding(dp(10), dp(5), dp(12), dp(5))
        if (dotColor != null) {
            addView(View(ctx).apply {
                background = rounded(dotColor, dp(4).toFloat())
            }, LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(6) })
        }
        if (iconRes != null) {
            addView(icon(iconRes, textColor, 14).apply { lp(dp(14), dp(14), end = dp(5)) })
        }
        addView(text(value, sp, textColor, W.SEMIBOLD, letterSpacing = if (caps) 0.08f else 0.02f, caps = caps))
        layoutParams = LinearLayout.LayoutParams(WRAP, WRAP)
    }

    fun switch(checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) =
        MaterialSwitch(ctx).apply {
            isChecked = checked
            isEnabled = enabled
            val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            trackTintList = ColorStateList(states, intArrayOf(Palette.PRIMARY_CONTAINER, Palette.HIGHEST))
            thumbTintList = ColorStateList(states, intArrayOf(Palette.ON_PRIMARY, Palette.OUTLINE))
            trackDecorationTintList = ColorStateList(states, intArrayOf(Color.TRANSPARENT, Palette.OUTLINE_VARIANT))
            setOnCheckedChangeListener { button, isChecked ->
                if (button.isPressed) button.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onChange(isChecked)
            }
            layoutParams = LinearLayout.LayoutParams(WRAP, WRAP)
        }

    /** Title + subtitle on the left, a switch on the right. */
    fun toggleRow(
        title: CharSequence,
        subtitle: CharSequence?,
        checked: Boolean,
        enabled: Boolean = true,
        subtitleColor: Int = Palette.ON_VARIANT,
        @DrawableRes trailingTitleIcon: Int? = null,
        onChange: (Boolean) -> Unit
    ): Pair<LinearLayout, MaterialSwitch> {
        val sw = switch(checked, enabled, onChange)
        val row = hbox {
            val col = vbox {
                val titleRow = hbox {
                    addView(text(title, 15f, Palette.ON_SURFACE, W.SEMIBOLD, lineSpacingSp = 3f).apply {
                        lp(WRAP, WRAP)
                    })
                    if (trailingTitleIcon != null) addView(icon(trailingTitleIcon, Palette.PRIMARY, 15).apply { lp(dp(15), dp(15), start = dp(6)) })
                }
                addView(titleRow)
                if (!subtitle.isNullOrEmpty()) addView(small(subtitle, subtitleColor).apply { lp(top = dp(3)) })
            }
            addView(col.apply { lp(0, WRAP, 1f, end = dp(14)) })
            addView(sw)
        }
        if (!enabled) row.alpha = 0.45f
        return row to sw
    }

    fun primaryButton(value: CharSequence, @DrawableRes trailing: Int? = null, @DrawableRes leading: Int? = null, onClick: (View) -> Unit) =
        hbox(Gravity.CENTER) {
            ripple(rounded(Palette.PRIMARY_CONTAINER, dp(99).toFloat()), dp(99).toFloat())
            minimumHeight = dp(56)
            setPadding(dp(20), dp(14), dp(20), dp(14))
            elevation = dp(6).toFloat()
            if (leading != null) addView(icon(leading, Palette.ON_PRIMARY, 20).apply { lp(dp(20), dp(20), end = dp(10)) })
            addView(text(value, 16f, Palette.ON_PRIMARY, W.SEMIBOLD, gravity = Gravity.CENTER).apply { lp(WRAP, WRAP) })
            if (trailing != null) addView(icon(trailing, Palette.ON_PRIMARY, 20).apply { lp(dp(20), dp(20), start = dp(10)) })
            onTap(onClick)
        }

    fun secondaryButton(value: CharSequence, @DrawableRes leading: Int? = null, color: Int = Palette.PRIMARY, bg: Int = Palette.HIGH, onClick: (View) -> Unit) =
        hbox(Gravity.CENTER) {
            ripple(rounded(bg, dp(99).toFloat()), dp(99).toFloat())
            minimumHeight = dp(46)
            setPadding(dp(16), dp(11), dp(16), dp(11))
            if (leading != null) addView(icon(leading, color, 18).apply { lp(dp(18), dp(18), end = dp(8)) })
            addView(text(value, 14f, color, W.SEMIBOLD, gravity = Gravity.CENTER).apply { lp(WRAP, WRAP) })
            onTap(onClick)
        }

    /**
     * Segmented control. Each option is (title, optional subtitle).
     * [onSelect] receives the index; the control re-renders itself.
     */
    fun segmented(
        options: List<Pair<String, String?>>,
        selected: Int,
        bg: Int = Palette.SURFACE_LOWEST,
        radiusDp: Int = 14,
        onSelect: (Int) -> Unit
    ): LinearLayout {
        val root = hbox(Gravity.CENTER) {
            background = rounded(bg, dp(radiusDp).toFloat())
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        fun render(sel: Int) {
            root.removeAllViews()
            options.forEachIndexed { i, (title, sub) ->
                val isSel = i == sel
                val cell = vbox(Gravity.CENTER) {
                    background = if (isSel) rounded(Palette.alpha(Palette.PRIMARY_CONTAINER, 0.22f), dp(radiusDp - 3).toFloat(), Palette.alpha(Palette.PRIMARY, 0.35f), dp(1))
                    else null
                    setPadding(dp(4), dp(if (sub != null) 9 else 9), dp(4), dp(if (sub != null) 9 else 9))
                    addView(text(title, 14f, if (isSel) Palette.PRIMARY else Palette.ON_SURFACE, W.SEMIBOLD, gravity = Gravity.CENTER).apply { lp(WRAP, WRAP) })
                    if (sub != null) addView(text(sub, 11f, if (isSel) Palette.PRIMARY else Palette.ON_VARIANT, W.REGULAR, gravity = Gravity.CENTER).apply { lp(WRAP, WRAP, top = dp(2)) })
                    onTap {
                        render(i)
                        onSelect(i)
                    }
                }
                root.addView(cell.apply { lp(0, MATCH, 1f) })
            }
        }
        render(selected)
        return root
    }

    /** Wrap-style chips (single choice). */
    fun chips(options: List<String>, selected: Int, onSelect: (Int) -> Unit): FlowLayout {
        val flow = FlowLayout(ctx, dp(8), dp(8))
        fun render(sel: Int) {
            flow.removeAllViews()
            options.forEachIndexed { i, label ->
                val isSel = i == sel
                val chip = text(label, 13f, if (isSel) Palette.PRIMARY else Palette.ON_SURFACE, W.MEDIUM).apply {
                    background = rounded(
                        if (isSel) Palette.alpha(Palette.PRIMARY_CONTAINER, 0.2f) else Palette.CONTAINER,
                        dp(99).toFloat(),
                        if (isSel) Palette.alpha(Palette.PRIMARY, 0.3f) else null, dp(1)
                    )
                    setPadding(dp(14), dp(8), dp(14), dp(8))
                    onTap { render(i); onSelect(i) }
                }
                flow.addView(chip)
            }
        }
        render(selected)
        return flow
    }

    /** Thin rounded progress bar with an optional gradient fill. */
    fun progress(fraction: Float, heightDp: Int = 6, colors: IntArray = intArrayOf(Palette.PRIMARY, Palette.SECONDARY), track: Int = Palette.HIGHEST): FrameLayout {
        return FrameLayout(ctx).apply {
            background = rounded(track, dp(heightDp).toFloat())
            val fill = View(ctx).apply {
                background = if (colors.size == 1) rounded(colors[0], dp(heightDp).toFloat()) else gradient(colors, dp(heightDp).toFloat())
            }
            addView(fill, FrameLayout.LayoutParams(0, MATCH))
            layoutParams = LinearLayout.LayoutParams(MATCH, dp(heightDp))
            post {
                val w = (width * fraction.coerceIn(0f, 1f)).toInt()
                fill.layoutParams = fill.layoutParams.apply { width = if (fraction > 0f) w.coerceAtLeast(dp(heightDp)) else 0 }
            }
        }
    }

    fun spacer(hDp: Int) = View(ctx).apply { layoutParams = LinearLayout.LayoutParams(MATCH, dp(hDp)) }

    fun divider(color: Int = Palette.alpha(Palette.OUTLINE_VARIANT, 0.6f)) = View(ctx).apply {
        setBackgroundColor(color)
        layoutParams = LinearLayout.LayoutParams(MATCH, 1)
    }
}

/** Minimal wrapping layout for chips. */
class FlowLayout(context: Context, private val hGap: Int, private val vGap: Int) : ViewGroup(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxWidth = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        var x = 0
        var y = 0
        var rowH = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c.visibility == GONE) continue
            measureChild(c, MeasureSpec.makeMeasureSpec(maxWidth, MeasureSpec.AT_MOST), heightMeasureSpec)
            if (x > 0 && x + c.measuredWidth > maxWidth) {
                x = 0; y += rowH + vGap; rowH = 0
            }
            x += c.measuredWidth + hGap
            rowH = maxOf(rowH, c.measuredHeight)
        }
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), y + rowH + paddingTop + paddingBottom)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val maxWidth = r - l - paddingLeft - paddingRight
        var x = 0
        var y = 0
        var rowH = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            if (c.visibility == GONE) continue
            if (x > 0 && x + c.measuredWidth > maxWidth) {
                x = 0; y += rowH + vGap; rowH = 0
            }
            c.layout(paddingLeft + x, paddingTop + y, paddingLeft + x + c.measuredWidth, paddingTop + y + c.measuredHeight)
            x += c.measuredWidth + hGap
            rowH = maxOf(rowH, c.measuredHeight)
        }
    }

    override fun generateDefaultLayoutParams(): LayoutParams = LayoutParams(WRAP, WRAP)
}
