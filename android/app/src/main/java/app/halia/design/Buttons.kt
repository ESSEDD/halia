package app.halia.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal fun Modifier.button(shape: Shape, onClick: () -> Unit, enabled: Boolean = true) =
    clip(shape).clickable(enabled = enabled, role = Role.Button, onClick = onClick)

private val Pill = RoundedCornerShape(50)

/**
 * The filled button. On a pause it is always the last one and always the way out, so a tap out of
 * habit never goes in.
 */
@Composable
fun FilledPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 58.dp
) = PillRow(
    modifier.button(Pill, onClick).background(Halia.colors.solid),
    minHeight
) { PillText(text, Halia.colors.onSolid) }

/** Every other choice. With [left] it is a wait: it cannot be pressed until there is none left. */
@Composable
fun OutlinedPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 58.dp,
    icon: HaliaIcon? = null,
    left: Float = 0f,
    enabled: Boolean = true
) {
    val waiting = left > 0f
    val canPress = enabled && !waiting
    PillRow(
        modifier
            .button(Pill, onClick, enabled = canPress)
            .background(Halia.colors.surface)
            .border(1.5.dp, Halia.colors.line, Pill),
        minHeight
    ) {
        if (waiting) CountdownRing(left)
        if (icon != null) HaliaIconImage(icon, null, Modifier.size(22.dp))
        PillText(text, if (canPress) Halia.colors.ink else Halia.colors.sub)
    }
}

@Composable
private fun PillRow(modifier: Modifier, minHeight: Dp, content: @Composable RowScope.() -> Unit) =
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .padding(horizontal = 22.dp, vertical = 8.dp),
        Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
        content
    )

@Composable
private fun RowScope.PillText(text: String, color: Color) = Text(
    text,
    Modifier.weight(1f, fill = false),
    color,
    textAlign = TextAlign.Center,
    style = HaliaType.button
)

/** Runs out clockwise: [left] goes from 1 to 0. */
@Composable
private fun CountdownRing(left: Float) {
    val colors = Halia.colors
    Canvas(Modifier.size(24.dp)) {
        val width = 3.dp.toPx()
        val side = 18.dp.toPx()
        val corner = Offset((size.width - side) / 2, (size.height - side) / 2)
        val line = Stroke(width, cap = StrokeCap.Round)
        drawCircle(colors.track, side / 2, style = line)
        drawArc(
            colors.accent,
            startAngle = -90f,
            sweepAngle = 360f * left,
            useCenter = false,
            topLeft = corner,
            size = Size(side, side),
            style = line
        )
    }
}

/** A round outlined button, 48 dp. */
@Composable
internal fun RoundButton(icon: HaliaIcon, label: String, onClick: () -> Unit, enabled: Boolean) {
    Row(
        Modifier
            .size(48.dp)
            .button(CircleShape, onClick, enabled)
            .background(Halia.colors.surface)
            .border(1.5.dp, Halia.colors.line, CircleShape),
        Arrangement.Center,
        Alignment.CenterVertically
    ) {
        val tint = if (enabled) Halia.colors.ink else Halia.colors.line
        HaliaIconImage(icon, label, Modifier.size(22.dp), tint)
    }
}
