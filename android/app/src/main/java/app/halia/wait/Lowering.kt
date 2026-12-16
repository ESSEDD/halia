package app.halia.wait

import android.content.res.Resources
import app.halia.AppTargets
import app.halia.R
import app.halia.data.settings.FocusSchedule
import app.halia.data.settings.Settings
import app.halia.design.AppLook
import app.halia.domain.pause.Level
import app.halia.domain.shortform.ShortFormRules
import app.halia.words.text

/**
 * Something that makes Halia do less. It waits 30 seconds, so that a moment of haste does not
 * decide. The opposite is always immediate.
 */
sealed interface Lowering {

    /** The app it is about, if it is about one. */
    val app: AppLook? get() = null

    fun applyTo(settings: Settings): Settings

    data class TurnOff(override val app: AppLook) : Lowering {
        override fun applyTo(settings: Settings) =
            settings.withApp(app.packageName) { it.copy(enabled = false) }
    }

    data class RemovePause(override val app: AppLook) : Lowering {
        override fun applyTo(settings: Settings) =
            settings.withApp(app.packageName) { it.copy(pause = false) }
    }

    data class RemoveTimer(override val app: AppLook) : Lowering {
        override fun applyTo(settings: Settings) =
            settings.withApp(app.packageName) { it.copy(sessionTimer = false) }
    }

    /** Reels or Shorts for a while every day, instead of never. */
    data class AllowShortFormQuota(override val app: AppLook) : Lowering {
        override fun applyTo(settings: Settings) = settings.withApp(app.packageName) {
            it.copy(blockShortForm = true, shortFormQuota = true)
        }
    }

    /** TikTok's feed, which the strict mode stops. */
    data class ReleaseFeed(override val app: AppLook) : Lowering {
        override fun applyTo(settings: Settings) =
            settings.withApp(app.packageName) { it.copy(blockShortForm = false) }
    }

    data class ShowExplore(override val app: AppLook) : Lowering {
        override fun applyTo(settings: Settings) =
            settings.withApp(app.packageName) { it.copy(blockExplore = false) }
    }

    /** @property videos per session, 0 for no limit. */
    data class MoreVideos(override val app: AppLook, val videos: Int) : Lowering {
        override fun applyTo(settings: Settings) =
            settings.withApp(app.packageName) { it.copy(videosPerSession = videos) }
    }

    /** Of an app the user added. */
    data class Remove(override val app: AppLook) : Lowering {
        override fun applyTo(settings: Settings) = settings.copy(
            apps = settings.apps - app.packageName,
            customApps = settings.customApps.filterNot { it.packageName == app.packageName }
        )
    }

    /**
     * @property app null for the general level.
     * @property level null to follow the general one, which is [effective].
     */
    data class LowerLevel(override val app: AppLook?, val level: Level?, val effective: Level) :
        Lowering {
        override fun applyTo(settings: Settings) = settings.withLevel(app?.packageName, level)
    }

    /** @property app null for all of them. */
    data class RemoveNightChallenge(override val app: AppLook? = null) : Lowering {
        override fun applyTo(settings: Settings) = if (app == null) {
            settings.copy(night = settings.night.copy(enabled = false))
        } else {
            settings.withApp(app.packageName) { it.copy(nightChallenge = false) }
        }
    }

    /** @property after null to delete it. */
    data class WeakenSchedule(val before: FocusSchedule, val after: FocusSchedule?) : Lowering {
        override fun applyTo(settings: Settings) = if (after == null) {
            settings.copy(focusSchedules = settings.focusSchedules.filterNot { it.id == before.id })
        } else {
            settings.withSchedule(after)
        }
    }

    /** Everything: what Halia has recorded too. */
    data object Erase : Lowering {
        override fun applyTo(settings: Settings) = Settings()
    }
}

/**
 * @property context what is being done: "Turn Halia off in Instagram".
 * @property effect what changes once done.
 */
