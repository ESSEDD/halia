package app.halia.apps

import android.content.res.Resources
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.halia.AppTargets
import app.halia.R
import app.halia.data.settings.NightSettings
import app.halia.design.AppIcon
import app.halia.design.BackHeader
import app.halia.design.BigNumber
import app.halia.design.Gap
import app.halia.design.GroupTitle
import app.halia.design.Halia
import app.halia.design.HaliaType
import app.halia.design.Label
import app.halia.design.LinkRow
import app.halia.design.OutlinedPill
import app.halia.design.RadioGroup
import app.halia.design.RadioRow
import app.halia.design.RowsCard
import app.halia.design.ScrollingScreen
import app.halia.design.SwitchRow
import app.halia.wait.Lowering
import app.halia.wait.shortFormName
import app.halia.words.clock
import app.halia.words.duration
import app.halia.words.figures
import app.halia.words.inside
import app.halia.words.listing
import app.halia.words.spokenDuration
import app.halia.words.title

/** One app: its time today and what Halia does there. */
@Composable
fun AppScreen(state: AppState, actions: AppActions) = ScrollingScreen {
    val name = state.app.name
    BackHeader(name, actions.onBack) { AppIcon(state.app, 32.dp) }
    Numbers(state)
    if (state.settings.enabled) {
        if (state.hasShortForm) Algorithm(state, actions)
        Opening(state, actions)
        Time(state, actions)
        if (state.hasSession) {
            Gap(Halia.block)
            OutlinedPill(stringResource(R.string.app_end_session), actions.onEndSession)
            Label(
                stringResource(R.string.app_end_session_note, name),
                Modifier.padding(start = 4.dp, end = 4.dp, top = Halia.small)
            )
        }
    } else {
        Text(
            stringResource(R.string.app_is_off, name),
            Modifier.padding(start = 4.dp, end = 4.dp, top = Halia.block),
            style = HaliaType.line
        )
    }
    if (state.isAdded) {
        Gap(Halia.block)
        OutlinedPill(
            stringResource(R.string.app_remove, name),
            { actions.onLower(Lowering.Remove(state.app)) }
        )
    }
}

@Composable
private fun Numbers(state: AppState) = Column(
    Modifier.padding(start = 4.dp, end = 4.dp, top = Halia.block)
) {
    val res = LocalContext.current.resources
    BigNumber(res.figures(state.minutes), res.spokenDuration(state.minutes))
    Gap(4.dp)
    Text(res.opensToday(state), color = Halia.colors.sub)
    val goal = state.settings.goalMinutes
    if (state.settings.enabled && goal != null && state.overGoal > 0) {
        Text(
            stringResource(
                R.string.app_over_goal,
                res.duration(state.overGoal),
                res.duration(goal)
            ),
            style = HaliaType.label
        )
    }
}

private fun Resources.opensToday(state: AppState): String {
    val opens = getQuantityString(R.plurals.opens, state.opens, state.opens)
    if (state.stayedOut == 0) return getString(R.string.app_today, opens)
    val times = getQuantityString(R.plurals.today_times, state.stayedOut, state.stayedOut)
    return getString(R.string.app_today_stayed_out, opens, times)
}

@Composable
private fun Algorithm(state: AppState, actions: AppActions) {
    val app = state.app.packageName
    val isTikTok = AppTargets.isTikTok(app)
    val shortForm = stringResource(shortFormName(app))
    GroupTitle(stringResource(R.string.app_algorithm))
    RowsCard(
        note = when (app) {
            AppTargets.INSTAGRAM -> stringResource(R.string.app_sent_reels)
            AppTargets.YOUTUBE -> stringResource(R.string.app_sent_shorts)
            else -> null
        },
        rows = arrayOf(
            {
                SwitchRow(
                    if (isTikTok) {
                        stringResource(R.string.app_stop_feed)
                    } else {
                        stringResource(R.string.app_hide, shortForm)
                    },
                    stringResource(
                        when (app) {
                            AppTargets.INSTAGRAM -> R.string.app_hide_reels
                            AppTargets.YOUTUBE -> R.string.app_hide_shorts
                            else -> R.string.app_stop_feed_text
                        }
                    ),
                    state.settings.blockShortForm
                ) { isOn ->
                    if (isOn) {
                        actions.onChange { it.copy(blockShortForm = true) }
                    } else {
                        actions.onLower(Lowering.ShowShortForm(state.app))
                    }
                }
            },
            if (state.hasExplore) {
                {
                    SwitchRow(
                        stringResource(R.string.app_hide, stringResource(R.string.explore)),
                        stringResource(R.string.app_hide_explore),
                        state.settings.blockExplore
                    ) { isOn ->
                        if (isOn) {
                            actions.onChange { it.copy(blockExplore = true) }
                        } else {
                            actions.onLower(Lowering.ShowExplore(state.app))
                        }
                    }
                }
            } else {
                null
            }
        )
    )
}

