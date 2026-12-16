package app.halia.design

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

private const val CIRCLE = "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0"

/** Halia's own icons: lines of one width on a grid of 24. */
enum class HaliaIcon(val path: String, val width: Float = 1.8f) {
    BACK("M15 6l-6 6 6 6"),
    FORWARD("M9 6l6 6-6 6"),
    PLUS("M12 5v14M5 12h14"),
    MINUS("M5 12h14"),
    CHECK("M6.5 12.5l3.5 3.5 7.5-8", width = 2.4f),
    DONE("$CIRCLE M8 12.5l2.6 2.5L16 9.5"),
    PENDING(dashedCircle()),
    INFO("$CIRCLE M12 11v6M12 7.5v.5"),
    CLOCK("$CIRCLE M12 7v5l3 2"),
    QUESTION(
        "$CIRCLE M9.5 9.5a2.5 2.5 0 1 1 3.5 2.3c-.6.3-1 .9-1 1.6v.3M12 17.2v.1"
    ),
    PAUSED("$CIRCLE M10 9v6M14 9v6"),
    HIDDEN(
        "M3 3l18 18M10.6 6.1A9.7 9.7 0 0 1 12 6c5 0 8.5 4.5 9.5 6-.5.8-1.6 2.3-3.2 3.6" +
            "M6.4 7.6C4.6 8.9 3.2 10.6 2.5 12c1 1.5 4.5 6 9.5 6 1.6 0 3-.5 4.3-1.1"
    ),
    TODAY(
        "M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0M12 2v2M12 20v2M4.9 4.9l1.4 1.4" +
            "M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"
    ),
    PROGRESS("M4 20V10M10 20V4M16 20v-7M22 20H2"),
    APPS(tile(3, 3) + tile(14, 3) + tile(3, 14) + tile(14, 14)),
    SETTINGS(
        "M4 7h10M18 7h2M4 17h4M12 17h8M14 7a2 2 0 1 0 4 0a2 2 0 1 0 -4 0" +
            "M8 17a2 2 0 1 0 4 0a2 2 0 1 0 -4 0"
    ),
    CAMERA(
        "M8 3h8a5 5 0 0 1 5 5v8a5 5 0 0 1-5 5H8a5 5 0 0 1-5-5V8a5 5 0 0 1 5-5z" +
            "M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0M17.5 6.5v.1"
    ),
    PLAYER(
        "M6.5 5h11a4 4 0 0 1 4 4v6a4 4 0 0 1-4 4h-11a4 4 0 0 1-4-4V9a4 4 0 0 1 4-4z" +
            "M10 9.5v5l4.5-2.5z"
    ),
    NOTE("M14 4v10.5a3.5 3.5 0 1 1-3.5-3.5M14 4c.4 2.6 2.2 4.2 4.5 4.5"),
    LETTER_F(
        "M8 3h8a5 5 0 0 1 5 5v8a5 5 0 0 1-5 5H8a5 5 0 0 1-5-5V8a5 5 0 0 1 5-5z" +
            "M14.5 8H13a2 2 0 0 0-2 2v11M9 13h5"
    );

    val vector: ImageVector by lazy {
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = addPathNodes(path),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ).build()
    }
}

/** A rounded square of 7 by 7. */
private fun tile(x: Int, y: Int) =
    "M${x + 2} ${y}h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2z"

private fun dashedCircle(): String {
    val dashes = 9
    return (0 until dashes).joinToString("") {
        val from = Math.toRadians(it * 360.0 / dashes)
        val to = Math.toRadians((it + 0.5) * 360.0 / dashes)
        fun at(angle: Double) = "${12 + 9 * cos(angle)} ${12 + 9 * sin(angle)}"
        "M${at(from)}A9 9 0 0 1 ${at(to)}"
    }
}

/** [label] is what TalkBack says; null when the text beside it already says it. */
@Composable
fun HaliaIconImage(
    icon: HaliaIcon,
    label: String?,
    modifier: Modifier = Modifier,
    tint: Color = Halia.colors.ink
) = Icon(icon.vector, label, modifier, tint)
