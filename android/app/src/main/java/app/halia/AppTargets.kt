package app.halia

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** The apps Halia knows. [SupervisedApps] adds the ones the user chooses. */
object AppTargets {
    const val INSTAGRAM = "com.instagram.android"
    const val YOUTUBE = "com.google.android.youtube"
    const val TIKTOK_GLOBAL = "com.zhiliaoapp.musically"
    const val TIKTOK_TRILL = "com.ss.android.ugc.trill"

    const val X = "com.twitter.android"
    const val REDDIT = "com.reddit.frontpage"

    val BUILT_IN = setOf(INSTAGRAM, YOUTUBE, TIKTOK_GLOBAL, TIKTOK_TRILL, X, REDDIT)

    fun isTikTok(packageName: String): Boolean =
        packageName == TIKTOK_GLOBAL || packageName == TIKTOK_TRILL

    /** Apps whose session is limited by a quota (videos or screens) as well as by time. */
    fun hasQuota(packageName: String): Boolean = isTikTok(packageName)

    fun canonicalKey(packageName: String): String =
        if (isTikTok(packageName)) TIKTOK_GLOBAL else packageName

    /** The package [app] is installed as: TikTok has two. */
    fun installed(context: Context, app: String): String =
        if (isTikTok(app) && !isPackageInstalled(context, app)) TIKTOK_TRILL else app

    fun isPackageInstalled(context: Context, packageName: String): Boolean = try {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, 0)
        }
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    fun isInstagramInstalled(context: Context): Boolean = isPackageInstalled(context, INSTAGRAM)

    fun isYouTubeInstalled(context: Context): Boolean = isPackageInstalled(context, YOUTUBE)

    fun isTikTokInstalled(context: Context): Boolean =
        isPackageInstalled(context, TIKTOK_GLOBAL) || isPackageInstalled(context, TIKTOK_TRILL)
}