data class LoweringWords(
    val context: String,
    val title: String,
    val effect: String,
    val back: String,
    /** With a place for the seconds. */
    val waiting: Int,
    val ready: String,
    val keep: String
)

@Suppress("CyclomaticComplexMethod", "LongMethod") // a table: what is said in each case
fun Resources.words(lowering: Lowering): LoweringWords {
    val name = lowering.app?.name.orEmpty()
    val shortForm = getString(shortFormName(lowering.app?.packageName.orEmpty()))
    return when (lowering) {
        is Lowering.TurnOff -> LoweringWords(
            getString(R.string.turn_off_context, name),
            getString(R.string.turn_off_title),
            turnOffEffect(lowering.app),
            getString(R.string.turn_off_back),
            R.string.turn_off_waiting,
            getString(R.string.turn_off_ready),
            getString(R.string.turn_off_keep)
        )

        is Lowering.RemovePause ->
            change(
                getString(R.string.lower_pause, name),
                getString(R.string.lower_pause_effect, name)
            )

        is Lowering.RemoveTimer ->
            change(
                getString(R.string.lower_timer, name),
                getString(R.string.lower_timer_effect, name)
            )

        is Lowering.AllowShortFormQuota -> change(
            getString(R.string.lower_short_form, shortForm),
            getString(R.string.lower_short_form_effect, ShortFormRules.QUOTA_MINUTES, shortForm)
        )

        is Lowering.ReleaseFeed -> change(
            getString(R.string.lower_feed, shortForm),
            getString(R.string.lower_feed_effect, shortForm)
        )

        is Lowering.ShowExplore ->
            change(getString(R.string.lower_explore), getString(R.string.lower_explore_effect))

        is Lowering.MoreVideos -> change(
            getString(R.string.lower_videos, name),
            if (lowering.videos == 0) {
                getString(R.string.lower_videos_effect_none)
            } else {
                getString(R.string.lower_videos_effect, lowering.videos)
            }
        )

        is Lowering.Remove -> change(
            getString(R.string.lower_remove, name),
            getString(R.string.lower_remove_effect, name)
        )

        is Lowering.LowerLevel -> change(
            if (lowering.app == null) {
                getString(R.string.lower_level)
            } else {
                getString(R.string.lower_level_app, name)
            },
            getString(lowering.effective.text(hasNight = false))
        )

        is Lowering.RemoveNightChallenge -> change(
            if (lowering.app == null) {
                getString(R.string.lower_night)
            } else {
                getString(R.string.lower_night_app, name)
            },
            getString(R.string.lower_night_effect)
        )

        is Lowering.WeakenSchedule -> change(
            getString(R.string.schedule_switch, lowering.before.name),
            getString(R.string.lower_schedule_effect)
        )

        Lowering.Erase -> LoweringWords(
            getString(R.string.erase),
            getString(R.string.erase_title),
            getString(R.string.erase_text),
            getString(R.string.erase_back),
            R.string.erase_waiting,
            getString(R.string.erase_confirm),
            getString(R.string.lower_keep)
        )
    }
}

private fun Resources.change(context: String, effect: String) = LoweringWords(
    context,
    getString(R.string.lower_title),
    effect,
    getString(R.string.lower_back),
    R.string.lower_waiting,
    getString(R.string.lower_ready),
    getString(R.string.lower_keep)
)

private fun Resources.turnOffEffect(app: AppLook): String = when (app.packageName) {
    AppTargets.INSTAGRAM -> getString(R.string.turn_off_instagram, app.name)
    AppTargets.YOUTUBE -> getString(R.string.turn_off_youtube, app.name)
    AppTargets.FACEBOOK -> getString(R.string.turn_off_facebook, app.name)
    else -> getString(R.string.turn_off_other, app.name)
}

/** What each app calls its videos picked by the algorithm. */
fun shortFormName(app: String): Int = when {
    app == AppTargets.INSTAGRAM || app == AppTargets.FACEBOOK -> R.string.reels
    app == AppTargets.YOUTUBE -> R.string.shorts
    else -> R.string.for_you
}
