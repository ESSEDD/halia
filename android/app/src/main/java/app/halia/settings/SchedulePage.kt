package app.halia.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.data.settings.FocusSchedule
import app.halia.design.AppIcon
import app.halia.design.AppLook
import app.halia.design.BackHeader
import app.halia.design.BasicRow
import app.halia.design.CheckLook
import app.halia.design.FilledPill
import app.halia.design.Gap
import app.halia.design.GroupTitle
import app.halia.design.Halia
import app.halia.design.HaliaCard
import app.halia.design.HaliaField
import app.halia.design.HaliaType
import app.halia.design.Label
import app.halia.design.OutlinedPill
import app.halia.design.RadioRow
import app.halia.design.RowsCard
import app.halia.design.ScrollingScreen
import app.halia.words.dayName
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.UUID
import kotlinx.serialization.json.Json

/** A schedule that does not exist yet: from Monday to Friday, in the morning, in every app. */
fun newSchedule(name: String, apps: List<AppLook>) = FocusSchedule(
    id = UUID.randomUUID().toString(),
    name = name,
    days = 0b0011111,
    start = 9 * 60,
    end = 14 * 60,
    block = false,
    apps = apps.map { it.packageName }.toSet()
)

private val ScheduleSaver = Saver<FocusSchedule, String>(
    save = { Json.encodeToString(FocusSchedule.serializer(), it) },
    restore = { Json.decodeFromString(FocusSchedule.serializer(), it) }
)

/** Creates or changes a schedule. Nothing is stored until it is saved. */
@Composable
fun SchedulePage(
    initial: FocusSchedule,
    isNew: Boolean,
    apps: List<AppLook>,
    onBack: () -> Unit,
    onSave: (FocusSchedule?) -> Unit
) = ScrollingScreen {
    var draft by rememberSaveable(stateSaver = ScheduleSaver) { mutableStateOf(initial) }
    BackHeader(
        if (isNew) stringResource(R.string.schedule_new) else initial.name,
        onBack
    )
    Gap(Halia.block)
    HaliaField(
        stringResource(R.string.schedule_name),
        draft.name,
        { draft = draft.copy(name = it) }
    )
    GroupTitle(stringResource(R.string.schedule_days))
    Days(draft) { draft = it }
    GroupTitle(stringResource(R.string.schedule_hours))
    RowsCard(
        rows = arrayOf(
            {
                TimeRow(stringResource(R.string.from), draft.start) {
                    draft = draft.copy(start = it)
                }
            },
            { TimeRow(stringResource(R.string.until), draft.end) { draft = draft.copy(end = it) } }
        )
    )
    GroupTitle(stringResource(R.string.schedule_what))
    What(draft.block) { draft = draft.copy(block = it) }
    GroupTitle(stringResource(R.string.schedule_apps))
    Apps(draft, apps) { draft = it }
    Gap(Halia.block)
    if (draft.days == 0 || draft.apps.isEmpty() || draft.start == draft.end) {
        Label(stringResource(R.string.schedule_missing), Modifier.padding(horizontal = 4.dp))
    } else {
        val unnamed = stringResource(R.string.schedule_new)
        FilledPill(
            stringResource(R.string.schedule_save),
            { onSave(draft.copy(name = draft.name.trim().ifEmpty { unnamed })) }
        )
    }
    if (!isNew) {
        Gap(Halia.buttons)
        OutlinedPill(stringResource(R.string.schedule_delete), { onSave(null) })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Days(draft: FocusSchedule, onChange: (FocusSchedule) -> Unit) = FlowRow(
    Modifier.fillMaxWidth(),
    Arrangement.SpaceBetween,
    Arrangement.spacedBy(4.dp)
) {
    val colors = Halia.colors
    val res = LocalContext.current.resources
    DayOfWeek.entries.forEach { day ->
        val isOn = draft.hasDay(day.ordinal)
        val name = res.dayName(day, TextStyle.FULL)
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .toggleable(isOn, role = Role.Checkbox) {
                    onChange(draft.copy(days = draft.days xor (1 shl day.ordinal)))
                }
                .semantics { contentDescription = name }
                .padding(2.dp)
                .background(if (isOn) colors.solid else colors.surface, CircleShape)
                .border(1.5.dp, if (isOn) colors.solid else colors.line, CircleShape),
            Alignment.Center
        ) {
            Text(
                res.dayName(day, TextStyle.NARROW),
                color = if (isOn) colors.onSolid else colors.ink,
                style = HaliaType.button
            )
        }
    }
}

@Composable
private fun What(isBlock: Boolean, onChange: (Boolean) -> Unit) = RowsCard(
    rows = arrayOf(
        {
            RadioRow(
                stringResource(R.string.schedule_longer),
                stringResource(R.string.schedule_longer_text),
                !isBlock
            ) { onChange(false) }
        },
        {
            RadioRow(
                stringResource(R.string.schedule_block),
                stringResource(R.string.schedule_block_text),
                isBlock
            ) { onChange(true) }
        }
    )
)

@Composable
private fun Apps(draft: FocusSchedule, apps: List<AppLook>, onChange: (FocusSchedule) -> Unit) =
    HaliaCard {
        apps.forEach { app ->
            val isOn = app.packageName in draft.apps
            BasicRow(
                app.name,
                null,
                Modifier.toggleable(isOn, role = Role.Checkbox) {
                    val chosen =
                        if (it) draft.apps + app.packageName else draft.apps - app.packageName
                    onChange(draft.copy(apps = chosen))
                },
                leading = { AppIcon(app, 40.dp) },
                trailing = { CheckLook(isOn) }
            )
        }
    }
