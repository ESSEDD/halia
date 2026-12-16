package app.halia

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import app.halia.data.settings.CustomApp

/**
 * Apps the user adds to Halia on their own. They get the general protections only
 * (mindful pause on opening + session time limit + focus schedules), exactly like the
 * text feeds: the accessibility service only reads their package name on window changes,
 * never their content, so battery and privacy stay as they are.
 */
object CustomApps {

    /** Sets derived from the stored list, so the service's per-event check stays cheap. */
    private class Derived(val entries: List<CustomApp>) {
        val packages: Set<String> = entries.map { it.packageName }.toSet()
        val supervised: Set<String> = AppTargets.BUILT_IN + packages
    }

    @Volatile private var cache = Derived(emptyList())

    private fun derived(): Derived {
        val stored = HaliaApp.data.settings.value.customApps
        return cache.takeIf { it.entries === stored } ?: Derived(stored).also { cache = it }
    }

    val entries: List<CustomApp> get() = derived().entries

    /** Built-in targets + custom apps. */
    val supervised: Set<String> get() = derived().supervised

    fun isCustom(packageName: String): Boolean = packageName in derived().packages

    fun label(packageName: String): String? =
        entries.firstOrNull { it.packageName == packageName }?.label

    fun add(packageName: String, label: String) {
        if (packageName in supervised) return
        change { it + CustomApp(packageName, label) }
    }

    fun remove(packageName: String) = change { list ->
        list.filterNot { it.packageName == packageName }
    }

    private fun change(change: (List<CustomApp>) -> List<CustomApp>) =
        HaliaApp.data.settings.update { it.copy(customApps = change(it.customApps)) }

    /** Launchable apps the user can pick (no Halia itself, no built-ins, no launcher/settings). */
    fun candidates(context: Context): List<CustomApp> {
        val pm = context.packageManager
        val homes = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            0
        ).map { it.activityInfo.packageName }.toSet()
        val excluded = homes + supervised + setOf(context.packageName, "com.android.settings")
        return pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
            0
        )
            .asSequence()
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first !in excluded }
            .distinctBy { it.first }
            .map { CustomApp(it.first, it.second) }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun icon(context: Context, packageName: String): Drawable? =
        runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()
}
