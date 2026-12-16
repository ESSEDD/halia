package app.halia.service

import android.content.Context
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.widget.TextView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.halia.data.HaliaData
import app.halia.design.HaliaColors
import app.halia.design.isDark
import app.halia.design.outfit
import app.halia.design.skyColors
import app.halia.design.weight
import app.halia.domain.pause.TimeOfDay
import java.time.LocalTime
import kotlin.math.abs

// Plain views and not Compose: they are drawn at once and nothing runs while they are there.

/** The sky of the hour, like the pause. */
internal fun Context.overlayColors(data: HaliaData): HaliaColors =
    skyColors(TimeOfDay.of(LocalTime.now().hour), isDark(data.settings.value.theme))

internal fun Context.overlayText(words: String, size: Float, weight: Int, color: Color) =
    TextView(this).apply {
        text = words
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        typeface = outfit
        fontVariationSettings = weight(weight)
        setTextColor(color.toArgb())
    }

/** Round at the ends. */
internal fun pill(fill: Color, line: Color? = null, width: Int = 0) = GradientDrawable().apply {
    setColor(fill.toArgb())
    cornerRadius = 1_000f
    if (line != null) setStroke(width, line.toArgb())
}

/** The same place, but for what moves by itself while the app settles. */
internal fun Rect.isCloseTo(other: Rect): Boolean = abs(left - other.left) <= CLOSE_PX &&
    abs(top - other.top) <= CLOSE_PX &&
    abs(right - other.right) <= CLOSE_PX &&
    abs(bottom - other.bottom) <= CLOSE_PX

private const val CLOSE_PX = 6
