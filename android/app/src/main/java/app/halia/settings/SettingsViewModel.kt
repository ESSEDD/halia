package app.halia.settings

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.halia.AppLooks
import app.halia.NightSummary
import app.halia.Perms
import app.halia.ServiceSignal
import app.halia.ServiceSignals
import app.halia.WeeklySummary
import app.halia.data.HaliaData
import app.halia.data.settings.Settings
import app.halia.design.AppLook
import app.halia.ticks
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class Permissions(
    val accessibility: Boolean,
    val overlay: Boolean,
    val battery: Boolean,
    val notifications: Boolean
)

@Immutable
data class SettingsState(
    val settings: Settings,
    val permissions: Permissions,
    /** The apps a schedule can be about. */
    val apps: List<AppLook>
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val data: HaliaData,
    private val looks: AppLooks,
    private val export: Export,
    private val signals: ServiceSignals,
    private val nightSummary: NightSummary,
    private val weeklySummary: WeeklySummary
) : ViewModel() {

    /** Null until the data is in memory. */
    val state: StateFlow<SettingsState?> = data.ticks(everyMs = 1_000).map {
        val permissions = Permissions(
            Perms.isAccessibilityEnabled(context),
            Perms.canDrawOverlays(context),
            Perms.isBatteryUnrestricted(context),
            Perms.notificationsGranted(context)
        )
        SettingsState(data.settings.value, permissions, looks.all())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    fun change(change: (Settings) -> Settings) {
        val indicator = data.settings.value.timerIndicator
        data.settings.update(change)
        if (data.settings.value.timerIndicator != indicator) {
            signals.send(ServiceSignal.IndicatorStyleChanged)
        }
        nightSummary.schedule()
        weeklySummary.schedule()
    }

    fun exportTo(file: Uri, onDone: (isSaved: Boolean) -> Unit) {
        viewModelScope.launch { onDone(export.writeTo(file)) }
    }
}
