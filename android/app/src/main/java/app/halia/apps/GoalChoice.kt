package app.halia.apps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.design.AppIcon
import app.halia.design.AppLook
import app.halia.design.BasicRow
import app.halia.design.Halia
import app.halia.design.HaliaIcon
import app.halia.design.HaliaIconImage
import app.halia.design.HaliaType
import app.halia.design.RadioGroup
import app.halia.design.RadioRow
import app.halia.design.Stepper
import app.halia.domain.usage.Goals
import app.halia.words.duration
import app.halia.words.goal
import app.halia.words.goalADay

/**
 * With a goal, and which, or without one.
 *
 * @param proposal the one to start from.
 */
@Composable
fun GoalChoice(minutes: Int?, proposal: Int, onChange: (Int?) -> Unit) = RadioGroup(
    stringResource(R.string.goal),
    listOf(
        {
            RadioRow(
                stringResource(R.string.with_goal),
                stringResource(R.string.with_goal_text),
                minutes != null
            ) { if (minutes == null) onChange(proposal) }
            if (minutes != null) {
                Stepper(
                    minutes,
                    Goals.MINUTES,
                    LocalContext.current.resources.duration(minutes),
                    stringResource(R.string.goal_less),
                    stringResource(R.string.goal_more),
                    Modifier.padding(start = 36.dp, bottom = 12.dp)
                ) { onChange(it.coerceIn(Goals.MINUTES.first, Goals.MINUTES.last)) }
            }
        },
        {
            RadioRow(
                stringResource(R.string.no_goal),
                stringResource(R.string.no_goal_text),
                minutes == null
            ) { if (minutes != null) onChange(null) }
        }
    )
)

/** An app and its goal, which is changed by touching it. With a large font it goes underneath. */
@Composable
fun GoalRow(app: AppLook, text: String?, minutes: Int?, modifier: Modifier) {
    val res = LocalContext.current.resources
    val isTight = LocalDensity.current.fontScale > 1.3f
    BasicRow(
        app.name,
        if (isTight) listOfNotNull(text, res.goalADay(minutes)).joinToString("\n") else text,
        modifier,
        leading = { AppIcon(app, 40.dp) }
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isTight) Text(res.goal(minutes), style = HaliaType.button)
            HaliaIconImage(HaliaIcon.FORWARD, null, Modifier.size(22.dp), Halia.colors.sub)
        }
    }
}
