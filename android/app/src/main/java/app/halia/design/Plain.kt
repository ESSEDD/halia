package app.halia.design

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.toPath
import app.halia.R
import app.halia.data.settings.Theme

// The design where there is no Compose: the covers over other apps and the widget.

fun Context.isDark(theme: Theme): Boolean = when (theme) {
    Theme.SYSTEM ->
        resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES

    Theme.LIGHT -> false

    Theme.DARK -> true
}

fun Context.dp(value: Float): Int = (value * resources.displayMetrics.density).toInt()

/** Its weight is set apart: see [weight]. */
val Context.outfit: Typeface get() = resources.getFont(R.font.outfit)

/** For `fontVariationSettings`. */
fun weight(value: Int) = "'wght' $value"

/** The sky of [colors] from the top to [height]. */
fun skyShader(colors: HaliaColors, height: Float): Shader = LinearGradient(
    0f,
    0f,
    0f,
    height,
    IntArray(colors.sky.size) { colors.sky[it].second.toArgb() },
    FloatArray(colors.sky.size) { colors.sky[it].first },
    Shader.TileMode.CLAMP
)

/** [icon] with its lines in [color]. */
class IconDrawable(icon: HaliaIcon, color: Color) : Drawable() {

    private val path = addPathNodes(icon.path).toPath().asAndroidPath()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = icon.width
    }

    override fun draw(canvas: Canvas) {
        val scale = bounds.width() / GRID
        canvas.save()
        canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
        canvas.scale(scale, scale)
        canvas.drawPath(path, paint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(filter: ColorFilter?) {
        paint.colorFilter = filter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        const val GRID = 24f
    }
}
