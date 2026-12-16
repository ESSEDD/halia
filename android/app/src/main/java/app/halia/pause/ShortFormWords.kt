package app.halia.pause

import android.content.res.Resources
import app.halia.AppTargets
import app.halia.R
import app.halia.domain.shortform.ShortFormRules
import app.halia.domain.usage.HaliaDay
import app.halia.wait.shortFormName
import app.halia.words.clock

/** What is said where Reels or Shorts would open. */
internal fun Resources.hiddenTitle(state: PauseState): String = when {
    state.settings.shortFormQuota ->
        getString(R.string.short_quota_title, ShortFormRules.QUOTA_MINUTES, shortForm(state))

    isInstagram(state) -> getString(R.string.reels_title)

    else -> getString(R.string.shorts_title)
}

/** What can still be done, and when the quota comes back. */
internal fun Resources.hiddenText(state: PauseState): String {
    val rest = getString(if (isInstagram(state)) R.string.reels_text else R.string.shorts_text)
    if (!state.settings.shortFormQuota) return rest
    val isTomorrow = state.now.hour >= HaliaDay.START_HOUR
    val back = if (isTomorrow) R.string.short_quota_tomorrow else R.string.short_quota_today
    return getString(back, clock(HaliaDay.START_HOUR * 60)) + " " + rest
}

/** "Reels", "Shorts". */
internal fun Resources.shortForm(state: PauseState) =
    getString(shortFormName(state.app.packageName))

private fun isInstagram(state: PauseState) = state.app.packageName == AppTargets.INSTAGRAM
