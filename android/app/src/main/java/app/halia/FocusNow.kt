package app.halia

import app.halia.data.HaliaData
import app.halia.data.settings.FocusSchedule
import app.halia.domain.schedule.FocusRules
import java.time.LocalDateTime
import javax.inject.Inject

/** The schedules, at this moment and for one app. None applies to an app that is off. */
class FocusNow @Inject constructor(data: HaliaData) {

    private val settings = data.settings

    /** The one in force; one that lets nobody in wins over one that makes the pause longer. */
    fun on(app: String): FocusSchedule? {
        val now = LocalDateTime.now()
        return FocusRules.strongest(schedules(app).filter { it.isActiveAt(now) }) { it.block }
    }

    /** Until the next one starts, or null if there is none. */
    fun millisUntilNext(app: String): Long? {
        val now = LocalDateTime.now()
        return schedules(app).mapNotNull { it.millisUntilNextStart(now) }.minOrNull()
    }

    private fun schedules(app: String) = settings.value.schedules(AppTargets.canonicalKey(app))
}
