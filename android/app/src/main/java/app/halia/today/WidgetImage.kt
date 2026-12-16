package app.halia.today

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.SizeF
import android.util.TypedValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.halia.R
import app.halia.design.Figure
import app.halia.design.HaliaColors
import app.halia.design.outfit
import app.halia.design.skyShader
import app.halia.design.weight
import app.halia.domain.usage.DailyUsage
import app.halia.words.clock
import app.halia.words.duration
import app.halia.words.figures
import app.halia.words.spokenDuration
import kotlin.math.sqrt

/**
 * Today in miniature, as an image: a widget cannot bring its own typeface. With little width it
 * only has the minutes and what is left until the goal.
 */
class WidgetImage(private val context: Context, private val state: TodayState) {

    private val res = context.resources
    private val metrics = res.displayMetrics

    /** What TalkBack says. */
    val spoken: String =
        res.getString(R.string.widget_spoken, res.spokenDuration(state.minutes), line())

    /** @param size of the widget, in dp. */
    fun draw(size: SizeF, colors: HaliaColors): Bitmap {
        val full = size.width * size.height * metrics.density * metrics.density
        // Android refuses widgets whose images are, together, much larger than the screen
        val most = metrics.widthPixels * metrics.heightPixels / IMAGES
        val scale = metrics.density * minOf(1f, sqrt(most / full))
        val image = Bitmap.createBitmap(
            (size.width * scale).toInt().coerceAtLeast(1),
            (size.height * scale).toInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(image)
        canvas.scale(scale, scale)
        canvas.draw(size, colors)
        return image
    }

    /** One unit for each dp. */
    private fun Canvas.draw(size: SizeF, colors: HaliaColors) {
        val sky = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = skyShader(colors, size.height) }
        drawRoundRect(0f, 0f, size.width, size.height, RADIUS, RADIUS, sky)

        val isSmall = size.width < WIDE
        val side = if (isSmall) 16f else 20f
        val width = size.width - 2 * side
        val line = if (isSmall) {
            line().fit(LABEL, 700, colors.ink, width, size.height / 2)
        } else {
            (state.stopped?.let { res.stoppedSince(it, state) } ?: res.dayLine(state))
                .fit(TEXT, 400, colors.ink, width, size.height / 2)
        }
        val bottom = size.height - PADDING - line.height
        drawAt(side, bottom, line)

        var top = PADDING
        if (!isSmall) {
            val words = res.getString(R.string.widget_label, clock(state.now))
            val label = words.fit(LABEL, 700, colors.sub, width, size.height / 4)
            // The figure is what matters: the label goes when there is no room for both
            if (bottom - top - label.height >= LEAST) {
                drawAt(side, top, label)
                top += label.height
            }
        }

        val minutes = state.minutes
        val number = if (isSmall) {
            listOf(Figure("$minutes", res.getString(R.string.unit_minutes)))
        } else {
            res.figures(minutes)
        }
        drawNumber(number, colors, side, top, bottom, width)
    }

    /** As large as fits between [top] and [bottom], standing right over what is under it. */
    private fun Canvas.drawNumber(
        figures: List<Figure>,
        colors: HaliaColors,
        left: Float,
        top: Float,
        bottom: Float,
        width: Float
    ) {
        val paint = paint(1f, if (colors.isInkLight) 250 else 200, colors.ink)
        val parts = figures.flatMapIndexed { i, (value, unit) ->
            val before = if (i == 0) 0f else FIGURE_GAP
            listOf(Part(value, 1f, before), Part(unit, UNIT, UNIT_GAP))
        }

        // Measured large, since small sizes are rounded
        fun Part.width(size: Float): Float {
            paint.textSize = MOST * this.size
            return (before + paint.measureText(text) / MOST) * size
        }
        val size = minOf(MOST, width / parts.sumOf { it.width(1f).toDouble() }.toFloat())
            .coerceAtMost((bottom - top) / (HEIGHT + UNDER))
        var x = left
        parts.forEach {
            val end = x + it.width(size)
            paint.textSize = size * it.size
            drawText(it.text, x + it.before * size, bottom - UNDER * size, paint)
            x = end
        }
    }

    /** @property before the gap before it; like [size], as a share of the size of the figures. */
    private class Part(val text: String, val size: Float, val before: Float)

    private fun Canvas.drawAt(x: Float, y: Float, text: Layout) {
        save()
        translate(x, y)
        text.draw(this)
        restore()
    }

    /** At [size] for the system's font size, or smaller if it needs more than [height]. */
    private fun String.fit(
        size: Float,
        weight: Int,
        color: Color,
        width: Float,
        height: Float
    ): Layout {
        val sp = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size, metrics)
        return generateSequence(sp / metrics.density) { it - 1f }
            .map { layout(paint(it, weight, color), width) }
            .first { it.height <= height || it.paint.textSize <= SMALLEST }
    }

    private fun String.layout(paint: TextPaint, width: Float): Layout =
        StaticLayout.Builder.obtain(this, 0, length, paint, width.toInt())
            .setLineSpacing(0f, LINE_SPACING)
            .setIncludePad(false)
            .build()

    private fun paint(size: Float, weight: Int, color: Color) =
        TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = size
            typeface = context.outfit
            fontVariationSettings = weight(weight)
            this.color = color.toArgb()
        }

    /** The short form of what Today says. */
    private fun line(): String {
        val left = state.goalMinutes - state.minutes
        return when {
            state.stopped != null -> res.getString(R.string.stopped_title)

            state.minutes == 0 -> res.getString(R.string.today_nothing)

            DailyUsage.isOverGoal(state.minutes, state.goalMinutes) ->
                res.getString(R.string.widget_over, res.duration(-left))

            left == 0 -> res.getString(R.string.widget_at_goal)

            else -> res.getString(R.string.widget_within, res.duration(left))
        }
    }

    private companion object {
        /** Four columns of the home screen, more or less. */
        const val WIDE = 240f
        const val RADIUS = 28f
        const val PADDING = 16f

        // The sizes of HaliaType
        const val MOST = 96f
        const val TEXT = 17f
        const val LABEL = 15f
        const val SMALLEST = 10f
        const val LINE_SPACING = 1.05f

        /** Room for the figure, with a label over it. */
        const val LEAST = 60f

        // Shares of the size of the figures: what they stand over the line and what is under it
        const val HEIGHT = 0.72f
        const val UNDER = 0.22f
        const val UNIT = 0.3125f
        const val UNIT_GAP = 0.06f
        const val FIGURE_GAP = 0.12f

        /** Light and dark, upright and on its side: a full screen in all. */
        const val IMAGES = 4f
    }
}
