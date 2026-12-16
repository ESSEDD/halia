package app.halia.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/** A bar split in parts as wide as their amount. [spoken] is what TalkBack says. */
@Composable
fun SplitBar(parts: List<Pair<Color, Int>>, spoken: String) = Row(
    Modifier
        .fillMaxWidth()
        .height(16.dp)
        .clip(CircleShape)
        .clearAndSetSemantics { contentDescription = spoken },
    Arrangement.spacedBy(2.dp)
) {
    parts.filter { it.second > 0 }.forEach { (color, amount) ->
        Box(Modifier.weight(amount.toFloat()).fillMaxHeight().background(color))
    }
}

private const val SQUARES_PER_ROW = 13

/** One square for each unit, 13 in a row. */
@Composable
fun Squares(parts: List<Pair<Color, Int>>, spoken: String) {
    val squares = parts.flatMap { (color, count) -> List(count) { color } }
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        Arrangement.spacedBy(4.dp)
    ) {
        squares.chunked(SQUARES_PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
                repeat(SQUARES_PER_ROW) { i ->
                    val place = Modifier.weight(1f).aspectRatio(1f)
                    val color = row.getOrElse(i) { Color.Transparent }
                    Box(place.background(color, RoundedCornerShape(5.dp)))
                }
            }
        }
    }
}

private fun DrawScope.drawDot(center: Offset, side: Float, color: Color, filled: Boolean) {
    if (filled) {
        drawCircle(color, side / 2, center)
    } else {
        val width = minOf(2.5.dp.toPx(), side / 4)
        drawCircle(color, (side - width) / 2, center, style = Stroke(width))
    }
}

private const val ROWS_AT_FULL_SIZE = 8

/**
 * Columns of dots, filled or hollow, that grow from a base line, paler after the column of [now].
 * With more than eight in a column they all shrink, so that the card does not grow.
 */
@Composable
fun DotColumns(columns: List<List<Pair<Color, Boolean>>>, now: Int, spoken: String) {
    val colors = Halia.colors
    val tallest = columns.maxOf { it.size }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height((16 * tallest.coerceIn(2, ROWS_AT_FULL_SIZE) + 6).dp)
            .clearAndSetSemantics { contentDescription = spoken }
    ) {
        val gap = 2.dp.toPx()
        val base = 3.dp.toPx()
        val width = size.width / columns.size
        val step = minOf(16.dp.toPx(), (size.height - 2 * base) / tallest.coerceAtLeast(1))
        columns.forEachIndexed { i, dots ->
            val y = size.height - base / 2
            drawLine(
                if (i <= now) colors.track else colors.track.copy(alpha = 0.6f),
                Offset(i * width + gap + base / 2, y),
                Offset((i + 1) * width - gap - base / 2, y),
                base,
                StrokeCap.Round
            )
            dots.forEachIndexed { row, (color, filled) ->
                val center =
                    Offset((i + 0.5f) * width, size.height - 2 * base - step * (row + 0.5f))
                drawDot(center, step - gap, color, filled)
            }
        }
    }
}

/** Labels spread evenly under a chart, the first and the last at its edges. */
@Composable
fun Axis(labels: List<String>) = Layout(
    content = { labels.forEach { Text(it, color = Halia.colors.sub, style = HaliaType.label) } },
    modifier = Modifier.fillMaxWidth().clearAndSetSemantics {}
) { measurables, constraints ->
    val texts = measurables.map { it.measure(Constraints()) }
    layout(constraints.maxWidth, texts.maxOf { it.height }) {
        var free = 0
        texts.forEachIndexed { i, text ->
            val middle = constraints.maxWidth * i / (texts.size - 1)
            val room = (constraints.maxWidth - text.width).coerceAtLeast(0)
            val x = (middle - text.width / 2).coerceIn(0, room)
            // With a large font there is no room for all of them
            if (x >= free) {
                text.place(x, 0)
                free = x + text.width + 8.dp.roundToPx()
            }
        }
    }
}

/** What a filled or a hollow dot means. */
@Composable
fun KeyDot(filled: Boolean, text: String) = Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    val color = Halia.colors.sub
    Canvas(Modifier.size(14.dp)) { drawDot(center, size.minDimension, color, filled) }
    Label(text)
}
