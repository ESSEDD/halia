package app.halia

import app.halia.data.HaliaData
import app.halia.data.settings.FocusSchedule
import app.halia.domain.schedule.FocusRules
import java.time.LocalDateTime
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** "Horarios de foco": reading and changing the [FocusSchedule]s, and how v1 shows them. */
@Singleton
class FocusStore @Inject constructor(data: HaliaData) {

    private val settings = data.settings

    fun load(): List<FocusSchedule> = settings.value.focusSchedules

    fun upsert(schedule: FocusSchedule) = change { list ->
        if (list.any { it.id == schedule.id }) {
            list.map { if (it.id == schedule.id) schedule else it }
        } else {
            list + schedule
        }
    }

    fun delete(id: String) = change { list -> list.filterNot { it.id == id } }

    private fun change(change: (List<FocusSchedule>) -> List<FocusSchedule>) =
        settings.update { it.copy(focusSchedules = change(it.focusSchedules)) }

    /** The active window that affects [packageName]; a total block wins over a long pause. */
    fun activeFor(packageName: String, now: LocalDateTime = LocalDateTime.now()): FocusSchedule? =
        FocusRules.strongest(affecting(packageName).filter { it.isActiveAt(now) }) { it.block }

    fun activeAny(now: LocalDateTime = LocalDateTime.now()): FocusSchedule? =
        FocusRules.strongest(load().filter { it.isActiveAt(now) }) { it.block }

    /** Next start among windows affecting [packageName], in ms (to re-check while in the app). */
    fun millisUntilNextStart(packageName: String, now: LocalDateTime = LocalDateTime.now()): Long? =
        affecting(packageName).mapNotNull { it.millisUntilNextStart(now) }.minOrNull()

    private fun affecting(packageName: String) =
        load().filter { AppTargets.canonicalKey(packageName) in it.apps }

    companion object {
        val ICONS =
            listOf(
                R.drawable.ic_work,
                R.drawable.ic_menu_book,
                R.drawable.ic_bedtime,
                R.drawable.ic_self_improvement,
                R.drawable.ic_computer
            )
        val ICON_LABELS = listOf("Trabajo", "Estudio", "Noche", "Pausa", "Foco")
        val DAY_LETTERS = listOf("L", "M", "X", "J", "V", "S", "D")

        fun fmt(min: Int): String = "%02d:%02d".format(Locale.getDefault(), min / 60, min % 60)

        /** What the editor starts from: Mon–Fri, 09:00–14:00. */
        fun draft(apps: Set<String>) = FocusSchedule(
            id = UUID.randomUUID().toString(),
            name = ICON_LABELS.first(),
            days = 0b0011111,
            start = 9 * 60,
            end = 14 * 60,
            apps = apps
        )
    }
}
