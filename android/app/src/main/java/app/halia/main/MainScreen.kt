package app.halia.main

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.halia.design.Sky
import app.halia.design.TabBar
import app.halia.wait.Lowering
import app.halia.wait.WaitScreen

/** The four tabs and what opens from them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainScreen(viewModel: MainViewModel, requested: Requested?, onOpened: () -> Unit) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val tab = entry?.destination?.let(::tabOf)
    Sky {
        TabsFrame(
            tab.takeIf { !WindowInsets.isImeVisible },
            onTab = { nav.open(it, current = tab) }
        ) { Destinations(nav, viewModel) }
    }
    LaunchedEffect(requested) {
        if (requested != null) {
            nav.open(requested.tab, current = null)
            requested.app?.let { nav.navigate(AppRoute(it)) { launchSingleTop = true } }
            onOpened()
        }
    }
}

/** A screen with the tabs under it, or alone without a [tab]. */
@Composable
fun TabsFrame(tab: Tab?, onTab: (Tab) -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.imePadding()) {
        Box(Modifier.weight(1f)) { content() }
        if (tab != null) {
            val bars = WindowInsets.navigationBars.asPaddingValues()
            TabBar(
                Tab.entries.map { it.icon to stringResource(it.title) },
                tab.ordinal,
                bottom = (bars.calculateBottomPadding() + 4.dp).coerceAtLeast(20.dp)
            ) { onTab(Tab.entries[it]) }
        }
    }
}

/** Null on the screens that cover the tabs. */
private fun tabOf(destination: NavDestination): Tab? = Tab.entries.firstOrNull { tab ->
    destination.hasRoute(tab.route::class) || tab.inside.any { destination.hasRoute(it) }
}

/** Each tab remembers where it was. Choosing the [current] one goes back to its first screen. */
private fun NavHostController.open(tab: Tab, current: Tab?) {
    if (tab == current && popBackStack(tab.route, inclusive = false)) return
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = tab != current
    }
}

@Composable
private fun Destinations(nav: NavHostController, viewModel: MainViewModel) {
    val onLower = { lowering: Lowering ->
        viewModel.askToWait(lowering)
        nav.navigate(WaitRoute)
    }
    // Nothing slides: a change of screen is immediate, also for who asked for less motion
    NavHost(
        nav,
        startDestination = TodayRoute,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None }
    ) {
        overview(nav)
        apps(nav, onLower)
        settings(nav, onLower)
        composable<WaitRoute> { Wait(nav, viewModel) }
    }
}

@Composable
private fun Wait(nav: NavHostController, viewModel: MainViewModel) {
    val lowering = viewModel.waiting
    if (lowering == null) {
        // The system closed Halia meanwhile: there is nothing to confirm any more
        LaunchedEffect(Unit) { nav.popBackStack() }
        return
    }
    WaitScreen(
        lowering,
        onConfirm = {
            viewModel.confirm()
            nav.popBackStack()
            // The schedule being changed may not be there any more
            if (nav.currentDestination?.hasRoute(ScheduleRoute::class) == true) nav.popBackStack()
        },
        onKeep = { nav.popBackStack() }
    )
}
