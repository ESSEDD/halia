package app.halia.design

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun RadioRow(title: String, summary: String?, selected: Boolean, onSelect: () -> Unit) = BasicRow(
    title,
    summary,
    Modifier.selectable(selected, role = Role.RadioButton, onClick = onSelect),
    leading = { RadioLook(selected) }
)

/** One of a few choices that need explaining, each in its own card. */
@Composable
fun RadioCard(title: String, text: String, selected: Boolean, onSelect: () -> Unit) = HaliaCard(
    if (selected) Modifier.border(1.5.dp, Halia.colors.ink, CardShape) else Modifier,
    PaddingValues()
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .padding(16.dp),
        Arrangement.spacedBy(12.dp)
    ) {
        RadioLook(selected)
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(title, style = HaliaType.button)
            Text(text, color = Halia.colors.sub)
        }
    }
}

/** A choice inside a card: its title and one row for each option. */
@Composable
fun RadioGroup(title: String, options: List<@Composable () -> Unit>) =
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
