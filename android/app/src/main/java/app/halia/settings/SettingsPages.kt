package app.halia.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.apps.GoalRow
import app.halia.data.settings.Settings
import app.halia.design.AppLook
import app.halia.design.BackHeader
import app.halia.design.Gap
import app.halia.design.Halia
import app.halia.design.Label
import app.halia.design.RowsCard
import app.halia.design.ScrollingScreen
import app.halia.design.SwitchRow
import app.halia.design.button
import app.halia.wait.Lowering
import app.halia.words.generalGoal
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

@Composable
fun NightPage(settings: Settings, actions: PageActions) = Page(
    stringResource(R.string.night),
    stringResource(R.string.night_text),
    actions.onBack
) {
    val night = settings.night
    val isOn = night.enabled
    RowsCard(
        rows = arrayOf(
            {
                SwitchRow(stringResource(R.string.night_challenge), null, isOn) { turnOn ->
                    if (turnOn) {
                        actions.onChange { it.copy(night = it.night.copy(enabled = true)) }
                    } else {
                        actions.onLower(Lowering.RemoveNightChallenge())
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
    PageNote(stringResource(R.string.night_note))
}

/** The goals of the apps that are on, whose sum is the general one. Each is changed in its screen. */
@Composable
fun GoalPage(
    settings: Settings,
    apps: List<AppLook>,
    onOpen: (AppLook) -> Unit,
    onBack: () -> Unit
) = Page(stringResource(R.string.general_goal), stringResource(R.string.goal_text), onBack) {
    val on = apps.filter { settings.app(it.packageName).enabled }
    val goals = settings.goals(on.map { it.packageName })
    val sum = LocalContext.current.resources.generalGoal(goals, without = emptyList())
    RowsCard(
        note = "$sum.",
        rows = on.map<AppLook, @Composable () -> Unit> { app ->
            {
                val row = Modifier.button(RoundedCornerShape(12.dp), { onOpen(app) })
                GoalRow(app, null, goals[app.packageName], row)
            }
        }.toTypedArray()
    )
    PageNote(stringResource(R.string.goal_note))
}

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
