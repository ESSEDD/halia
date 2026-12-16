package app.halia

import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.widget.TextView
import app.halia.domain.history.HistoryEvent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** What Android creates by itself, with no screen open, gets what it needs. */
@RunWith(RobolectricTestRunner::class)
class WiringTest {

    private val context = RuntimeEnvironment.getApplication() as HaliaApp

    @Before
    fun load() = runBlocking {
        context.data.awaitLoaded()
        context.data.settings.update { it.copy(onboardingDone = true, summaries = true) }
        context.data.history.record(
            HistoryEvent.Usage(AppTargets.YOUTUBE, System.currentTimeMillis(), 600)
        )
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test
    fun `the receivers post their notifications`() {
        val notifications = shadowOf(context.getSystemService(NotificationManager::class.java))
        listOf(NightSummaryReceiver(), WeeklySummaryReceiver(), HaliaGuardReceiver())
            .forEachIndexed { i, receiver ->
                receiver.onReceive(context, Intent())
                assertEquals(receiver.javaClass.simpleName, i + 1, notifications.size())
            }
    }

    @Test
    fun `the widget shows the usage of today`() {
        val widgets = shadowOf(AppWidgetManager.getInstance(context))
        val id = widgets.createWidget(HaliaWidget::class.java, R.layout.widget_halia)
        val shown = widgets.getViewFor(id).findViewById<TextView>(R.id.w_used).text
        assertTrue("$shown", "10" in shown)
    }

    @Test
    fun `the accessibility service is created with its dependencies`() {
        val service = Robolectric.buildService(AntiScrollAccessibilityService::class.java)
            .create()
            .get()
        assertNotNull(service.loadedSupervision.get())
        assertEquals(context.data, service.data)
    }
}
