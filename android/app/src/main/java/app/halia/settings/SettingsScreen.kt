package app.halia.settings

import android.content.res.Resources
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.halia.BuildConfig
import app.halia.R
import app.halia.data.settings.Settings
import app.halia.data.settings.Theme
import app.halia.design.GroupTitle
import app.halia.design.Halia
import app.halia.design.HaliaCard
import app.halia.design.HaliaType
import app.halia.design.LinkRow
import app.halia.design.RowsCard
import app.halia.design.ScreenHeader
import app.halia.design.ScrollingScreen
import app.halia.design.Segments
import app.halia.design.StatusRow
import app.halia.design.SwitchRow
import app.halia.words.clock
import app.halia.words.generalGoal
import app.halia.words.title

enum class Permission { ACCESSIBILITY, OVERLAY, BATTERY, NOTIFICATIONS }

/** Where the rows of the settings lead. */
data class SettingsLinks(
    val level: () -> Unit,
    val night: () -> Unit,
    val goal: () -> Unit,
    val schedules: () -> Unit,
    val permission: (Permission) -> Unit,
    val export: () -> Unit,
    val erase: () -> Unit,
    val about: () -> Unit,
    val onboarding: () -> Unit
)

@Composable
fun SettingsScreen(
    state: SettingsState,
    links: SettingsLinks,
    onSummaries: (Boolean) -> Unit,
    onTheme: (Theme) -> Unit
) = ScrollingScreen {
    ScreenHeader(stringResource(R.string.settings_title))
    General(state, links, onSummaries)
    GroupTitle(stringResource(R.string.appearance))
    Appearance(state.settings.theme, onTheme)
    GroupTitle(stringResource(R.string.permissions))
    PermissionsCard(state.permissions, links.permission)
    GroupTitle(stringResource(R.string.privacy))
    RowsCard(
        note = stringResource(R.string.privacy_note),
        rows = arrayOf(
            {
                LinkRow(
                    stringResource(R.string.export),
                    stringResource(R.string.export_text),
                    onClick = links.export
                )
            },
            { LinkRow(stringResource(R.string.erase), onClick = links.erase) }
        )
    )
    GroupTitle(stringResource(R.string.about))
    RowsCard(
        rows = arrayOf(
            {
                LinkRow(
                    stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                    stringResource(R.string.about_text),
                    onClick = links.about
                )
            },
            { LinkRow(stringResource(R.string.onboarding_again), onClick = links.onboarding) }
        )
    )
}

@Composable
private fun General(state: SettingsState, links: SettingsLinks, onSummaries: (Boolean) -> Unit) {
    val settings = state.settings
    val res = LocalContext.current.resources
    RowsCard(
        Modifier.padding(top = Halia.header),
        rows = arrayOf(
            {
                LinkRow(
                    stringResource(R.string.level),
                    stringResource(
                        R.string.level_summary,
                        stringResource(settings.pause.level.title)
                    ),
                    onClick = links.level
                )
            },
            {
                LinkRow(
                    stringResource(R.string.night),
                    res.nightSummary(settings),
                    onClick = links.night
                )
            },
            {
                LinkRow(
                    stringResource(R.string.general_goal),
                    res.goalSummary(state),
                    onClick = links.goal
                )
            },
            {
                LinkRow(
                    stringResource(R.string.schedules),
                    settings.focusSchedules.joinToString { it.name }
                        .ifEmpty { stringResource(R.string.schedules_none) },
                    onClick = links.schedules
                )
            },
            {
                SwitchRow(
                    stringResource(R.string.summaries),
                    stringResource(R.string.summaries_text),
                    settings.summaries,
                    onSummaries
                )
            }
        )
    )
}

private fun Resources.goalSummary(state: SettingsState): String {
    val on = state.apps.filter { state.settings.app(it.packageName).enabled }
    val goals = state.settings.goals(on.map { it.packageName })
    return generalGoal(goals, on.filter { it.packageName !in goals }.map { it.name })
}

private fun Resources.nightSummary(settings: Settings): String {
    val night = settings.night
    return if (night.enabled) {
        getString(R.string.night_summary, clock(night.startMinutes), clock(night.endMinutes))
    } else {
        getString(R.string.night_off)
    }
}

@Composable
private fun Appearance(theme: Theme, onTheme: (Theme) -> Unit) = HaliaCard {
    Column(Modifier.padding(top = 10.dp, bottom = 14.dp)) {
        Text(
            stringResource(R.string.theme),
            Modifier.padding(bottom = 8.dp).semantics { heading() },
            style = HaliaType.button
        )
        Segments(
            listOf(
                Theme.SYSTEM to stringResource(R.string.theme_system),
                Theme.LIGHT to stringResource(R.string.theme_light),
                Theme.DARK to stringResource(R.string.theme_dark)
            ),
            theme,
            onTheme
        )
    }
}

@Composable
private fun PermissionsCard(state: Permissions, onOpen: (Permission) -> Unit) = RowsCard(
    rows = arrayOf(
        {
            PermissionRow(
                R.string.permission_accessibility,
                R.string.permission_accessibility_on,
                R.string.permission_accessibility_off,
                state.accessibility
            ) { onOpen(Permission.ACCESSIBILITY) }
        },
        {
            PermissionRow(
                R.string.permission_overlay,
                R.string.permission_overlay_on,
                R.string.permission_overlay_off,
                state.overlay
            ) { onOpen(Permission.OVERLAY) }
        },
        {
            PermissionRow(
                R.string.permission_battery,
                R.string.permission_battery_on,
                R.string.permission_battery_off,
                state.battery
            ) { onOpen(Permission.BATTERY) }
        },
        {
            PermissionRow(
                R.string.permission_notifications,
                R.string.permission_notifications_on,
                R.string.permission_notifications_off,
                state.notifications
            ) { onOpen(Permission.NOTIFICATIONS) }
        }
    )
)

@Composable
private fun PermissionRow(title: Int, on: Int, off: Int, isOn: Boolean, onOpen: () -> Unit) =
    StatusRow(stringResource(title), stringResource(if (isOn) on else off), isOn, onOpen)
