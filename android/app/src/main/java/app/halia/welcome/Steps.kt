package app.halia.welcome

import android.text.Spanned
import android.text.style.StyleSpan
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.apps.whatHaliaDoes
import app.halia.design.AppIcon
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
import app.halia.design.Say
import app.halia.settings.GoalStepper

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

@Composable
fun GoalStep(minutes: Int, onChange: (Int) -> Unit, onFinish: () -> Unit) = AskScreen(buttons = {
    CenteredNote(stringResource(R.string.first_goal_later))
    FilledPill(stringResource(R.string.first_goal_start), onFinish)
}) {
    StepTitle(4, stringResource(R.string.first_goal_title))
    Label(
        stringResource(R.string.goal_text),
        Modifier.padding(start = 4.dp, end = 4.dp, top = Halia.small, bottom = Halia.block)
    )
    HaliaCard {
        Column(Modifier.padding(vertical = 16.dp).align(Alignment.CenterHorizontally)) {
            GoalStepper(minutes, onChange)
        }
    }
    Text(
        stringResource(R.string.goal_note),
        Modifier.padding(start = 4.dp, end = 4.dp, top = Halia.block)
    )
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

/** A text of the resources with its parts in bold. */
@Composable
internal fun styledText(id: Int): AnnotatedString = buildAnnotatedString {
    val text = LocalContext.current.resources.getText(id)
    append(text.toString())
    if (text is Spanned) {
        text.getSpans(0, text.length, StyleSpan::class.java).forEach {
            addStyle(
                SpanStyle(fontWeight = FontWeight.Bold),
                text.getSpanStart(it),
                text.getSpanEnd(it)
            )
        }
    }
}
