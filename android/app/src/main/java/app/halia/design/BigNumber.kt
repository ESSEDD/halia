package app.halia.design

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        style = HaliaType.number.copy(
            color = colors.ink,
            fontWeight = FontWeight(if (colors.isInkLight) 250 else 200)
        ),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(24.sp, (96 * minOf(scale, 1.2f) / scale).sp, 1.sp)
    )
}

private fun List<Figure>.toText(): AnnotatedString = buildAnnotatedString {
    this@toText.forEachIndexed { i, (value, unit) ->
        withStyle(SpanStyle(letterSpacing = (-0.02).em)) { append(value.dropLast(1)) }
        withStyle(SpanStyle(letterSpacing = 0.05.em)) { append(value.takeLast(1)) }
        val small = SpanStyle(fontSize = 0.3125.em)
        withStyle(small) { append(unit.dropLast(1)) }
        val gap = if (i == lastIndex) 0f else 0.53f
        withStyle(small.copy(letterSpacing = gap.em)) { append(unit.takeLast(1)) }
    }
}

/** A figure and its unit: "13" and "min". */
data class Figure(val value: String, val unit: String)
