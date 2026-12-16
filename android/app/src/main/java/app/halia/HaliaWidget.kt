package app.halia

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.widget.RemoteViews
import app.halia.data.HaliaData
import app.halia.data.settings.Theme
import app.halia.design.isDark
import app.halia.design.skyColors
import app.halia.domain.pause.TimeOfDay
import app.halia.today.TodayReader
import app.halia.today.WidgetImage
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Today on the home screen. Android never asks for it: it changes with what is recorded. */
@AndroidEntryPoint
class HaliaWidget : AppWidgetProvider() {

    @Inject lateinit var data: HaliaData

    @Inject lateinit var updater: WidgetUpdater

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        whenLoaded(data) { updater.render(manager, ids) }
    }

    /** The user made it larger or smaller. */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        options: Bundle
    ) {
        whenLoaded(data) { updater.render(manager, intArrayOf(id)) }
    }
}

/** Draws [HaliaWidget]. */
@Singleton
class WidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val data: HaliaData,
    private val today: TodayReader
) {

    @Volatile private var lastUpdateMs = 0L

    /** Something was recorded. Redraws at most every 30 s. */
    fun requestUpdate() {
        if (SystemClock.elapsedRealtime() - lastUpdateMs >= MIN_INTERVAL_MS) updateAll()
    }

    fun updateAll() {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, HaliaWidget::class.java))
        if (ids.isNotEmpty()) render(manager, ids)
    }

    fun render(manager: AppWidgetManager, ids: IntArray) {
        lastUpdateMs = SystemClock.elapsedRealtime()
        val state = today.read()
        val image = WidgetImage(context, state)
        val time = TimeOfDay.of(state.now.hour)
        ids.forEach { id ->
            val (upright, onItsSide) = sizes(manager.getAppWidgetOptions(id))
            val views = views(image, upright, time)
            val both = if (upright == onItsSide) {
                views
            } else {
                RemoteViews(views(image, onItsSide, time), views)
            }
            manager.updateAppWidget(id, both)
        }
    }

    private fun views(image: WidgetImage, size: SizeF, time: TimeOfDay): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_halia)
        fun draw(dark: Boolean) = image.draw(size, skyColors(time, dark))
        val theme = data.settings.value.theme
        if (theme == Theme.SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Both, so that it changes with the phone and not with the next minute recorded
            val light = Icon.createWithBitmap(draw(dark = false))
            val dark = Icon.createWithBitmap(draw(dark = true))
            views.setIcon(R.id.widget, "setImageIcon", light, dark)
        } else {
            views.setImageViewBitmap(R.id.widget, draw(context.isDark(theme)))
        }
        views.setContentDescription(R.id.widget, image.spoken)
        views.setOnClickPendingIntent(R.id.widget, open())
        return views
    }

    private fun open() = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** With the phone upright and on its side, in dp. */
    private fun sizes(options: Bundle): Pair<SizeF, SizeF> {
        fun size(width: String, height: String) = SizeF(
            options.getInt(width).takeIf { it > 0 }?.toFloat() ?: USUAL.width,
            options.getInt(height).takeIf { it > 0 }?.toFloat() ?: USUAL.height
        )
        return size(
            AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
            AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
        ) to size(
            AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,
            AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
        )
    }

    private companion object {
        const val MIN_INTERVAL_MS = 30_000L

        /** For a launcher that does not say. */
        val USUAL = SizeF(354f, 184f)
    }
}
