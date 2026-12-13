package com.antiscroll.app

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

object AppTargets {
    const val INSTAGRAM = "com.instagram.android"
    const val YOUTUBE = "com.google.android.youtube"
    const val TIKTOK_GLOBAL = "com.zhiliaoapp.musically"
    const val TIKTOK_TRILL = "com.ss.android.ugc.trill"

    const val X = "com.twitter.android"
    const val REDDIT = "com.reddit.frontpage"

    val BUILT_IN = setOf(INSTAGRAM, YOUTUBE, TIKTOK_GLOBAL, TIKTOK_TRILL, X, REDDIT)

    /** Every supervised package: built-ins + the apps the user added (see [CustomApps]). */
    val ALL: Set<String> get() = CustomApps.supervised

    fun isCustom(packageName: String): Boolean = CustomApps.isCustom(packageName)

    fun isTikTok(packageName: String): Boolean =
        packageName == TIKTOK_GLOBAL || packageName == TIKTOK_TRILL

    /**
     * Text feeds (X, Reddit) and custom apps: protected by the mindful pause + session timer
     * only, so the service listens to window changes alone (no content / scroll events).
     */
    fun isTextFeed(packageName: String): Boolean =
        packageName == X || packageName == REDDIT || isCustom(packageName)

    /** Apps whose session is limited by a quota (videos or screens) as well as by time. */
    fun hasQuota(packageName: String): Boolean = isTikTok(packageName)

    fun canonicalKey(packageName: String): String =
        if (isTikTok(packageName)) TIKTOK_GLOBAL else packageName

    fun getDisplayName(packageName: String): String = when {
        packageName == INSTAGRAM -> "Instagram"
        packageName == YOUTUBE -> "YouTube"
        isTikTok(packageName) -> "TikTok"
        packageName == X -> "X"
        packageName == REDDIT -> "Reddit"
        else -> CustomApps.label(packageName) ?: packageName
    }

    fun getShortFormName(packageName: String): String = when {
        packageName == INSTAGRAM -> "Reels"
        packageName == YOUTUBE -> "Shorts"
        isTikTok(packageName) -> "TikTok"
        isTextFeed(packageName) -> "feed"
        else -> "vídeos cortos"
    }

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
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
    }

    fun isInstagramInstalled(context: Context): Boolean =
        isPackageInstalled(context, INSTAGRAM)

    fun isYouTubeInstalled(context: Context): Boolean =
        isPackageInstalled(context, YOUTUBE)

    fun isTikTokInstalled(context: Context): Boolean =
        isPackageInstalled(context, TIKTOK_GLOBAL) || isPackageInstalled(context, TIKTOK_TRILL)
}
