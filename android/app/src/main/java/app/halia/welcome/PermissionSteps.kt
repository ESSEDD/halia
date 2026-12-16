package app.halia.welcome

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.design.AskScreen
import app.halia.design.CardLine
import app.halia.design.FilledPill
import app.halia.design.Gap
import app.halia.design.Halia
import app.halia.design.HaliaCard
import app.halia.design.OutlinedPill
import app.halia.design.StatusRow
import app.halia.design.styledText
import app.halia.settings.Permissions

/** Accessibility and, once it is there, the one to show things over other apps. */
@Composable
fun PermissionsStep(
    permissions: Permissions,
    onAccessibility: () -> Unit,
    onOverlay: () -> Unit,
    onNext: () -> Unit
) = if (permissions.accessibility) {
    OverlayStep(permissions.overlay, onOverlay, onNext)
} else {
    AskedStep(
        R.string.access_open,
        R.string.welcome_not_now,
        onAccessibility,
        onNext
    ) {
        StepTitle(2, stringResource(R.string.access_title))
        Disclosure(R.string.access_what, R.string.access_why, R.string.access_never)
        StepsCard(R.string.access_step_1, R.string.access_step_2)
    }
}

@Composable
private fun OverlayStep(isGranted: Boolean, onOpen: () -> Unit, onNext: () -> Unit) {
    val content: @Composable () -> Unit = {
        StepTitle(2, stringResource(R.string.done_title))
        Gap(Halia.block)
        HaliaCard {
            StatusRow(
                stringResource(R.string.permission_accessibility),
                stringResource(R.string.done_accessibility),
                isDone = true
            )
            CardLine()
            StatusRow(
                stringResource(R.string.permission_overlay),
                stringResource(
                    if (isGranted) R.string.done_overlay else R.string.done_overlay_missing
                ),
                isDone = isGranted
            )
        }
        if (!isGranted) {
            Column(Modifier.padding(start = 4.dp, end = 4.dp, top = Halia.block)) {
                Text(stringResource(R.string.overlay_why))
                Text(
                    styledText(R.string.overlay_how),
                    Modifier.padding(top = 12.dp),
                    Halia.colors.sub
                )
            }
        }
    }
    if (isGranted) {
        DoneStep(onNext, content)
    } else {
        AskedStep(R.string.overlay_open, R.string.overlay_skip, onOpen, onNext, content)
    }
}

@Composable
fun BatteryStep(isUnrestricted: Boolean, onOpen: () -> Unit, onNext: () -> Unit) =
    if (isUnrestricted) {
        DoneStep(onNext) {
            StepTitle(3, stringResource(R.string.battery_done_title))
            Gap(Halia.block)
            HaliaCard {
                StatusRow(
                    stringResource(R.string.permission_battery),
                    stringResource(R.string.done_overlay),
                    isDone = true
                )
            }
        }
    } else {
        AskedStep(R.string.battery_open, R.string.welcome_not_now, onOpen, onNext) {
            StepTitle(3, stringResource(R.string.battery_title))
            Disclosure(R.string.battery_what, R.string.battery_why, R.string.battery_never)
            StepsCard(R.string.battery_step_1, R.string.battery_step_2)
        }
    }

@Composable
private fun DoneStep(onNext: () -> Unit, content: @Composable () -> Unit) =
    AskScreen({ FilledPill(stringResource(R.string.welcome_next), onNext) }) { content() }

/** Leads to Android's settings. Whoever comes back without having turned it on is told. */
@Composable
private fun AskedStep(
    open: Int,
    skip: Int,
    onOpen: () -> Unit,
    onSkip: () -> Unit,
    content: @Composable () -> Unit
) {
    var wasOpened by rememberSaveable(open) { mutableStateOf(false) }
    AskScreen(buttons = {
        if (wasOpened) CenteredNote(stringResource(R.string.welcome_still_off))
        OutlinedPill(stringResource(skip), onSkip)
        FilledPill(
            stringResource(open),
            onClick = {
                wasOpened = true
                onOpen()
            }
        )
    }) { content() }
}
