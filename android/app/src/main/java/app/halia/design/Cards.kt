package app.halia.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private val CardShape = RoundedCornerShape(26.dp)

/** A white card: a soft shadow in light, none in dark. */
@Composable
fun HaliaCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = Halia.colors
    val shadow = if (colors.isDark) 0.dp else 6.dp
    val tint = colors.ink.copy(alpha = 0.2f)
    Column(
        modifier
            .fillMaxWidth()
            .shadow(shadow, CardShape, ambientColor = tint, spotColor = tint)
            .background(colors.surface, CardShape)
            .padding(padding),
        content = content
    )
}

/** A card of rows with a line between them, and maybe a note at the end. */
@Composable
fun RowsCard(
    modifier: Modifier = Modifier,
    note: String? = null,
    vararg rows: (@Composable () -> Unit)?
) = HaliaCard(modifier) {
    rows.filterNotNull().forEachIndexed { i, row ->
        if (i > 0) CardLine()
        row()
    }
    if (note != null) Label(note, Modifier.padding(top = 4.dp, bottom = 14.dp))
}

@Composable
fun CardLine() = Box(Modifier.fillMaxWidth().height(1.dp).background(Halia.colors.track))

/** The name of a group, over its card. */
@Composable
fun GroupTitle(text: String, modifier: Modifier = Modifier) = Label(
    text,
    modifier
        .padding(start = 4.dp, end = 4.dp, top = Halia.block, bottom = Halia.small)
        .semantics { heading() }
)

/** A title and a summary between whatever leads and follows them. At least 64 dp tall. */
@Composable
fun BasicRow(
    title: String,
    summary: String?,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) = Row(
    modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 10.dp),
    Arrangement.spacedBy(12.dp),
    Alignment.CenterVertically
) {
    leading?.invoke()
    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
        Text(title, style = HaliaType.button)
        if (summary != null) Label(summary)
    }
    trailing?.invoke()
}

/** Opens another screen. */
@Composable
fun LinkRow(
    title: String,
    summary: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) = BasicRow(title, summary, Modifier.button(RoundedCornerShape(12.dp), onClick), leading) {
    HaliaIconImage(HaliaIcon.FORWARD, null, Modifier.size(22.dp), Halia.colors.sub)
}

@Composable
fun SwitchRow(title: String, summary: String?, checked: Boolean, onChange: (Boolean) -> Unit) =
    BasicRow(
        title,
        summary,
        Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange)
    ) { SwitchLook(checked) }

@Composable
fun RadioRow(title: String, summary: String?, selected: Boolean, onSelect: () -> Unit) = BasicRow(
    title,
    summary,
    Modifier.selectable(selected, role = Role.RadioButton, onClick = onSelect),
    leading = { RadioLook(selected) }
)

/** A choice inside a card: its title and one row for each option. */
@Composable
fun RadioGroup(title: String, vararg options: @Composable () -> Unit) =
    Column(Modifier.selectableGroup()) {
        Text(
            title,
            Modifier.padding(top = 14.dp, bottom = 2.dp).semantics { heading() },
            style = HaliaType.button
        )
        options.forEachIndexed { i, option ->
            if (i > 0) CardLine()
            option()
        }
    }

/** Whether something is in order: never in green or red. */
@Composable
fun StatusRow(title: String, summary: String, isDone: Boolean, onClick: (() -> Unit)? = null) {
    val modifier =
        if (onClick == null) Modifier else Modifier.button(RoundedCornerShape(12.dp), onClick)
    BasicRow(
        title,
        summary,
        modifier,
        leading = {
            HaliaIconImage(
                if (isDone) HaliaIcon.DONE else HaliaIcon.PENDING,
                null,
                Modifier.size(22.dp),
                if (isDone) Halia.colors.ink else Halia.colors.sub
            )
        }
    )
}
