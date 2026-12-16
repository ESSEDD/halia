package app.halia.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.data.settings.Settings
import app.halia.design.AppLook
import app.halia.design.GroupTitle
import app.halia.design.RadioCard
import app.halia.design.RadioGroup
import app.halia.design.RadioRow
import app.halia.design.RowsCard
import app.halia.design.SwitchRow
import app.halia.domain.pause.Level
import app.halia.wait.Lowering
import app.halia.words.inside
import app.halia.words.text
import app.halia.words.title

/** The general level, and what else there is in and after the pause. */
@Composable
fun LevelPage(settings: Settings, actions: PageActions) = Page(
    stringResource(R.string.level),
    stringResource(R.string.level_about),
    actions.onBack
) {
    Levels {
        Level.entries.forEach { LevelCard(it, settings, null, settings.pause.level, actions) }
    }
    PageNote(stringResource(R.string.level_note_hidden))
    PageNote(stringResource(R.string.level_note_wait))
    GroupTitle(stringResource(R.string.waiting))
    RowsCard(
        rows = arrayOf({
            SwitchRow(
                stringResource(R.string.pauses_skip),
                stringResource(R.string.pauses_skip_text),
                settings.pause.emergencySkip
            ) { isOn ->
                actions.onChange { it.copy(pause = it.pause.copy(emergencySkip = isOn)) }
            }
        })
    )
    GroupTitle(stringResource(R.string.inside))
    RowsCard(rows = arrayOf({ TimeInSight(settings.timerIndicator, actions) }))
}

/** The level of one app: the general one or its own. */
@Composable
fun AppLevelPage(settings: Settings, app: AppLook, actions: PageActions) = Page(
    stringResource(R.string.level),
    stringResource(R.string.level_app_about, app.name),
    actions.onBack
) {
    val own = settings.chosen(app.packageName).level
    val general = stringResource(settings.pause.level.inside)
    Levels {
        RadioCard(
            stringResource(R.string.level_general),
            stringResource(R.string.level_general_text, general),
            own == null
        ) { actions.changeLevel(settings, app, null) }
        Level.entries.forEach { LevelCard(it, settings, app, own, actions) }
    }
    PageNote(stringResource(R.string.level_app_note))
}

@Composable
private fun Levels(cards: @Composable () -> Unit) =
    Column(Modifier.selectableGroup(), Arrangement.spacedBy(12.dp)) { cards() }

@Composable
private fun LevelCard(
    level: Level,
    settings: Settings,
    app: AppLook?,
    current: Level?,
    actions: PageActions
) = RadioCard(
    stringResource(level.title),
    stringResource(level.text(settings.night.enabled)),
    level == current
) { actions.changeLevel(settings, app, level) }

/**
 * At once if the app, or all of them, end up with the same or more; after the wait otherwise.
 *
 * @param level null to follow the general one.
 */
private fun PageActions.changeLevel(settings: Settings, app: AppLook?, level: Level?) {
    val general = settings.pause.level
    val before = if (app == null) general else settings.level(app.packageName)
    val after = level ?: general
    if (after < before) {
        onLower(Lowering.LowerLevel(app, level, after))
    } else {
        onChange { it.withLevel(app?.packageName, level) }
    }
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
