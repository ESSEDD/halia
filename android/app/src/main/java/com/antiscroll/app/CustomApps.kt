package com.antiscroll.app

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import org.json.JSONArray
import org.json.JSONObject

/**
 * Apps the user adds to Halia on their own. They get the general protections only
 * (mindful pause on opening + session time limit + focus schedules), exactly like the
 * text feeds: the accessibility service only reads their package name on window changes,
 * never their content, so battery and privacy stay as they are.
 *
 * Stored locally in the app prefs; cached in memory (UI and service share the process).
 */
object CustomApps {

    data class Entry(val packageName: String, val label: String)

    @Volatile var entries: List<Entry> = emptyList()
        private set

    @Volatile var packages: Set<String> = emptySet()
        private set

    /** Built-in targets + custom apps, precomputed so the service's per-event check stays cheap. */
    @Volatile var supervised: Set<String> = AppTargets.BUILT_IN
        private set

    @Volatile private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val raw = prefs(context).getString(KEY, null)
            val list = runCatching {
                val arr = JSONArray(raw ?: "[]")
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val pkg = o.optString("pkg")
                    if (pkg.isBlank() || pkg in AppTargets.BUILT_IN) null else Entry(pkg, o.optString("label", pkg))
                }
            }.getOrDefault(emptyList())
            publish(list)
            loaded = true
        }
    }

    fun isCustom(packageName: String): Boolean = packageName in packages

    fun label(packageName: String): String? = entries.firstOrNull { it.packageName == packageName }?.label

    @Synchronized
    fun add(context: Context, packageName: String, label: String) {
        ensureLoaded(context)
        if (packageName in AppTargets.BUILT_IN || isCustom(packageName)) return
        save(context, entries + Entry(packageName, label))
    }

    @Synchronized
    fun remove(context: Context, packageName: String) {
        ensureLoaded(context)
        save(context, entries.filterNot { it.packageName == packageName })
    }

    /** Launchable apps the user can pick (no Halia itself, no built-ins, no launcher/settings). */
    fun candidates(context: Context): List<Entry> {
        ensureLoaded(context)
        val pm = context.packageManager
        val homes = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .map { it.activityInfo.packageName }.toSet()
        val excluded = homes + AppTargets.BUILT_IN + packages + setOf(context.packageName, "com.android.settings")
        return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .asSequence()
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first !in excluded }
            .distinctBy { it.first }
            .map { Entry(it.first, it.second) }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun icon(context: Context, packageName: String): Drawable? =
        runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()

    private fun save(context: Context, list: List<Entry>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("pkg", it.packageName).put("label", it.label)) }
        prefs(context).edit().putString(KEY, arr.toString()).apply()
        publish(list)
    }

    private fun publish(list: List<Entry>) {
        entries = list
        packages = list.map { it.packageName }.toSet()
        supervised = AppTargets.BUILT_IN + packages
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("antiscroll_prefs", Context.MODE_PRIVATE)

    private const val KEY = "custom_apps"
}
