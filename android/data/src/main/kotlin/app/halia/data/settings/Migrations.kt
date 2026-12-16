package app.halia.data.settings

import app.halia.domain.usage.Goals

// What settings from an older version need. Each one is applied once, on loading.

/**
 * Shares the old goal of all the apps together out, so that the general goal stays the same:
 * by [recentUse], the seconds in each app, or equally among those with a pause if there is
 * none.
 */
internal fun Settings.withGoalPerApp(recentUse: Map<String, Int>): Settings {
    val total = dailyGoalMinutes ?: return this
    val known = (apps.keys + customApps.map { it.packageName }).filter { app(it).enabled }
    val used = recentUse.filter { it.key in known && it.value > 0 }
    val use = used.ifEmpty { known.filter { app(it).pause }.associateWith { 1 } }
    return Goals.share(total, use).entries.fold(copy(dailyGoalMinutes = null)) { all, goal ->
        all.withApp(goal.key) { it.copy(goalMinutes = goal.value) }
    }
}

/**
 * An app the user had added and Halia knows now is no longer an added one. It keeps doing what it
 * did there.
 */
internal fun Settings.withoutKnownAsAdded(): Settings {
    val (known, added) = customApps.partition { it.packageName in AppSettings.BUILT_IN }
    val kept = known.associate { it.packageName to (apps[it.packageName] ?: AppSettings()) }
    return copy(customApps = added, apps = apps + kept)
}
