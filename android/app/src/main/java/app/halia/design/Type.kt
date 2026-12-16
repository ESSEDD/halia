package app.halia.design

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.halia.R

@OptIn(ExperimentalTextApi::class)
private fun outfit(weight: Int) = Font(
    R.font.outfit,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight))
)

/** The only typeface. One variable file; these are the weights in use. */
val Outfit = FontFamily(listOf(200, 250, 300, 400, 600, 700).map(::outfit))

private fun style(size: TextUnit, weight: Int, lineHeight: Float) = TextStyle(
    fontFamily = Outfit,
    fontSize = size,
    fontWeight = FontWeight(weight),
    lineHeight = lineHeight.em,
    lineHeightStyle = LineHeightStyle(
        LineHeightStyle.Alignment.Center,
        LineHeightStyle.Trim.None
    )
)

/** The six roles of the type scale. There are no other sizes. */
object HaliaType {
    /** The hero figure. Its unit is 30 sp: see [BigNumber]. */
    val number = style(96.sp, weight = 200, lineHeight = 1f)

    /** The name of the screen, the question of the pause. */
    val title = style(28.sp, weight = 700, lineHeight = 1.2f)
        .copy(letterSpacing = (-0.3).sp, lineBreak = LineBreak.Heading)

    /** What Halia says. */
    val line = style(20.sp, weight = 600, lineHeight = 1.3f)

    val text = style(17.sp, weight = 400, lineHeight = 1.4f)

    /** Actions, and the name of a row. */
    val button = style(17.sp, weight = 700, lineHeight = 1.3f)

    /** Context and captions. */
    val label = style(15.sp, weight = 700, lineHeight = 1.3f)
}

/** For the few Material components in use. */
internal val MaterialType = with(HaliaType) {
    Typography(
        displayLarge = style(57.sp, weight = 400, lineHeight = 1.1f),
        displayMedium = style(45.sp, weight = 400, lineHeight = 1.1f),
        displaySmall = style(36.sp, weight = 400, lineHeight = 1.1f),
        headlineLarge = title,
        headlineMedium = title,
        headlineSmall = title,
        titleLarge = line,
        titleMedium = button,
        titleSmall = label,
        bodyLarge = text,
        bodyMedium = text,
        bodySmall = label,
        labelLarge = button,
        labelMedium = label,
        labelSmall = label
    )
}
