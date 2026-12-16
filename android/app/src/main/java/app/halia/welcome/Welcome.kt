package app.halia.welcome

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.halia.Perms
import app.halia.apps.AddAppScreen
import app.halia.apps.AddAppViewModel
import app.halia.design.Sky

private enum class Step { HELLO, APPS, PERMISSIONS, BATTERY, GOAL }

/** One step after another. Going back changes nothing. */
@Composable
fun Welcome(state: WelcomeState?, viewModel: WelcomeViewModel, onFinish: () -> Unit) {
    var step by rememberSaveable { mutableStateOf(Step.HELLO) }
    var isAdding by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    BackHandler(enabled = step != Step.HELLO) { step = Step.entries[step.ordinal - 1] }
    Sky(Modifier.imePadding()) {
        when {
            state == null -> Unit

            isAdding -> AddOne { isAdding = false }

            step == Step.HELLO -> HelloStep { step = Step.APPS }

            step == Step.APPS -> AppsStep(
                state.picks,
                viewModel::pick,
                onAdd = { isAdding = true }
            ) {
                viewModel.savePicks()
                step = Step.PERMISSIONS
            }

            step == Step.PERMISSIONS -> PermissionsStep(
                state.permissions,
                onAccessibility = { Perms.openAccessibilitySettings(context) },
                onOverlay = { Perms.openOverlaySettings(context) }
            ) { step = Step.BATTERY }

            step == Step.BATTERY -> BatteryStep(
                state.permissions.battery,
                onOpen = { Perms.openBatterySettings(context) }
            ) { step = Step.GOAL }

            step == Step.GOAL -> GoalsStep(state.goals, state.isFirst, viewModel::setGoal, onFinish)
        }
    }
}

@Composable
private fun AddOne(onDone: () -> Unit) {
    BackHandler(onBack = onDone)
    val viewModel = hiltViewModel<AddAppViewModel>()
    val candidates by viewModel.candidates.collectAsStateWithLifecycle()
    candidates?.let { found ->
        AddAppScreen(
            found,
            onAdd = {
                viewModel.add(it)
                onDone()
            },
            onBack = onDone
        )
    }
}
