package app.halia.design

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
