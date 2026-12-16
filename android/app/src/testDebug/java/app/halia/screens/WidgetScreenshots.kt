package app.halia.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.SizeF
import app.halia.Samples
import app.halia.design.skyColors
import app.halia.domain.pause.TimeOfDay
import app.halia.today.Stopped
import app.halia.today.TodayState
import app.halia.today.WidgetImage
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The sizes of the mock-ups, one over the other: two columns, four, and other shapes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "es-rES-w390dp-h844dp-mdpi")
class WidgetScreenshots {

    private fun state(goals: Map<String, Int> = Samples.goalsByApp) = TodayState.of(
        now = Samples.now,
        today = Samples.day,
        looks = Samples.apps,
        goals = goals,
        stopped = null
    ).also { check(it.minutes == 65) }

    @Test
    fun `over the goal`() = draw("widget", state())

    @Test
    fun `within the goal`() = draw(
        "widget-within",
        state(
            Samples.goalsByApp.mapValues {
                it.value +
                    10
            }
        )
    )

    @Test
    fun `while Halia is off`() = draw(
        "widget-stopped",
        state().copy(stopped = Stopped(Samples.date.atTime(15, 30)))
    )

    @Test
    @Config(fontScale = 2f)
    fun `with large text`() = draw("widget-large-text", state())

    private fun draw(name: String, state: TodayState) = listOf(false, true).forEach { dark ->
        val screen = Bitmap.createBitmap(390, 700, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(screen)
        canvas.drawColor(if (dark) Color.DKGRAY else Color.LTGRAY)
        val image = WidgetImage(RuntimeEnvironment.getApplication(), state)
        var top = 18f
        listOf(SizeF(171f, 184f), SizeF(354f, 184f), SizeF(354f, 90f), SizeF(120f, 110f)).forEach {
            canvas.drawBitmap(image.draw(it, skyColors(TimeOfDay.AFTERNOON, dark)), 18f, top, null)
            top += it.height + 18f
        }
        screen.captureRoboImage(
            "src/testDebug/screenshots/$name${if (dark) "-dark" else ""}.png"
        )
    }
}
