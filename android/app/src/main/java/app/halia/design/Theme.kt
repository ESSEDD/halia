package app.halia.design

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

private val LocalColors = staticCompositionLocalOf<HaliaColors> { error("Not inside HaliaTheme") }

object Halia {
    val colors: HaliaColors
        @Composable
        @ReadOnlyComposable
        get() = LocalColors.current

    /** Distances in use: screen edge, between blocks, between buttons, label to its title. */
    val screen = 24.dp
    val block = 24.dp
    val header = 32.dp
    val buttons = 12.dp
    val small = 8.dp
}

/** Material underneath, with Halia's [colors], for the few components taken from it. */
@Composable
fun HaliaTheme(colors: HaliaColors, content: @Composable () -> Unit) {
    val scheme = remember(colors) {
        val base = if (colors.isInkLight) darkColorScheme() else lightColorScheme()
        base.copy(
            primary = colors.solid,
            onPrimary = colors.onSolid,
            primaryContainer = colors.chip,
            onPrimaryContainer = colors.ink,
            secondaryContainer = colors.chip,
            onSecondaryContainer = colors.ink,
            tertiaryContainer = colors.chip,
            onTertiaryContainer = colors.ink,
            background = colors.surface,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            onSurfaceVariant = colors.sub,
            surfaceContainerHigh = colors.surface,
            surfaceContainerHighest = colors.track,
            outline = colors.line
        )
    }
    MaterialTheme(scheme, typography = MaterialType) {
        CompositionLocalProvider(
            LocalColors provides colors,
            LocalContentColor provides colors.ink,
            LocalTextStyle provides HaliaType.text,
            content = content
        )
    }
}
