package app.halia.design

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TabBar(
    tabs: List<Pair<HaliaIcon, String>>,
    selected: Int,
    bottom: Dp,
    onSelect: (Int) -> Unit
) = Row(
    Modifier
        .fillMaxWidth()
        .background(Halia.colors.sheet)
        .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottom)
        .selectableGroup()
) {
    tabs.forEachIndexed { i, (icon, name) ->
        Tab(icon, name, i == selected, Modifier.weight(1f)) { onSelect(i) }
    }
}

@Composable
private fun Tab(
    icon: HaliaIcon,
    name: String,
    isSelected: Boolean,
    modifier: Modifier,
    onSelect: () -> Unit
) {
    val colors = Halia.colors
    val ink = if (isSelected) colors.ink else colors.sub
    Column(
        modifier
            .selectable(
                isSelected,
                remember { MutableInteractionSource() },
                ripple(bounded = false, radius = 40.dp),
                role = Role.Tab,
                onClick = onSelect
            )
            .heightIn(min = 48.dp)
            .padding(vertical = 6.dp),
        Arrangement.spacedBy(4.dp),
        Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(56.dp, 30.dp)
                .clip(CircleShape)
                .background(if (isSelected) colors.chip else Color.Transparent),
            Alignment.Center
        ) { HaliaIconImage(icon, null, Modifier.size(22.dp), ink) }
        // Four names have to fit side by side: with a large font they grow as far as they can
        BasicText(
            name,
            style = HaliaType.label.copy(color = ink),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(9.sp, HaliaType.label.fontSize, 0.5.sp)
        )
    }
}
