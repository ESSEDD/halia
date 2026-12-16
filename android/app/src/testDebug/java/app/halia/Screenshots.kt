package app.halia

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.halia.design.HaliaColors
import app.halia.design.HaliaTheme
import app.halia.design.appColors
import app.halia.design.skyColors
import app.halia.domain.pause.TimeOfDay
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws screens and compares them with the images in `src/testDebug/screenshots`, one pixel for
 * each dp: the size of the mock-ups, so that they can be laid over each other.
 *
 * After changing a screen on purpose: `./gradlew recordRoborazziDebug`, and look at the images.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "es-rES-w390dp-h844dp-mdpi")
abstract class Screenshots {

    /** [name] in light and in dark. */
    fun app(
        name: String,
        height: Int = 844,
        fontScale: Float = 1f,
        content: @Composable () -> Unit
    ) = listOf(false, true).forEach { dark ->
        shot(name + suffix(dark), appColors(dark), height, fontScale, content)
    }

    /** The same on the sky of [time]. */
    fun sky(
        name: String,
        time: TimeOfDay,
        height: Int = 844,
        fontScale: Float = 1f,
        content: @Composable () -> Unit
    ) = listOf(false, true).forEach { dark ->
        shot(name + suffix(dark), skyColors(time, dark), height, fontScale, content)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun shot(
        name: String,
        colors: HaliaColors,
        height: Int,
        fontScale: Float,
        content: @Composable () -> Unit
    ) {
        RuntimeEnvironment.setQualifiers("+h${height}dp")
        captureRoboImage("src/testDebug/screenshots/$name.png", OPTIONS) {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                HaliaTheme(colors, content)
            }
        }
    }

    private fun suffix(dark: Boolean) = if (dark) "-dark" else ""

    private companion object {
        /** Text is drawn with slightly different edges on each system. */
        val OPTIONS = RoborazziOptions(
            compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f)
        )
    }
}
