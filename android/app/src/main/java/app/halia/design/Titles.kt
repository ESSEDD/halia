package app.halia.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.halia.R

/** The name of the screen and, at the other end, a detail. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScreenHeader(title: String, detail: String? = null) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.Bottom
    ) {
        Title(title)
        if (detail != null) {
            Text(
                detail,
                Modifier.padding(bottom = 4.dp),
                Halia.colors.sub,
                style = HaliaType.label
            )
        }
    }
}

/** For the screens inside a tab. */
@Composable
fun BackHeader(title: String, onBack: () -> Unit, icon: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth(),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(48.dp)
                .button(CircleShape, onBack)
                .padding(2.dp)
                .background(Halia.colors.surface, CircleShape),
            Alignment.Center
        ) {
            HaliaIconImage(HaliaIcon.BACK, stringResource(R.string.back), Modifier.size(22.dp))
        }
        icon?.invoke()
        Title(title, Modifier.weight(1f))
    }
}

@Composable
fun Title(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, Halia.colors.ink, style = HaliaType.title)

/** Context over a title, or a note. */
@Composable
fun Label(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, Halia.colors.sub, style = HaliaType.label)

/** Plain text on the sky: a line of context and what Halia says. */
@Composable
fun Say(context: String?, title: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 4.dp),
        Arrangement.spacedBy(Halia.small)
    ) {
        if (context != null) Label(context)
        Title(title)
    }
}
