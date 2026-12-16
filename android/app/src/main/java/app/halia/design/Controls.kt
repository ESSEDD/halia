package app.halia.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** The switch alone, for a row that does something else when tapped. 60 x 48 dp. */
@Composable
fun HaliaSwitch(checked: Boolean, label: String, onChange: (Boolean) -> Unit) = Box(
    Modifier
        .size(60.dp, 48.dp)
        .clip(CircleShape)
        .toggleable(checked, role = Role.Switch, onValueChange = onChange)
        .semantics { contentDescription = label },
    Alignment.Center
) { SwitchLook(checked) }

/** On: a filled track with a light knob. Off: only its outline. */
@Composable
internal fun SwitchLook(checked: Boolean) {
    val colors = Halia.colors
    val track = Modifier.size(52.dp, 32.dp)
    Box(
        if (checked) {
            track.background(colors.solid, CircleShape)
        } else {
            track.background(colors.surface, CircleShape).border(2.dp, colors.line, CircleShape)
        },
        Alignment.CenterStart
    ) {
        if (checked) {
            Box(Modifier.offset(24.dp).size(24.dp).background(colors.onSolid, CircleShape))
        } else {
            Box(Modifier.offset(7.dp).size(18.dp).background(colors.line, CircleShape))
        }
    }
}

@Composable
internal fun RadioLook(selected: Boolean) {
    val colors = Halia.colors
    Box(
        Modifier
            .size(24.dp)
            .border(2.dp, if (selected) colors.ink else colors.line, CircleShape),
        Alignment.Center
    ) {
        if (selected) Box(Modifier.size(12.dp).background(colors.ink, CircleShape))
    }
}

@Composable
fun CheckLook(checked: Boolean) {
    val colors = Halia.colors
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier
            .size(28.dp)
            .background(if (checked) colors.ink else colors.surface, shape)
            .border(2.dp, if (checked) colors.ink else colors.line, shape),
        Alignment.Center
    ) {
        if (checked) HaliaIconImage(HaliaIcon.CHECK, null, Modifier.size(28.dp), colors.onSolid)
    }
}

/** [shown] with a button to each side that goes a step down or up within [range]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Stepper(
    value: Int,
    range: IntProgression,
    shown: String,
    less: String,
    more: String,
    modifier: Modifier = Modifier,
    onChange: (Int) -> Unit
) = FlowRow(
    modifier,
    Arrangement.spacedBy(8.dp),
    itemVerticalAlignment = Alignment.CenterVertically
) {
    RoundButton(HaliaIcon.MINUS, less, { onChange(value - range.step) }, value > range.first)
    Text(
        shown,
        Modifier
            .widthIn(min = 72.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        textAlign = TextAlign.Center,
        style = HaliaType.line
    )
    RoundButton(HaliaIcon.PLUS, more, { onChange(value + range.step) }, value < range.last)
}

/** One choice out of a few short ones, side by side; one under another with a large font. */
@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val frame = Modifier
        .fillMaxWidth()
        .border(1.5.dp, Halia.colors.line, RoundedCornerShape(26.dp))
        .padding(4.dp)
        .selectableGroup()
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(frame) {
            options.forEach { (option, name) ->
                Segment(name, option == selected, Modifier.fillMaxWidth()) { onSelect(option) }
            }
        }
    } else {
        Row(frame, Arrangement.spacedBy(4.dp)) {
            options.forEach { (option, name) ->
                Segment(name, option == selected, Modifier.weight(1f)) { onSelect(option) }
            }
        }
    }
}

@Composable
private fun Segment(name: String, isOn: Boolean, modifier: Modifier, onSelect: () -> Unit) {
    val colors = Halia.colors
    Box(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (isOn) colors.solid else colors.surface)
            .selectable(isOn, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp),
        Alignment.Center
    ) { Text(name, color = if (isOn) colors.onSolid else colors.ink, style = HaliaType.button) }
}

/** A text field with its [label] over it. */
@Composable
fun HaliaField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    isLabelShown: Boolean = true,
    style: TextStyle = HaliaType.text,
    keyboard: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    onSubmit: (() -> Unit)? = null
) {
    val colors = Halia.colors
    Column(modifier, Arrangement.spacedBy(Halia.small)) {
        if (isLabelShown) Label(label, Modifier.padding(horizontal = 4.dp).clearAndSetSemantics {})
        BasicTextField(
            value,
            onChange,
            Modifier.fillMaxWidth().testTag("field").semantics { contentDescription = label },
            textStyle = style.copy(color = colors.ink),
            keyboardOptions = keyboard,
            keyboardActions = if (onSubmit == null) {
                KeyboardActions.Default
            } else {
                KeyboardActions { onSubmit() }
            },
            singleLine = true,
            cursorBrush = SolidColor(colors.ink),
            decorationBox = { text ->
                val shape = RoundedCornerShape(18.dp)
                Row(
                    Modifier
                        .heightIn(min = 58.dp)
                        .background(colors.surface, shape)
                        .border(1.5.dp, colors.line, shape)
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f), propagateMinConstraints = true) {
                        if (value.isEmpty()) Text(placeholder, color = colors.sub, style = style)
                        text()
                    }
                }
            }
        )
    }
}

/** What to do, in order, with each step numbered. */
@Composable
fun NumberedSteps(steps: List<AnnotatedString>) =
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        steps.forEachIndexed { i, step ->
            Row(
                Modifier.semantics(mergeDescendants = true) {},
                Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    Modifier.size(28.dp).background(Halia.colors.solid, CircleShape),
                    Alignment.Center
                ) { Text("${i + 1}", color = Halia.colors.onSolid, style = HaliaType.label) }
                Text(step, Modifier.padding(top = 2.dp))
            }
        }
    }

/** Announces [text] to TalkBack when it changes, without showing it. */
@Composable
fun Announcement(text: String) = Box(
    Modifier.size(1.dp).semantics {
        liveRegion = LiveRegionMode.Polite
        contentDescription = text
    }
)
