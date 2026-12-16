package app.halia.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/** A card with something to look at under its title. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DataCard(title: String, detail: AnnotatedString, content: @Composable ColumnScope.() -> Unit) =
    HaliaCard(
        Modifier.padding(top = 12.dp),
        PaddingValues(horizontal = 20.dp, vertical = 14.dp)
    ) {
        FlowRow(
            Modifier.fillMaxWidth().padding(bottom = 10.dp),
            Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.Bottom
        ) {
            Text(title, Modifier.semantics { heading() }, style = HaliaType.button)
            if (detail.isNotEmpty()) Text(detail, color = Halia.colors.sub, style = HaliaType.label)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }

/** An app in the legend of a chart. */
@Immutable
data class Legend(
    val app: AppLook,
    val value: String,
    /** Quieter, before [value]. */
    val before: String? = null,
    /** What TalkBack says, when reading the row is not enough. */
    val spoken: String? = null
)

@Composable
fun LegendRows(rows: List<Legend>) = Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
    rows.forEach { LegendRow(it) }
}

@Composable
private fun LegendRow(row: Legend) {
    val sub = Halia.colors.sub
    val amounts = buildAnnotatedString {
        if (row.before != null) withStyle(SpanStyle(sub)) { append("${row.before} ") }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(row.value) }
    }
    val isTight = row.before != null && LocalDensity.current.fontScale > 1.3f
    Row(
        if (row.spoken == null) {
            Modifier.semantics(mergeDescendants = true) {}
        } else {
            Modifier.clearAndSetSemantics { contentDescription = row.spoken }
        },
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically
    ) {
        AppIcon(row.app, 22.dp)
        Column(Modifier.weight(1f)) {
            Text(row.app.name)
            if (isTight) Text(amounts)
        }
        if (!isTight) Text(amounts)
    }
}
