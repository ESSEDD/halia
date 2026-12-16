package app.halia.welcome

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.halia.AppLooks
import app.halia.AppTargets
import app.halia.Days
import app.halia.apps.AppState
import app.halia.data.HaliaData
import app.halia.data.settings.AppSettings
import app.halia.data.settings.Settings
import app.halia.data.settings.Theme
import app.halia.design.AppLook
import app.halia.domain.usage.Goals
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

/** @property average minutes a day last week, if it is known. */
@Immutable
data class AppGoal(val app: AppLook, val minutes: Int?, val average: Int? = null)

/** @property isFirst false when the welcome is being repeated. */
@Immutable
data class WelcomeState(
    val picks: List<Pick>,
    val permissions: Permissions,
    val goals: List<AppGoal>,
    val isFirst: Boolean,
    val theme: Theme
)

@HiltViewModel
class WelcomeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val data: HaliaData,
    private val looks: AppLooks,
    private val days: Days,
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
        val averages = days.lastWeekAverages()
        val goals = picks.map { it.app }
            .filter { settings.app(it.app.packageName).enabled }
            .map { (look) ->
                val app = look.packageName
                AppGoal(look, settings.chosen(app).goalMinutes, averages[app])
            }
        return WelcomeState(
            picks,
            Permissions.read(context),
            goals,
            isFirst = !settings.onboardingDone,
            settings.theme
        )
    }

    /**
     * An app that was never on starts with the pause and, in Facebook, without its Reels. Halia's
     * own defaults leave both off, for who already had the app.
     */
    private fun Settings.picked(app: String): AppSettings {
        val chosen = chosen(app)
        val isNew = !onboardingDone
        return chosen.copy(
            enabled = true,
            pause = chosen.pause || isNew,
            blockShortForm = chosen.blockShortForm || (isNew && app == AppTargets.FACEBOOK)
        )
    }

    fun pick(app: String, isPicked: Boolean) {
        saved[LEFT] = if (isPicked) left.value - app else (left.value + app).distinct()
    }

    /**
     * The apps as they are picked, with a proposed goal: nothing changes until the user goes on.
     * Repeating the welcome keeps the goals there were.
     */
    fun savePicks() {
        val picks = state.value?.picks.orEmpty().filterNot { it.isFixed }
        val averages = days.lastWeekAverages()
        val usual = Goals.proposalAmong(picks.count { it.isPicked })
        data.settings.update { settings ->
            picks.fold(settings) { changed, pick ->
                val app = AppTargets.canonicalKey(pick.app.app.packageName)
                changed.withApp(app) {
                    if (!pick.isPicked) {
                        it.copy(enabled = false)
                    } else if (settings.onboardingDone) {
                        settings.picked(app)
                    } else {
                        val goal = averages[app]?.let(Goals::proposal) ?: usual
                        settings.picked(app).copy(goalMinutes = goal)
                    }
                }
            }
        }
    }

    fun setGoal(app: AppLook, minutes: Int?) = data.settings.update { settings ->
        settings.withApp(app.packageName) { it.copy(goalMinutes = minutes) }
    }

    fun finish() = data.settings.update { it.copy(onboardingDone = true) }

    private companion object {
        const val LEFT = "left"
    }
}
