package app.halia.apps

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.halia.AppTargets
import app.halia.R
import app.halia.design.RadioGroup
import app.halia.design.RadioRow
import app.halia.design.SwitchRow
import app.halia.domain.shortform.ShortFormRules
import app.halia.domain.usage.HaliaDay
import app.halia.wait.Lowering
import app.halia.wait.shortFormName
import app.halia.words.clock

/** TikTok is all one feed: either its videos stop or they do not. */
@Composable
fun FeedRow(state: AppState, actions: AppActions) = SwitchRow(
    stringResource(R.string.app_stop_feed),
    stringResource(R.string.app_stop_feed_text),
    state.settings.blockShortForm
) { isOn ->
    if (isOn) {
        actions.onChange { it.copy(blockShortForm = true) }
    } else {
        actions.onLower(Lowering.ReleaseFeed(state.app))
    }
}

/**
 * Reels or Shorts: hidden or with a daily quota. Always visible is not on offer, but it is said to
 * whoever has them so.
 */
@Composable
fun ShortFormChoice(state: AppState, actions: AppActions) {
    val settings = state.settings
    val isInstagram = state.app.packageName == AppTargets.INSTAGRAM
    RadioGroup(
        stringResource(shortFormName(state.app.packageName)),
        listOfNotNull(
            {
                RadioRow(
                    stringResource(R.string.app_short_hidden),
                    stringResource(
                        if (isInstagram) R.string.app_hide_reels else R.string.app_hide_shorts
                    ),
                    settings.alwaysHidesShortForm
                ) { actions.onChange { it.copy(blockShortForm = true, shortFormQuota = false) } }
            },
            {
                RadioRow(
                    stringResource(R.string.app_short_quota),
                    stringResource(
                        R.string.app_short_quota_text,
                        ShortFormRules.QUOTA_MINUTES,
                        clock(HaliaDay.START_HOUR * 60)
                    ),
                    settings.blockShortForm && settings.shortFormQuota
                ) {
                    when {
                        settings.alwaysHidesShortForm ->
                            actions.onLower(Lowering.AllowShortFormQuota(state.app))

                        !settings.blockShortForm -> actions.onChange {
                            it.copy(blockShortForm = true, shortFormQuota = true)
                        }
                    }
                }
            },
            if (settings.blockShortForm) {
                null
            } else {
                {
                    RadioRow(
                        stringResource(R.string.app_short_shown),
                        stringResource(R.string.app_short_shown_text),
                        true
                    ) {}
                }
            }
        )
    )
}
