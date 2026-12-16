package app.halia

import app.halia.data.HaliaData
import app.halia.domain.history.HistoryEvent
import javax.inject.Inject

/** Records what happens, now, and keeps the widget up to date with it. */
class Recorder @Inject constructor(
    data: HaliaData,
    private val widget: dagger.Lazy<WidgetUpdater>
) {

    private val history = data.history

    /** @param app the package name, also one of those that count as the same app. */
    fun record(app: String, event: (app: String, atMs: Long) -> HistoryEvent) {
        history.record(event(AppTargets.canonicalKey(app), System.currentTimeMillis()))
        widget.get().requestUpdate()
    }
}
