package app.halia.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.view.Gravity
import android.view.View
import android.view.View.MeasureSpec
import android.view.WindowManager
import app.halia.AppTargets
import app.halia.HaliaApp
import app.halia.R
import app.halia.Recorder
import app.halia.Samples
import app.halia.design.HaliaColors
import app.halia.design.skyColors
import app.halia.domain.pause.TimeOfDay
import app.halia.service.Hint
import app.halia.service.OverlayWindow
import app.halia.service.PanelCover
import app.halia.service.TabCover
import app.halia.service.TimeLeftLine
import app.halia.service.TimeLeftPill
import app.halia.service.TimeLeftView
import app.halia.service.TimeUpNotice
import app.halia.words.hidden
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowWindowManagerImpl

/** What Halia draws over other apps, on a plain grey instead of the app. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "es-rES-w390dp-h844dp-mdpi")
class OverlayScreenshots {

    private val app = RuntimeEnvironment.getApplication() as HaliaApp
    private val windows = app.getSystemService(WindowManager::class.java)
    private val views get() = Shadow.extract<ShadowWindowManagerImpl>(windows).views

    @Test
    fun `Explore, with the time left in a pill`() = draw("overlay-explore") { colors ->
        timeLeft(TimeLeftPill(app, colors())) {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        }
        val words = words(R.string.explore, R.string.explore_title, R.string.explore_text)
        PanelCover(app, colors).showOver(Rect(0, 130, 390, 770), words)
    }

    @Test
    fun `the Shorts tab and shelf, with a message and the time left in a line`() =
        draw("overlay-shorts") { colors ->
            timeLeft(TimeLeftLine(app, colors())) {
                width = WindowManager.LayoutParams.MATCH_PARENT
                height = 4
            }
            val words = words(R.string.shorts, R.string.shorts_title, R.string.shelf_text)
            PanelCover(app, colors).showOver(Rect(0, 160, 390, 470), words)
            PanelCover(app, colors, minHeight = 36).showOver(Rect(0, 600, 390, 690), words)
            val tab = TabCover(app, Recorder(app.data) { error("Nothing is tapped") }, colors)
            tab.showOver(Rect(78, 788, 156, 844), AppTargets.YOUTUBE, Rect(105, 796, 129, 820), "")
            Hint(app, colors) { tab.top }.show(app.getString(R.string.next_video))
        }

    @Test
    fun `the time is over`() {
        val name = Samples.instagram.name
        draw("overlay-time-up") { TimeUpNotice(app, it) { -1 }.showCard(name, 10) }
        draw("overlay-time-up-chip") { TimeUpNotice(app, it) { -1 }.showChip(name) }
        RuntimeEnvironment.setFontScale(2f)
        draw("overlay-time-up-large-text") { TimeUpNotice(app, it) { -1 }.showCard(name, 10) }
        draw("overlay-time-up-chip-large-text") { TimeUpNotice(app, it) { -1 }.showChip(name) }
        RuntimeEnvironment.setFontScale(1f)
    }

    private fun words(name: Int, title: Int, text: Int) = PanelCover.Words(
        app.resources.hidden(name),
        app.getString(title),
        app.getString(text)
    )

    /** Without the clock, which would change the image. */
    private fun timeLeft(view: TimeLeftView, place: WindowManager.LayoutParams.() -> Unit) {
        view.update(seconds = 45, progress = 0.6f)
        OverlayWindow(app).show(view.view, flags = 0) {
            y = 28
            place()
        }
    }

    private fun draw(name: String, show: (() -> HaliaColors) -> Unit) =
        listOf(false, true).forEach { dark ->
            views.toList().forEach(windows::removeViewImmediate)
            show { skyColors(TimeOfDay.AFTERNOON, dark) }
            val screen = Bitmap.createBitmap(390, 844, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(screen)
            canvas.drawColor(if (dark) Color.DKGRAY else Color.LTGRAY)
            views.forEach { it.drawOn(canvas) }
            screen.captureRoboImage(
                "src/testDebug/screenshots/$name${if (dark) "-dark" else ""}.png"
            )
        }

    /** Where its window would be. */
    private fun View.drawOn(canvas: Canvas) {
        val place = layoutParams as WindowManager.LayoutParams
        measure(spec(place.width, canvas.width), spec(place.height, canvas.height))
        layout(0, 0, measuredWidth, measuredHeight)
        val at = Rect()
        val screen = Rect(0, 0, canvas.width, canvas.height)
        Gravity.apply(place.gravity, width, height, screen, place.x, place.y, at)
        canvas.save()
        canvas.translate(at.left.toFloat(), at.top.toFloat())
        draw(canvas)
        canvas.restore()
    }

    private fun spec(size: Int, screen: Int) = when (size) {
        WindowManager.LayoutParams.MATCH_PARENT ->
            MeasureSpec.makeMeasureSpec(screen, MeasureSpec.EXACTLY)

        WindowManager.LayoutParams.WRAP_CONTENT ->
            MeasureSpec.makeMeasureSpec(screen, MeasureSpec.AT_MOST)

        else -> MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
    }
}
