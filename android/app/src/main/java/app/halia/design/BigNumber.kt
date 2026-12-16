package app.halia.design

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Halia's signature: the figures large and thin, their units small. On one line, always: with a
 * large system font it stops growing at the width of the screen, where it is the largest text
 * anyway.
 *
 * @param spoken what TalkBack says instead.
 */
@Composable
fun BigNumber(figures: List<Figure>, spoken: String, modifier: Modifier = Modifier) {
    val colors = Halia.colors
    // TextAutoSize also scales its limits with the system font: undo it above the role's own size
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BasicText(
        text = figures.toText(),
        modifier = modifier
            .clearAndSetSemantics { contentDescription = spoken }
            .layout { measurable, constraints ->
                // Figures have nothing over or under them: without the room for accents and tails
                // the blocks around are at the distance they look to be
                val text = measurable.measure(constraints)
                val spare = text.height / 10
                layout(text.width, text.height - 2 * spare) { text.place(0, -spare) }
            },
        style = HaliaType.number.copy(
            color = colors.ink,
            fontWeight = FontWeight(if (colors.isInkLight) 250 else 200)
        ),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(24.sp, (96 * minOf(scale, 1.2f) / scale).sp, 1.sp)
    )
}

/** A word as large as the figures, on one line. */
@Composable
fun BigWord(word: String, modifier: Modifier = Modifier) {
    val colors = Halia.colors
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BasicText(
        text = word.uppercase(),
        // In capitals it could be read letter by letter
        modifier = modifier.clearAndSetSemantics { contentDescription = word },
        style = HaliaType.number.copy(
            color = colors.ink,
            fontWeight = FontWeight(if (colors.isInkLight) 250 else 200),
            letterSpacing = 0.04.em
        ),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(24.sp, (96 / scale).sp, 1.sp)
    )
}

private fun List<Figure>.toText(): AnnotatedString = buildAnnotatedString {
    this@toText.forEachIndexed { i, (value, unit) ->
        if (i > 0) withStyle(SpanStyle(fontSize = 0.6.em)) { append(" ") }
        withStyle(SpanStyle(letterSpacing = (-0.02).em)) { append(value) }
        withStyle(SpanStyle(fontSize = 0.25.em)) { append(" ") }
        withStyle(SpanStyle(fontSize = 0.3125.em)) { append(unit) }
    }
}

/** A figure and its unit: "13" and "min". */
data class Figure(val value: String, val unit: String)
