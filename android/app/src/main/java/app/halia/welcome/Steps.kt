package app.halia.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.apps.GoalChoice
import app.halia.apps.GoalRow
import app.halia.apps.whatHaliaDoes
import app.halia.design.AppIcon
import app.halia.design.AppLook
import app.halia.design.AskScreen
import app.halia.design.BasicRow
import app.halia.design.CardLine
import app.halia.design.CheckLook
import app.halia.design.FilledPill
import app.halia.design.Gap
import app.halia.design.Halia
import app.halia.design.HaliaCard
import app.halia.design.HaliaIcon
import app.halia.design.HaliaIconImage
import app.halia.design.HaliaType
import app.halia.design.Label
import app.halia.design.NumberedSteps
import app.halia.design.OutlinedPill
import app.halia.design.RowsCard
import app.halia.design.Say
import app.halia.design.button
import app.halia.design.styledText
import app.halia.domain.usage.Goals
import app.halia.words.duration

@Composable
fun HelloStep(onNext: () -> Unit) = AskScreen(
    buttons = { FilledPill(stringResource(R.string.hello_start), onNext) }
) {
    Say(stringResource(R.string.welcome), stringResource(R.string.hello_title))
    Gap(Halia.header)
    Column(Modifier.padding(horizontal = 4.dp), Arrangement.spacedBy(16.dp)) {
        Point(HaliaIcon.QUESTION, stringResource(R.string.hello_pause))
        Point(HaliaIcon.HIDDEN, stringResource(R.string.hello_hide))
        Point(HaliaIcon.CLOCK, stringResource(R.string.hello_time))
    }
    Text(
        stringResource(R.string.hello_friends),
        Modifier.padding(start = 4.dp, end = 4.dp, top = Halia.block),
        Halia.colors.sub
    )
}

@Composable
private fun Point(icon: HaliaIcon, text: String) = Row(
    horizontalArrangement = Arrangement.spacedBy(14.dp)
) {
    Box(Modifier.size(44.dp).background(Halia.colors.surface, CircleShape), Alignment.Center) {
        HaliaIconImage(icon, null, Modifier.size(22.dp))
    }
    Text(text, Modifier.padding(top = 10.dp))
}

@Composable
fun AppsStep(
    picks: List<Pick>,
    onPick: (app: String, isPicked: Boolean) -> Unit,
    onAdd: () -> Unit,
    onNext: () -> Unit
) = AskScreen(buttons = {
    val count = picks.count { it.isPicked }
    CenteredNote(
        if (picks.any { it.isFixed }) {
            stringResource(R.string.pick_fixed)
        } else {
            pluralStringResource(R.plurals.pick_count, count, count)
        }
    )
    FilledPill(stringResource(R.string.welcome_next), onNext)
}) {
    StepTitle(1, stringResource(R.string.pick_title))
    Label(
        stringResource(if (picks.isEmpty()) R.string.pick_not_found else R.string.pick_found),
        Modifier.padding(start = 4.dp, end = 4.dp, top = Halia.small, bottom = Halia.block)
    )
    if (picks.isNotEmpty()) {
        HaliaCard {
            picks.forEachIndexed { i, pick ->
                if (i > 0) CardLine()
                PickRow(pick) { onPick(pick.app.app.packageName, it) }
            }
        }
        Gap(12.dp)
    }
    // As wide as its text, unlike the buttons that lead to the next step
    OutlinedPill(
        stringResource(R.string.pick_other),
        onAdd,
        Modifier.width(IntrinsicSize.Max),
        minHeight = 48.dp,
        icon = HaliaIcon.PLUS
    )
}

@Composable
private fun PickRow(pick: Pick, onPick: (Boolean) -> Unit) = BasicRow(
    pick.app.app.name,
    LocalContext.current.resources.whatHaliaDoes(pick.app),
    Modifier.toggleable(pick.isPicked, !pick.isFixed, Role.Checkbox, onPick),
    leading = { AppIcon(pick.app.app, 40.dp) }
) { CheckLook(pick.isPicked) }

/** @param open the app whose goal is being changed, for images. */
@Composable
fun GoalsStep(
    goals: List<AppGoal>,
    isFirst: Boolean,
    onChange: (AppLook, Int?) -> Unit,
    onFinish: () -> Unit,
    open: String? = null
) = AskScreen(buttons = {
    CenteredNote(stringResource(R.string.first_goal_later))
    FilledPill(stringResource(R.string.first_goal_start), onFinish)
}) {
    var changing by rememberSaveable { mutableStateOf(open) }
    StepTitle(4, stringResource(R.string.first_goal_title))
    Label(
        stringResource(if (isFirst) R.string.first_goal_text else R.string.first_goal_text_known),
        Modifier.padding(start = 4.dp, end = 4.dp, top = Halia.small, bottom = Halia.block)
    )
    val sum = LocalContext.current.resources.duration(goals.sumOf { it.minutes ?: 0 })
    RowsCard(
        note = stringResource(R.string.first_goal_sum, sum),
        rows = goals.map<AppGoal, @Composable () -> Unit> { goal ->
            {
                val app = goal.app.packageName
                OneGoal(goal, isOpen = app == changing, { changing = it }) {
                    onChange(goal.app, it)
                }
            }
        }.toTypedArray()
    )
    Text(
        stringResource(R.string.goal_note),
        Modifier.padding(start = 4.dp, end = 4.dp, top = Halia.block)
    )
}

@Composable
private fun OneGoal(
    goal: AppGoal,
    isOpen: Boolean,
    onOpen: (String?) -> Unit,
    onChange: (Int?) -> Unit
) = Column {
    val app = goal.app.packageName
    GoalRow(
        goal.app,
        goal.average?.let {
            stringResource(
                R.string.first_goal_average,
                LocalContext.current.resources.duration(it)
            )
        },
        goal.minutes,
        Modifier.button(RoundedCornerShape(12.dp), { onOpen(app.takeIf { !isOpen }) })
    )
    if (isOpen) {
        val proposal = goal.average?.let(Goals::proposal) ?: Goals.USUAL
        GoalChoice(goal.minutes, proposal, onChange)
    }
}

@Composable
internal fun StepTitle(step: Int, title: String) =
    Say(stringResource(R.string.welcome_step, step), title)

@Composable
internal fun CenteredNote(text: String) = Text(
    text,
    Modifier.fillMaxWidth(),
    Halia.colors.sub,
    textAlign = TextAlign.Center,
    style = HaliaType.label
)

/** What it is, what for, and what Halia never does with it. */
@Composable
internal fun Disclosure(what: Int, why: Int, never: Int) = Column(
    Modifier.padding(start = 4.dp, end = 4.dp, top = Halia.block),
    Arrangement.spacedBy(12.dp)
) {
    listOf(
        R.string.welcome_what to what,
        R.string.welcome_why to why,
        R.string.welcome_never to never
    ).forEach { (name, text) ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Label(stringResource(name), Modifier.semantics { heading() })
            Text(stringResource(text))
        }
    }
}

/** [steps] to follow in Android's settings, before coming back. */
@Composable
internal fun StepsCard(vararg steps: Int) = HaliaCard(
    Modifier.padding(top = Halia.block),
    PaddingValues(horizontal = 20.dp, vertical = 16.dp)
) {
    Label(
        stringResource(R.string.welcome_in_android),
        Modifier.padding(bottom = 12.dp).semantics { heading() }
    )
    NumberedSteps(steps.map { styledText(it) } + styledText(R.string.welcome_come_back))
}