/** The time and the videos are chosen in the pause: without it there is nothing to choose. */
@Composable
private fun Opening(state: AppState, actions: AppActions) {
    val settings = state.settings
    GroupTitle(stringResource(R.string.app_opening))
    RowsCard(
        note = stringResource(R.string.app_pause_note),
        rows = arrayOf(
            {
                SwitchRow(
                    stringResource(R.string.app_pause_title),
                    stringResource(R.string.app_pause_text),
                    settings.pause
                ) { isOn ->
                    if (isOn) {
                        actions.onChange { it.copy(pause = true) }
                    } else {
                        actions.onLower(Lowering.RemovePause(state.app))
                    }
                }
            },
            if (settings.pause) {
                { LevelRow(state, actions.onLevel) }
            } else {
                null
            },
            if (settings.pause) {
                {
                    SwitchRow(
                        stringResource(R.string.app_timer_title),
                        stringResource(R.string.app_timer_text),
                        settings.sessionTimer
                    ) { isOn ->
                        if (isOn) {
                            actions.onChange { it.copy(sessionTimer = true) }
                        } else {
                            actions.onLower(Lowering.RemoveTimer(state.app))
                        }
                    }
                }
            } else {
                null
            },
            if (settings.pause && state.hasQuota) {
                { Videos(state, actions) }
            } else {
                null
            }
        )
    )
}

@Composable
private fun Time(state: AppState, actions: AppActions) {
    val res = LocalContext.current.resources
    val general = state.generalGoal
    GroupTitle(stringResource(R.string.app_time))
    RowsCard(
        note = when {
            state.settings.goalMinutes == null -> stringResource(R.string.app_does_not_count)

            general.apps.size == 1 -> stringResource(R.string.app_counts_alone)

            else -> stringResource(
                R.string.app_counts,
                res.duration(general.minutes),
                res.listing(general.apps)
            )
        },
        rows = arrayOf(
            {
                GoalChoice(state.settings.goalMinutes, state.proposal) { goal ->
                    actions.onChange { it.copy(goalMinutes = goal) }
                }
            },
            if (state.settings.pause && state.night != null && state.level.hasChallenge) {
                { NightRow(state, state.night, actions) }
            } else {
                null
            }
        )
    )
}

@Composable
private fun LevelRow(state: AppState, onLevel: () -> Unit) = LinkRow(
    stringResource(R.string.app_level),
    if (state.settings.level == null) {
        stringResource(R.string.app_level_general, stringResource(state.level.inside))
    } else {
        stringResource(R.string.app_level_own, stringResource(state.level.title))
    },
    onClick = onLevel
)

/** Only with a level that has challenges and while they are on at night. */
@Composable
private fun NightRow(state: AppState, night: NightSettings, actions: AppActions) = SwitchRow(
    stringResource(R.string.app_night, clock(night.startMinutes), clock(night.endMinutes)),
    stringResource(R.string.app_night_text),
    state.settings.nightChallenge
) { isOn ->
    if (isOn) {
        actions.onChange { it.copy(nightChallenge = true) }
    } else {
        actions.onLower(Lowering.RemoveNightChallenge(state.app))
    }
}

private const val NO_LIMIT = 0
private val VIDEOS = listOf(5, 10, 20, NO_LIMIT)

@Composable
private fun Videos(state: AppState, actions: AppActions) {
    val current = state.settings.videosPerSession
    fun choose(videos: Int) {
        val isMore = current != NO_LIMIT && (videos == NO_LIMIT || videos > current)
        when {
            videos == current -> Unit
            isMore -> actions.onLower(Lowering.MoreVideos(state.app, videos))
            else -> actions.onChange { it.copy(videosPerSession = videos) }
        }
    }
    RadioGroup(
        stringResource(R.string.app_videos_title),
        VIDEOS.map<Int, @Composable () -> Unit> { videos ->
            {
                RadioRow(
                    if (videos == NO_LIMIT) {
                        stringResource(R.string.app_videos_none)
                    } else {
                        stringResource(R.string.app_videos_option, videos)
                    },
                    stringResource(
                        if (videos == NO_LIMIT) {
                            R.string.app_videos_none_text
                        } else {
                            R.string.app_videos_option_text
                        }
                    ).takeIf { videos == current },
                    videos == current
                ) { choose(videos) }
            }
        }
    )
}
