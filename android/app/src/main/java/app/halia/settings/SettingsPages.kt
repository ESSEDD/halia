package app.halia.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.data.settings.Settings
import app.halia.design.BackHeader
import app.halia.design.Gap
import app.halia.design.GroupTitle
import app.halia.design.Halia
import app.halia.design.HaliaCard
import app.halia.design.Label
import app.halia.design.RadioGroup
import app.halia.design.RadioRow
import app.halia.design.RowsCard
import app.halia.design.ScrollingScreen
import app.halia.design.Stepper
import app.halia.design.SwitchRow
import app.halia.wait.Lowering
import app.halia.words.duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A page with its name and what it is about. */
@Composable
internal fun Page(
    title: String,
    text: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) = ScrollingScreen {
    BackHeader(title, onBack)
    Text(
        text,
        Modifier.padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 20.dp),
        Halia.colors.sub
    )
    content()
}

@Composable
internal fun PageNote(text: String) =
    Label(text, Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp))

private val PAUSE_SECONDS = listOf(2, 4, 6)

@Composable
fun PausesPage(settings: Settings, actions: PageActions) = Page(
    stringResource(R.string.pauses),
    stringResource(R.string.pauses_text),
    actions.onBack
) {
    val pause = settings.pause
    RowsCard(
        note = stringResource(R.string.pauses_note),
        rows = arrayOf(
            {
                RadioGroup(
                    stringResource(R.string.pauses_wait),
                    PAUSE_SECONDS.map<Int, @Composable () -> Unit> { seconds ->
                        {
                            RadioRow(
                                stringResource(R.string.pauses_seconds, seconds),
                                null,
                                seconds == pause.seconds
                            ) {
                                when {
                                    seconds < pause.seconds ->
                                        actions.onLower(Lowering.ShorterPause(seconds))

                                    seconds > pause.seconds -> actions.onChange {
                                        it.copy(pause = it.pause.copy(seconds = seconds))
                                    }
                                }
                            }
                        }
                    }
                )
            },
            {
                SwitchRow(
                    stringResource(R.string.pauses_skip),
                    stringResource(R.string.pauses_skip_text),
                    pause.emergencySkip
                ) { isOn ->
                    actions.onChange { it.copy(pause = it.pause.copy(emergencySkip = isOn)) }
                }
            }
        )
    )
    GroupTitle(stringResource(R.string.inside))
    RowsCard(rows = arrayOf({ TimeInSight(settings.timerIndicator, actions) }))
}

/** In the order in which they are stored. */
private val INDICATORS = listOf(
    R.string.inside_line to R.string.inside_line_text,
    R.string.inside_pill to R.string.inside_pill_text,
    R.string.inside_hidden to R.string.inside_hidden_text
)

@Composable
private fun TimeInSight(current: Int, actions: PageActions) = RadioGroup(
    stringResource(R.string.inside_time),
    INDICATORS.mapIndexed<Pair<Int, Int>, @Composable () -> Unit> { i, (name, text) ->
        {
            RadioRow(stringResource(name), stringResource(text), i == current) {
                actions.onChange { it.copy(timerIndicator = i) }
            }
        }
    }
)

@Composable
fun NightPage(settings: Settings, actions: PageActions) = Page(
    stringResource(R.string.night),
    stringResource(R.string.night_text),
    actions.onBack
) {
    val night = settings.night
    val isOn = night.enabled && night.longerPause
    RowsCard(
        rows = arrayOf(
            {
                SwitchRow(stringResource(R.string.night_longer), null, isOn) { turnOn ->
                    if (turnOn) {
                        actions.onChange {
                            it.copy(night = it.night.copy(enabled = true, longerPause = true))
                        }
                    } else {
                        actions.onLower(Lowering.ShorterNight)
                    }
                }
            },
            if (isOn) {
                {
                    TimeRow(stringResource(R.string.from), night.startMinutes) { minutes ->
                        actions.onChange { it.copy(night = it.night.copy(startMinutes = minutes)) }
                    }
                }
            } else {
                null
            },
            if (isOn) {
                {
                    TimeRow(stringResource(R.string.until), night.endMinutes) { minutes ->
                        actions.onChange { it.copy(night = it.night.copy(endMinutes = minutes)) }
                    }
                }
            } else {
                null
            }
        )
    )
}

/** Steps of five minutes, from five minutes to four hours. */
val GOAL_MINUTES = 5..240 step 5

@Composable
fun GoalPage(settings: Settings, actions: PageActions) = Page(
    stringResource(R.string.goal),
    stringResource(R.string.goal_text),
    actions.onBack
) {
    HaliaCard {
        Column(Modifier.padding(vertical = 16.dp).align(Alignment.CenterHorizontally)) {
            GoalStepper(settings.dailyGoalMinutes) { minutes ->
                actions.onChange { it.copy(dailyGoalMinutes = minutes) }
            }
        }
    }
    PageNote(stringResource(R.string.goal_note))
}

@Composable
fun GoalStepper(minutes: Int, onChange: (Int) -> Unit) = Stepper(
    minutes,
    GOAL_MINUTES,
    LocalContext.current.resources.duration(minutes),
    stringResource(R.string.goal_less),
    stringResource(R.string.goal_more)
) { onChange(it.coerceIn(GOAL_MINUTES.first, GOAL_MINUTES.last)) }

@Composable
fun AboutPage(version: String, onBack: () -> Unit) = Page(
    stringResource(R.string.about_version, version),
    stringResource(R.string.about_text),
    onBack
) {
    val context = LocalContext.current
    val licence by produceState("") {
        value = withContext(Dispatchers.IO) {
            context.assets.open("licenses/outfit-ofl.txt").bufferedReader().use { it.readText() }
        }
    }
    Text(stringResource(R.string.about_gpl), Modifier.padding(horizontal = 4.dp))
    Gap(Halia.block)
    Text(stringResource(R.string.about_font), Modifier.padding(horizontal = 4.dp))
    PageNote(licence)
}
