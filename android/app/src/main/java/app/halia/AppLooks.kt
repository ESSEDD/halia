package app.halia

import android.content.Context
import app.halia.data.HaliaData
import app.halia.design.AppLook
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** How to show each app, always in the same order. */
class AppLooks @Inject constructor(
    @ApplicationContext private val context: Context,
    private val supervised: SupervisedApps,
    private val data: HaliaData
) {

    /** The apps Halia knows that are on this phone, and the ones the user added. */
    fun all(): List<AppLook> =
        KNOWN.filter(::isInstalled).map(::of) + supervised.custom.map { of(it.packageName) }

    /** [all], and the ones that are no longer here but were [used]. */
    fun withUsed(used: Set<String>): List<AppLook> {
        val shown = all()
        val gone = used - shown.map { it.packageName }.toSet()
        val known = KNOWN.filter { it in gone }
        return shown + (known + (gone - known.toSet()).sorted()).map(::of)
    }

    fun of(app: String): AppLook = AppLook.of(
        app,
        supervised.displayName(app),
        data.settings.value.customApps.indexOfFirst { it.packageName == app }.coerceAtLeast(0)
    )

    private fun isInstalled(app: String) =
        AppTargets.isPackageInstalled(context, AppTargets.installed(context, app))

    private companion object {
        val KNOWN = listOf(
            AppTargets.INSTAGRAM,
            AppTargets.YOUTUBE,
            AppTargets.TIKTOK_GLOBAL,
            AppTargets.FACEBOOK,
            AppTargets.X,
            AppTargets.REDDIT
        )
    }
}
