package app.halia.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.halia.NightSummary
import app.halia.ServiceSignal
import app.halia.ServiceSignals
import app.halia.data.HaliaData
import app.halia.data.settings.Settings
import app.halia.wait.Lowering
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class MainViewModel @Inject constructor(
    private val data: HaliaData,
    private val signals: ServiceSignals,
    private val nightSummary: NightSummary
) : ViewModel() {

    /** Null until the data is in memory. */
    val settings: StateFlow<Settings?> =
        data.settings.values.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** What is waiting 30 seconds. */
    var waiting: Lowering? = null
        private set

    fun askToWait(lowering: Lowering) {
        waiting = lowering
    }

    /** The 30 seconds are over and the user still wants it. */
    fun confirm() {
        val lowering = waiting ?: return
        waiting = null
        when (lowering) {
            is Lowering.TurnOff -> data.sessions.end(lowering.app.packageName)

            is Lowering.RemovePause -> data.sessions.end(lowering.app.packageName)

            is Lowering.Remove -> {
                data.sessions.forget(lowering.app.packageName)
                signals.send(ServiceSignal.SessionsCleared)
            }

            Lowering.Erase -> {
                data.sessions.endAll()
                data.history.startOver()
                signals.send(ServiceSignal.SessionsCleared)
            }

            else -> Unit
        }
        data.settings.update(lowering::applyTo)
        nightSummary.schedule()
    }
}
