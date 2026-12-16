package app.halia.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.halia.R
import app.halia.data.settings.FocusSchedule
import app.halia.data.settings.Settings
import app.halia.design.CardLine
import app.halia.design.Gap
import app.halia.design.Halia
import app.halia.design.HaliaCard
import app.halia.design.HaliaIcon
import app.halia.design.OpenAndSwitchRow
import app.halia.design.OutlinedPill
import app.halia.wait.Lowering
import app.halia.words.hours
import java.time.LocalDateTime

/** The hours in which the pause is longer or an app does not open. */
@Composable
fun SchedulesPage(
    settings: Settings,
    actions: PageActions,
    onOpen: (FocusSchedule) -> Unit,
    onAdd: () -> Unit
) = Page(
    stringResource(R.string.schedules),
    stringResource(R.string.schedules_text),
    actions.onBack
) {
    if (settings.focusSchedules.isNotEmpty()) {
        HaliaCard {
            settings.focusSchedules.forEachIndexed { i, schedule ->
                if (i > 0) CardLine()
                OpenAndSwitchRow(
                    title = schedule.name,
                    detail = null,
                    summary = LocalContext.current.resources.hours(schedule),
                    checked = schedule.enabled,
                    switchLabel = stringResource(R.string.schedule_switch, schedule.name),
                    onOpen = { onOpen(schedule) },
                    onSwitch = { actions.save(schedule, schedule.copy(enabled = it)) }
                )
            }
        }
        Gap(Halia.block)
    }
    OutlinedPill(stringResource(R.string.schedules_add), onAdd, icon = HaliaIcon.PLUS)
}

/**
 * Stores [after], or deletes the schedule when it is null. If the schedule is in force and asks for
 * less from now on, it has to wait.
 *
 * @return true when it is done, false when it has to wait.
 */
fun PageActions.save(before: FocusSchedule?, after: FocusSchedule?): Boolean {
    if (before != null && before.isWeakenedBy(after, LocalDateTime.now())) {
        onLower(Lowering.WeakenSchedule(before, after))
        return false
    }
    onChange { settings ->
        if (after == null) {
            settings.copy(
                focusSchedules = settings.focusSchedules.filterNot {
                    it.id == before?.id
                }
            )
        } else {
            settings.withSchedule(after)
        }
    }
    return true
}

internal fun FocusSchedule.isWeakenedBy(after: FocusSchedule?, now: LocalDateTime): Boolean {
    if (!isActiveAt(now)) return false
    return after == null ||
        !after.isActiveAt(now) ||
        (block && !after.block) ||
        !after.apps.containsAll(apps)
}
