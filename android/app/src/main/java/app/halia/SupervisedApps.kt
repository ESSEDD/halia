package app.halia

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import app.halia.data.HaliaData
import app.halia.data.settings.CustomApp
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The apps Halia supervises: the ones it knows ([AppTargets]) and the ones the user adds.
 *
 * Apps the user adds on their own get the general protections only (mindful pause on opening + session time limit + focus schedules), exactly like the
 * text feeds: the accessibility service only reads their package name on window changes,
 * never their content, so battery and privacy stay as they are.
 */
@Singleton
class SupervisedApps @Inject constructor(data: HaliaData) {

    private val settings = data.settings

    /** Sets derived from the stored list, so the service's per-event check stays cheap. */
    private class Derived(val entries: List<CustomApp>) {
        val added: Set<String> = entries.map { it.packageName }.toSet()
        val all: Set<String> = AppTargets.BUILT_IN + added
    }

    @Volatile private var cache = Derived(emptyList())

    private fun derived(): Derived {
        val stored = settings.value.customApps
        return cache.takeIf { it.entries === stored } ?: Derived(stored).also { cache = it }
    }

    /** The apps the user added. */
    val custom: List<CustomApp> get() = derived().entries

    operator fun contains(packageName: String): Boolean = packageName in derived().all

    fun isCustom(packageName: String): Boolean = packageName in derived().added

    /**
     * Text feeds (X, Reddit), Facebook, whose Reels Halia cannot tell apart yet, and the apps the
     * user added: protected by the mindful pause + session timer
     * only, so the service listens to window changes alone (no content / scroll events).
     */
    fun isTextFeed(packageName: String): Boolean = packageName == AppTargets.FACEBOOK ||
        packageName == AppTargets.X ||
        packageName == AppTargets.REDDIT ||
        isCustom(packageName)

    fun displayName(packageName: String): String = when {
        packageName == AppTargets.INSTAGRAM -> "Instagram"
        packageName == AppTargets.YOUTUBE -> "YouTube"
        AppTargets.isTikTok(packageName) -> "TikTok"
        packageName == AppTargets.FACEBOOK -> "Facebook"
        packageName == AppTargets.X -> "X"
        packageName == AppTargets.REDDIT -> "Reddit"
        else -> custom.firstOrNull { it.packageName == packageName }?.label ?: packageName
    }

    fun shortFormName(packageName: String): String = when {
        packageName == AppTargets.INSTAGRAM -> "Reels"
        packageName == AppTargets.YOUTUBE -> "Shorts"
        AppTargets.isTikTok(packageName) -> "TikTok"
        isTextFeed(packageName) -> "feed"
        else -> "vídeos cortos"
    }

    fun add(packageName: String, label: String) {
        if (packageName in this) return
        change { it + CustomApp(packageName, label) }
    }

    fun remove(packageName: String) = change { list ->
        list.filterNot { it.packageName == packageName }
    }

    private fun change(change: (List<CustomApp>) -> List<CustomApp>) =
        settings.update { it.copy(customApps = change(it.customApps)) }

    /** Launchable apps the user can pick (no Halia itself, no built-ins, no launcher/settings). */
    fun candidates(context: Context): List<CustomApp> {
        val pm = context.packageManager
        val homes = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            0
        ).map { it.activityInfo.packageName }.toSet()
        val excluded = homes + derived().all + setOf(context.packageName, "com.android.settings")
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

    companion object {
        fun icon(context: Context, packageName: String): Drawable? =
            runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()
    }
}
