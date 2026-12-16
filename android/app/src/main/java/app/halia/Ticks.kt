package app.halia

import app.halia.data.HaliaData
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow

/**
 * Emits when something stored changes and every [everyMs], once the data is in memory: what a
 * screen shows also depends on the clock and on permissions, and nobody says when they change.
 */
fun HaliaData.ticks(everyMs: Long): Flow<Unit> {
    val clock = flow {
        awaitLoaded()
        while (true) {
            emit(Unit)
            delay(everyMs)
        }
    }
    return combine(clock, settings.values, history.values) { _, _, _ -> }
}
