package app.halia.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import app.halia.BuildConfig
import app.halia.Perms
import app.halia.R
import app.halia.apps.AddAppScreen
import app.halia.apps.AddAppViewModel
import app.halia.apps.AppActions
import app.halia.apps.AppScreen
import app.halia.apps.AppsScreen
import app.halia.apps.AppsViewModel
import app.halia.domain.story.WeekStory
import app.halia.progress.ProgressScreen
import app.halia.progress.ProgressViewModel
import app.halia.progress.partOfDay
import app.halia.settings.AboutPage
import app.halia.settings.AppLevelPage
import app.halia.settings.GoalPage
import app.halia.settings.LevelPage
import app.halia.settings.NightPage
import app.halia.settings.PageActions
import app.halia.settings.SchedulePage
import app.halia.settings.SchedulesPage
import app.halia.settings.SettingsState
import app.halia.settings.SettingsViewModel
import app.halia.settings.newSchedule
import app.halia.settings.save
import app.halia.today.TodayScreen
import app.halia.today.TodayViewModel
import app.halia.wait.Lowering

internal fun NavGraphBuilder.overview(nav: NavController) {
    composable<TodayRoute> {
        val state by hiltViewModel<TodayViewModel>().state.collectAsStateWithLifecycle()
        val context = LocalContext.current
        state?.let { TodayScreen(it) { Perms.openAccessibilitySettings(context) } }
    }
    composable<ProgressRoute> {
        val state by hiltViewModel<ProgressViewModel>().state.collectAsStateWithLifecycle()
        state?.let { week ->
            ProgressScreen(week) { nav.navigate(ScheduleRoute(startHour = it)) }
        }
    }
}

internal fun NavGraphBuilder.apps(nav: NavController, onLower: (Lowering) -> Unit) {
    composable<AppsRoute> {
        val viewModel = hiltViewModel<AppsViewModel>()
        val apps by viewModel.state.collectAsStateWithLifecycle()
        apps?.let { list ->
            AppsScreen(
                list,
                onOpen = { nav.navigate(AppRoute(it.packageName)) },
                onTurnOn = { app -> viewModel.change(app) { it.copy(enabled = true) } },
                onLower = onLower,
                onAdd = { nav.navigate(AddAppRoute) }
            )
        }
    }
    composable<AppRoute> { entry ->
        OneApp(entry.toRoute<AppRoute>().packageName, nav, onLower)
    }
    composable<AppLevelRoute> { entry ->
        WithSettings { state, viewModel ->
            val app = state.apps.firstOrNull {
                it.packageName == entry.toRoute<AppLevelRoute>().packageName
            }
            if (app != null) {
                AppLevelPage(state.settings, app, actions(nav, viewModel, onLower))
            }
        }
    }
    composable<AddAppRoute> {
        val viewModel = hiltViewModel<AddAppViewModel>()
        val candidates by viewModel.candidates.collectAsStateWithLifecycle()
        candidates?.let { found ->
            AddAppScreen(
                found,
                onAdd = {
                    viewModel.add(it)
                    nav.popBackStack()
                },
                onBack = { nav.popBackStack() }
            )
        }
    }
}

@Composable
private fun OneApp(packageName: String, nav: NavController, onLower: (Lowering) -> Unit) {
    val viewModel = hiltViewModel<AppsViewModel>()
    val apps by viewModel.state.collectAsStateWithLifecycle()
    val state = apps?.firstOrNull { it.app.packageName == packageName }
    if (state != null) {
        val actions = AppActions(
            onBack = { nav.popBackStack() },
            onChange = { viewModel.change(state.app, it) },
            onLower = onLower,
            onLevel = { nav.navigate(AppLevelRoute(packageName)) },
            onEndSession = { viewModel.endSession(state.app) }
        )
        AppScreen(state, actions)
    } else if (apps != null) {
        // It has just been removed
        LaunchedEffect(Unit) { nav.popBackStack() }
    }
}

internal fun NavGraphBuilder.settings(nav: NavController, onLower: (Lowering) -> Unit) {
    composable<SettingsRoute> {
        WithSettings { state, viewModel ->
            AllSettings(state, viewModel, { nav.navigate(it) }, onLower)
        }
    }
    composable<LevelRoute> {
        WithSettings { state, viewModel ->
            LevelPage(state.settings, actions(nav, viewModel, onLower))
        }
    }
    composable<NightRoute> {
        WithSettings { state, viewModel ->
            NightPage(state.settings, actions(nav, viewModel, onLower))
        }
    }
    composable<GoalRoute> {
        WithSettings { state, _ ->
            GoalPage(
                state.settings,
                state.apps,
                onOpen = { nav.navigate(AppRoute(it.packageName)) },
                onBack = { nav.popBackStack() }
            )
        }
    }
    composable<SchedulesRoute> {
        WithSettings { state, viewModel ->
            SchedulesPage(
                state.settings,
                actions(nav, viewModel, onLower),
                onOpen = { nav.navigate(ScheduleRoute(it.id)) },
                onAdd = { nav.navigate(ScheduleRoute()) }
            )
        }
    }
    composable<ScheduleRoute> { entry ->
        WithSettings { state, viewModel ->
            OneSchedule(state, entry.toRoute(), actions(nav, viewModel, onLower))
        }
    }
    composable<AboutRoute> {
        AboutPage(BuildConfig.VERSION_NAME) { nav.popBackStack() }
    }
}

private fun actions(nav: NavController, viewModel: SettingsViewModel, onLower: (Lowering) -> Unit) =
    PageActions({ nav.popBackStack() }, viewModel::change, onLower)

@Composable
private fun WithSettings(content: @Composable (SettingsState, SettingsViewModel) -> Unit) {
    val viewModel = hiltViewModel<SettingsViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    state?.let { content(it, viewModel) }
}

@Composable
private fun OneSchedule(state: SettingsState, route: ScheduleRoute, actions: PageActions) {
    val stored = state.settings.focusSchedules.firstOrNull { it.id == route.id }
    val start = route.startHour
    val new = if (start < 0) {
        newSchedule(stringResource(R.string.schedule_default_name), state.apps)
    } else {
        val part = LocalContext.current.resources.partOfDay(start)
        newSchedule(part.replaceFirstChar { it.uppercase() }, state.apps).copy(
            days = 0b1111111,
            start = start * 60,
            end = (start + WeekStory.PEAK_HOURS) % 24 * 60
        )
    }
    SchedulePage(stored ?: new, isNew = route.id == null, state.apps, actions.onBack) {
        if (actions.save(stored, it)) actions.onBack()
    }
}
