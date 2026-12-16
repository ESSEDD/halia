package app.halia.welcome

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.halia.AppLooks
import app.halia.AppTargets
import app.halia.apps.AppState
import app.halia.data.HaliaData
import app.halia.data.settings.AppSettings
import app.halia.data.settings.Settings
import app.halia.data.settings.Theme
import app.halia.settings.Permissions
import app.halia.ticks
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * @property app with what Halia would do there.
 * @property isFixed it was already on: turning it off waits 30 seconds, and that is in Apps.
 */
@Immutable
data class Pick(val app: AppState, val isPicked: Boolean, val isFixed: Boolean = false)

@Immutable
data class WelcomeState(
    val picks: List<Pick>,
    val permissions: Permissions,
    val goalMinutes: Int,
    val theme: Theme
)

@HiltViewModel
class WelcomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val data: HaliaData,
    private val looks: AppLooks,
    private val saved: SavedStateHandle
) : ViewModel() {

    /** Everything is picked until the user says otherwise. */
    private val left = saved.getStateFlow(LEFT, emptyList<String>())

    /** Null until the data is in memory. */
    val state: StateFlow<WelcomeState?> =
        combine(data.ticks(everyMs = 1_000), left) { _, left -> read(left) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    private fun read(left: List<String>): WelcomeState {
        val settings = data.settings.value
        val picks = looks.all().map { look ->
            val app = look.packageName
            val isFixed = settings.onboardingDone && settings.chosen(app).enabled
            val state = AppState(
                app = look,
                minutes = 0,
                opens = 0,
                stayedOut = 0,
                settings = settings.picked(app),
                isAdded = settings.customApps.any { it.packageName == app }
            )
            Pick(state, isPicked = isFixed || app !in left, isFixed)
        }
        return WelcomeState(
            picks,
            Permissions.read(context),
            settings.dailyGoalMinutes,
            settings.theme
        )
    }

    /** An app that was never on starts with the pause, which Halia's own defaults leave off. */
    private fun Settings.picked(app: String): AppSettings {
        val chosen = chosen(app)
        return chosen.copy(enabled = true, pause = chosen.pause || !onboardingDone)
    }

    fun pick(app: String, isPicked: Boolean) {
        saved[LEFT] = if (isPicked) left.value - app else (left.value + app).distinct()
    }

    /** The apps as they are picked: nothing changes until the user goes on. */
    fun savePicks() {
        val picks = state.value?.picks.orEmpty().filterNot { it.isFixed }
        data.settings.update { settings ->
            picks.fold(settings) { changed, pick ->
                val app = AppTargets.canonicalKey(pick.app.app.packageName)
                changed.withApp(app) {
                    if (pick.isPicked) settings.picked(app) else it.copy(enabled = false)
                }
            }
        }
    }

    fun setGoal(minutes: Int) = data.settings.update { it.copy(dailyGoalMinutes = minutes) }

    fun finish() = data.settings.update { it.copy(onboardingDone = true) }

    private companion object {
        const val LEFT = "left"
    }
}
