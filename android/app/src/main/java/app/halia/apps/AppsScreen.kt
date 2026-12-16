package app.halia.apps

import android.content.res.Resources
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.halia.AppTargets
import app.halia.R
import app.halia.design.AppIcon
import app.halia.design.AppLook
import app.halia.design.CardLine
import app.halia.design.Gap
import app.halia.design.Halia
import app.halia.design.HaliaCard
import app.halia.design.HaliaIcon
import app.halia.design.Label
import app.halia.design.OpenAndSwitchRow
import app.halia.design.OutlinedPill
import app.halia.design.ScreenHeader
import app.halia.design.ScrollingScreen
import app.halia.domain.shortform.ShortFormRules
import app.halia.wait.Lowering
import app.halia.wait.shortFormName
import app.halia.words.duration
import app.halia.words.goalADay

/** Where Halia is on, and what it does in each app. */
@Composable
fun AppsScreen(
    apps: List<AppState>,
    onOpen: (AppLook) -> Unit,
    onTurnOn: (AppLook) -> Unit,
    onLower: (Lowering) -> Unit,
    onAdd: () -> Unit
) = ScrollingScreen {
    val res = LocalContext.current.resources
    ScreenHeader(
        stringResource(R.string.apps_title),
        stringResource(R.string.apps_detail, res.duration(apps.sumOf { it.minutes }))
    )
    if (apps.isNotEmpty()) {
        HaliaCard(Modifier.padding(top = Halia.header)) {
            apps.forEachIndexed { i, state ->
                if (i > 0) CardLine()
                AppRow(state, { onOpen(state.app) }) { isOn ->
                    if (isOn) onTurnOn(state.app) else onLower(Lowering.TurnOff(state.app))
                }
            }
        }
        Label(
            stringResource(R.string.apps_wait_note),
            Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp)
        )
    } else {
        Text(
            stringResource(R.string.apps_none),
            Modifier.padding(start = 4.dp, end = 4.dp, top = Halia.block)
        )
    }
    Gap(Halia.block)
    OutlinedPill(stringResource(R.string.apps_add), onAdd, icon = HaliaIcon.PLUS)
    Label(
        stringResource(R.string.apps_add_note),
        Modifier.padding(start = 4.dp, end = 4.dp, top = Halia.small)
    )
}

@Composable
private fun AppRow(state: AppState, onOpen: () -> Unit, onSwitch: (Boolean) -> Unit) {
    val res = LocalContext.current.resources
    OpenAndSwitchRow(
        title = state.app.name,
        detail = res.duration(state.minutes),
        summary = listOfNotNull(res.goalOf(state), res.whatHaliaDoes(state)).joinToString("\n"),
        checked = state.settings.enabled,
        switchLabel = stringResource(R.string.apps_switch, state.app.name),
        onOpen = onOpen,
        onSwitch = onSwitch
    ) { AppIcon(state.app, 40.dp) }
}

/** "Meta: 30 min al día". An app that is off has none. */
private fun Resources.goalOf(state: AppState): String? {
    if (!state.settings.enabled) return null
    return goalADay(state.settings.goalMinutes)
}

/** "Pausa · sin Reels ni Explorar". */
fun Resources.whatHaliaDoes(state: AppState): String {
    val settings = state.settings
    if (!settings.enabled) return getString(R.string.app_off)
    val shortForm = getString(shortFormName(state.app.packageName))
    val hidden = listOfNotNull(
        shortForm.takeIf { state.hasShortForm && settings.alwaysHidesShortForm },
        getString(R.string.explore).takeIf { state.hasExplore && settings.blockExplore }
    )
    val videos = settings.videosPerSession.takeIf { state.hasQuota && settings.pause && it > 0 }
    val parts = listOfNotNull(
        getString(R.string.app_pause).takeIf { settings.pause },
        when {
            hidden.isEmpty() -> null
            AppTargets.isTikTok(state.app.packageName) -> getString(R.string.app_still, shortForm)
            hidden.size == 1 -> getString(R.string.app_without, hidden.single())
            else -> getString(R.string.app_without_both, hidden[0], hidden[1])
        },
        getString(R.string.app_short_minutes, shortForm, ShortFormRules.QUOTA_MINUTES)
            .takeIf { state.hasShortForm && settings.blockShortForm && settings.shortFormQuota },
        videos?.let { getString(R.string.app_videos, it) }
    )
    return parts.ifEmpty { listOf(getString(R.string.app_only_counts)) }
        .joinToString(getString(R.string.separator)).replaceFirstChar { it.uppercase() }
}
