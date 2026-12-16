package app.halia.ui

import android.content.Context
import androidx.annotation.DrawableRes
import app.halia.AppTargets
import app.halia.R
import app.halia.StatsManager
import app.halia.SupervisedApps
import app.halia.data.settings.CustomApp

/** Presentation metadata for each supervised app. */
data class AppMeta(
    val packageName: String,
    val statsKey: String,
    val name: String,
    val company: String,
    val shortForm: String,
    @DrawableRes val icon: Int,
    val brandColor: Int,
    val blockTitle: String,
    val blockSubtitle: String,
    val pauseTitle: String,
    val pauseSubtitle: String,
    val blockedNoun: String,
    val kind: Kind = Kind.SHORTS,
    /** Added by the user: general protections only (pause + session timer + focus). */
    val isCustom: Boolean = false
) {
    /** SHORTS: tab shield (Instagram, YouTube) · VIDEO_FEED: video quota (TikTok) · TEXT_FEED: screen quota (X, Reddit). */
    enum class Kind { SHORTS, VIDEO_FEED, TEXT_FEED }

    fun isInstalled(context: Context): Boolean = when {
        packageName == AppTargets.INSTAGRAM -> AppTargets.isInstagramInstalled(context)
        packageName == AppTargets.YOUTUBE -> AppTargets.isYouTubeInstalled(context)
        AppTargets.isTikTok(packageName) -> AppTargets.isTikTokInstalled(context)
        else -> AppTargets.isPackageInstalled(context, packageName)
    }

    companion object {
        /** Built-in apps followed by the user's custom ones. */
        fun all(supervised: SupervisedApps): List<AppMeta> =
            BUILT_IN + supervised.custom.map { custom(it) }

        fun custom(e: CustomApp) = AppMeta(
            e.packageName, e.packageName, e.label, "App personalizada", "scrolls",
            R.drawable.ic_apps, Palette.SECONDARY,
            "Temporizador de sesión", "La pausa al abrir y el tiempo que elijas",
            "Pausa consciente al abrir", "Un respiro antes de entrar en ${e.label}",
            "scrolls", Kind.TEXT_FEED, isCustom = true
        )

        val BUILT_IN = listOf(
            AppMeta(
                AppTargets.INSTAGRAM, StatsManager.APP_IG, "Instagram", "Meta Platforms", "Reels",
                R.drawable.ic_photo_camera, Palette.PRIMARY,
                "Neutralizar botón de Reels", "Mantiene feed y DMs limpios · sin scroll al siguiente Reel",
                "Pausa consciente antes de abrir", "Un respiro para desactivar el piloto automático",
                "Reels"
            ),
            AppMeta(
                AppTargets.YOUTUBE, StatsManager.APP_YT, "YouTube", "Google LLC", "Shorts",
                R.drawable.ic_smart_display, Palette.TERTIARY,
                "Ocultar pestaña Shorts", "Solo búsqueda y vídeos en formato horizontal",
                "Pausa consciente al abrir", "Pregunta amablemente tu intención",
                "Shorts"
            ),
            AppMeta(
                AppTargets.TIKTOK_GLOBAL, StatsManager.APP_TT, "TikTok", "ByteDance Ltd.", "Scrolls",
                R.drawable.ic_music_note, Palette.TIKTOK,
                "Freno anti-scroll", "Corta el deslizamiento infinito del feed",
                "Pausa obligatoria + aviso reflexivo", "Guía de respiración breve antes de entrar",
                "Scrolls", Kind.VIDEO_FEED
            ),
            AppMeta(
                AppTargets.X, StatsManager.APP_X, "X", "X Corp.", "scrolls",
                R.drawable.ic_tag, Palette.ON_SURFACE,
                "Temporizador de sesión", "La pausa al abrir y el tiempo que elijas",
                "Pausa consciente al abrir", "Un respiro antes de entrar en el timeline",
                "scrolls", Kind.TEXT_FEED
            ),
            AppMeta(
                AppTargets.REDDIT, StatsManager.APP_RD, "Reddit", "Reddit Inc.", "scrolls",
                R.drawable.ic_chat_bubble, Palette.TERTIARY,
                "Temporizador de sesión", "La pausa al abrir y el tiempo que elijas",
                "Pausa consciente al abrir", "Un respiro antes de entrar en el feed",
                "scrolls", Kind.TEXT_FEED
            )
        )
    }
}
