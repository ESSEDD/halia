package app.halia.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import app.halia.domain.pause.TimeOfDay

/**
 * Every colour on a screen, by what it is for. There is one set for the app and one for each sky of
 * the pause, in light and dark. Text is at least 4.5:1 and [line] 3:1 against what is behind them.
 *
 * @property sky gradient behind everything, from top to bottom: position to colour.
 * @property sub secondary ink.
 * @property surface cards, and the inside of outlined buttons and fields.
 * @property chip pill behind a short label on the sky; in the tab bar, behind the active icon.
 * @property sheet notice or sheet over something else; in the app, the tab bar.
 * @property line border of outlined buttons and fields.
 * @property solid the filled button, and what is on in a control.
 * @property accent the ring of a countdown.
 * @property track line between rows, and what is left of a countdown or a chart.
 */
@Immutable
data class HaliaColors(
    val sky: List<Pair<Float, Color>>,
    val ink: Color,
    val sub: Color,
    val surface: Color,
    val chip: Color,
    val sheet: Color,
    val line: Color,
    val solid: Color,
    val onSolid: Color,
    val accent: Color,
    val track: Color,
    val scrim: Color,
    val isDark: Boolean
) {
    @Suppress("SpreadOperator") // the only way in, and there are four stops at most
    val skyBrush = Brush.verticalGradient(*sky.toTypedArray())

    /** The ink is light: thin strokes look thinner, so the figures are a little heavier. */
    val isInkLight: Boolean get() = ink.red > 0.5f
}

private val Ink = Color(0xFF1E2433)
private val White = Color(0xFFFFFFFF)

private val AppLight = HaliaColors(
    sky = listOf(
        0f to Color(0xFFBFD7F3),
        0.3f to Color(0xFFDCE8F8),
        0.55f to Color(0xFFF4F6FA),
        1f to Color(0xFFFBF8F3)
    ),
    ink = Ink,
    sub = Color(0xFF4E5668),
    surface = White,
    chip = Color(0xFFDCE8F8),
    sheet = White,
    line = Color(0xFF767E90),
    solid = Ink,
    onSolid = White,
    accent = Color(0xFFB5552E),
    track = Color(0xFFE3E8F0),
    scrim = Color(0x591E2433),
    isDark = false
)

private val AppDark = HaliaColors(
    sky = listOf(
        0f to Color(0xFF0F2238),
        0.4f to Color(0xFF16263A),
        1f to Color(0xFF151A24)
    ),
    ink = Color(0xFFEEF2F8),
    sub = Color(0xFFB8C2D3),
    surface = Color(0xFF1D2A3D),
    chip = Color(0xFF26364D),
    sheet = Color(0xFF121924),
    line = Color(0xFF6F7F96),
    solid = Color(0xFFEEF2F8),
    onSolid = Color(0xFF0F2238),
    accent = Color(0xFFF0A27A),
    track = Color(0xFF2C3B51),
    scrim = Color(0x80000000),
    isDark = true
)

/** The screens inside the app. */
fun appColors(dark: Boolean): HaliaColors = if (dark) AppDark else AppLight

private val DayLight = AppLight.copy(
    sub = Color(0xFF3F4759),
    chip = Color(0xCCFFFFFF),
    sheet = Color(0xFFFBF8F3),
    track = Color(0x2E1E2433)
)

private val SkiesLight = mapOf(
    TimeOfDay.MORNING to DayLight.copy(
        sky = listOf(
            0f to Color(0xFFCFE1F8),
            0.4f to Color(0xFFE6EEFA),
            0.75f to Color(0xFFFBF8F3)
        )
    ),
    TimeOfDay.AFTERNOON to DayLight.copy(
        sky = listOf(
            0f to Color(0xFFBFD7F3),
            0.38f to Color(0xFFDCE8F8),
            0.75f to Color(0xFFF7F8FB)
        )
    ),
    TimeOfDay.SUNSET to DayLight.copy(
        sky = listOf(
            0f to Color(0xFFF7C9A9),
            0.36f to Color(0xFFF4D6DE),
            0.62f to Color(0xFFF8EDEA),
            0.85f to Color(0xFFFBF6F1)
        ),
        sub = Color(0xFF4A3F45)
    ),
    TimeOfDay.NIGHT to HaliaColors(
        sky = listOf(
            0f to Color(0xFF1C2142),
            0.5f to Color(0xFF2A2F5A),
            1f to Color(0xFF3A3B66)
        ),
        ink = Color(0xFFF4F3FB),
        sub = Color(0xFFCFCDE8),
        surface = Color(0xFF353A66),
        chip = Color(0x1FFFFFFF),
        sheet = Color(0xFF262A50),
        line = Color(0xFF9497C4),
        solid = Color(0xFFF4F3FB),
        onSolid = Color(0xFF1C2142),
        accent = Color(0xFFF0A27A),
        track = Color(0x40FFFFFF),
        scrim = Color(0x73000000),
        isDark = false
    )
)

/** Not the light skies upside down: each time of day is dimmed on its own. */
private val SkiesDark = mapOf(
    TimeOfDay.MORNING to darkSky(
        listOf(0f to Color(0xFF1B2540), 0.55f to Color(0xFF2A2E4A), 1f to Color(0xFF3A3040)),
        ink = Color(0xFFF2F1F7),
        sub = Color(0xFFC9C4D6),
        surface = Color(0xFF262E47),
        line = Color(0xFF7E8299),
        onSolid = Color(0xFF1B2540)
    ),
    TimeOfDay.AFTERNOON to darkSky(
        listOf(0f to Color(0xFF0F2238), 0.45f to Color(0xFF16263A), 1f to Color(0xFF151A24)),
        ink = Color(0xFFEEF2F8),
        sub = Color(0xFFB8C2D3),
        surface = Color(0xFF1D2A3D),
        line = Color(0xFF6F7F96),
        onSolid = Color(0xFF0F2238)
    ),
    TimeOfDay.SUNSET to darkSky(
        listOf(0f to Color(0xFF3A2233), 0.45f to Color(0xFF2B1E2E), 1f to Color(0xFF18141E)),
        ink = Color(0xFFF5EEF2),
        sub = Color(0xFFD6C3CF),
        surface = Color(0xFF2E2232),
        line = Color(0xFF8E7E8C),
        onSolid = Color(0xFF2B1E2E)
    ),
    TimeOfDay.NIGHT to darkSky(
        listOf(0f to Color(0xFF0E1124), 0.5f to Color(0xFF171B38), 1f to Color(0xFF20244A)),
        ink = Color(0xFFF4F3FB),
        sub = Color(0xFFC9C7E3),
        surface = Color(0xFF22264A),
        line = Color(0xFF7C80AA),
        onSolid = Color(0xFF0E1124)
    )
)

private fun darkSky(
    sky: List<Pair<Float, Color>>,
    ink: Color,
    sub: Color,
    surface: Color,
    line: Color,
    onSolid: Color
) = HaliaColors(
    sky = sky,
    ink = ink,
    sub = sub,
    surface = surface,
    chip = surface,
    sheet = surface,
    line = line,
    solid = ink,
    onSolid = onSolid,
    accent = Color(0xFFF0A27A),
    track = Color(0x40FFFFFF),
    scrim = Color(0x80000000),
    isDark = true
)

/** What Halia shows over other apps: the sky of the time of day. */
fun skyColors(time: TimeOfDay, dark: Boolean): HaliaColors =
    (if (dark) SkiesDark else SkiesLight).getValue(time)
