package app.halia.main

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.halia.OnboardingActivity
import app.halia.Perms
import app.halia.R
import app.halia.settings.Permission
import app.halia.settings.SettingsLinks
import app.halia.settings.SettingsScreen
import app.halia.settings.SettingsState
import app.halia.settings.SettingsViewModel
import app.halia.wait.Lowering
import java.time.LocalDate

/** The settings tab, and what its rows open outside Halia. */
@Composable
internal fun AllSettings(
    state: SettingsState,
    viewModel: SettingsViewModel,
    open: (route: Any) -> Unit,
    onLower: (Lowering) -> Unit
) {
    val context = LocalContext.current
    val exporter = rememberLauncherForActivityResult(CreateDocument("application/json")) {
        if (it != null) viewModel.save(it, context)
    }
    val askForNotifications = rememberNotificationsRequest()
    val file = stringResource(R.string.export_file, LocalDate.now().toString())
    SettingsScreen(
        state,
        SettingsLinks(
            pauses = { open(PausesRoute) },
            night = { open(NightRoute) },
            goal = { open(GoalRoute) },
            schedules = { open(SchedulesRoute) },
            permission = {
                when (it) {
                    Permission.ACCESSIBILITY -> Perms.openAccessibilitySettings(context)
                    Permission.OVERLAY -> Perms.openOverlaySettings(context)
                    Permission.BATTERY -> Perms.openBatterySettings(context)
                    Permission.NOTIFICATIONS -> askForNotifications()
                }
            },
            export = { exporter.launch(file) },
            erase = { onLower(Lowering.Erase) },
            about = { open(AboutRoute) },
            onboarding = {
                context.startActivity(Intent(context, OnboardingActivity::class.java))
            }
        ),
        onSummaries = { isOn ->
            viewModel.change { it.copy(summaries = isOn) }
            if (isOn && !state.permissions.notifications) askForNotifications()
        },
        onTheme = { theme -> viewModel.change { it.copy(theme = theme) } }
    )
}

private fun SettingsViewModel.save(file: Uri, context: Context) = exportTo(file) { isSaved ->
    val text = if (isSaved) R.string.export_done else R.string.export_failed
    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
}

/** Android's own question or, once it has been answered, its settings. */
@Composable
private fun rememberNotificationsRequest(): () -> Unit {
    val context = LocalContext.current
    val question = rememberLauncherForActivityResult(RequestPermission()) { isGranted ->
        if (!isGranted) Perms.openAppNotificationSettings(context)
    }
    return {
        val canAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        if (canAsk && !Perms.notificationsGranted(context)) {
            question.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            Perms.openAppNotificationSettings(context)
        }
    }
}
