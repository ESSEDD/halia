package app.halia.apps

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.halia.AppLooks
import app.halia.Days
import app.halia.ServiceSignal
import app.halia.ServiceSignals
import app.halia.SupervisedApps
import app.halia.data.HaliaData
import app.halia.data.settings.AppSettings
import app.halia.design.AppLook
import app.halia.domain.history.Tally
import app.halia.domain.story.ShareOut
import app.halia.domain.usage.Goals
import app.halia.ticks
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The list of apps and the screen of each one. Only what adds protection changes from here. */
@HiltViewModel
class AppsViewModel @Inject constructor(
    private val data: HaliaData,
    private val days: Days,
    private val looks: AppLooks,
    private val supervised: SupervisedApps,
    private val signals: ServiceSignals
) : ViewModel() {

    /** Null until the data is in memory. */
    val state: StateFlow<List<AppState>?> = data.ticks(everyMs = 5_000).map { read() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    private fun read(): List<AppState> {
        val settings = data.settings.value
        val today = days.today().apps
        val minutes = ShareOut.minutes(today.mapValues { it.value.usageSeconds })
        val all = looks.all()
        val goals = settings.goals(all.map { it.packageName })
        val general = GeneralGoal(
            goals.values.sum(),
            all.filter { it.packageName in goals }.map { it.name }
        )
        val averages = days.lastWeekAverages()
        return all.map { look ->
            val app = look.packageName
            val tally = today[app] ?: Tally()
            AppState(
                app = look,
                minutes = minutes[app] ?: 0,
                opens = tally.opens,
                stayedOut = tally.stayedOut,
                settings = settings.chosen(app),
                generalLevel = settings.pause.level,
                generalGoal = general,
                proposal = averages[app]?.let(Goals::proposal) ?: Goals.USUAL,
                night = settings.night.takeIf { it.enabled },
                isAdded = supervised.isCustom(app),
                hasSession = data.sessions.isActive(app)
            )
        }
    }

    fun change(app: AppLook, change: (AppSettings) -> AppSettings) =
        data.settings.update { it.withApp(app.packageName, change) }

    fun endSession(app: AppLook) {
        data.sessions.end(app.packageName)
        signals.send(ServiceSignal.SessionsCleared)
    }
}
