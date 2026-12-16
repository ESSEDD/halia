package app.halia.main

import app.halia.R
import app.halia.design.HaliaIcon
import kotlin.reflect.KClass
import kotlinx.serialization.Serializable

@Serializable
data object TodayRoute

@Serializable
data object ProgressRoute

@Serializable
data object AppsRoute

/** The screen of one app. */
@Serializable
data class AppRoute(val packageName: String)

@Serializable
data class AppLevelRoute(val packageName: String)

@Serializable
data object AddAppRoute

@Serializable
data object SettingsRoute

@Serializable
data object LevelRoute

@Serializable
data object NightRoute

@Serializable
data object GoalRoute

@Serializable
data object SchedulesRoute

/** A stored schedule or, without [id], a new one, maybe from [startHour] (-1 for none). */
@Serializable
data class ScheduleRoute(val id: String? = null, val startHour: Int = -1)

@Serializable
data object AboutRoute

/** The 30 seconds before making Halia do less. */
@Serializable
data object WaitRoute

/** @property inside the screens reached from the tab, which keep it selected. */
enum class Tab(
    val route: Any,
    val title: Int,
    val icon: HaliaIcon,
    val inside: List<KClass<*>> = emptyList()
) {
    TODAY(TodayRoute, R.string.today_title, HaliaIcon.TODAY),
    PROGRESS(ProgressRoute, R.string.progress_tab, HaliaIcon.PROGRESS),
    APPS(
        AppsRoute,
        R.string.apps_title,
        HaliaIcon.APPS,
        listOf(AppRoute::class, AppLevelRoute::class, AddAppRoute::class)
    ),
    SETTINGS(
        SettingsRoute,
        R.string.settings_title,
        HaliaIcon.SETTINGS,
        listOf(
            LevelRoute::class,
            NightRoute::class,
            GoalRoute::class,
            SchedulesRoute::class,
            ScheduleRoute::class,
            AboutRoute::class
        )
    )
}

/** Where a notification or a pause leads. */
data class Requested(val tab: Tab, val app: String? = null)
