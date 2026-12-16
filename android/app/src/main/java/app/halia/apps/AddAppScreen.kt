package app.halia.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.data.settings.CustomApp
import app.halia.design.AppIcon
import app.halia.design.AppLook
import app.halia.design.BackHeader
import app.halia.design.BasicRow
import app.halia.design.CardLine
import app.halia.design.Gap
import app.halia.design.Halia
import app.halia.design.HaliaField
import app.halia.design.button
import app.halia.design.topPadding

/** The apps of the phone, to choose one. */
@Composable
fun AddAppScreen(apps: List<CustomApp>, onAdd: (CustomApp) -> Unit, onBack: () -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    val found = apps.filter { it.label.contains(search.trim(), ignoreCase = true) }
    LazyColumn(
        Modifier.fillMaxSize().imePadding(),
        contentPadding = PaddingValues(
            start = Halia.screen,
            end = Halia.screen,
            top = topPadding(),
            bottom = Halia.block
        )
    ) {
        item {
            BackHeader(stringResource(R.string.add_title), onBack)
            Text(
                stringResource(R.string.add_text),
                Modifier.padding(horizontal = 4.dp, vertical = 16.dp),
                Halia.colors.sub
            )
            HaliaField(stringResource(R.string.add_search), search, { search = it })
            Gap(Halia.block)
        }
        if (found.isEmpty()) {
            item { Text(stringResource(R.string.add_none), Modifier.padding(horizontal = 4.dp)) }
        }
        itemsIndexed(found, key = { _, app -> app.packageName }) { i, app ->
            Candidate(app, isFirst = i == 0, isLast = i == found.lastIndex) { onAdd(app) }
        }
    }
}

/** Together, the rows look like a card. */
@Composable
private fun Candidate(app: CustomApp, isFirst: Boolean, isLast: Boolean, onAdd: () -> Unit) {
    val top = if (isFirst) 26.dp else 0.dp
    val bottom = if (isLast) 26.dp else 0.dp
    val shape = RoundedCornerShape(top, top, bottom, bottom)
    BasicRow(
        app.label,
        null,
        Modifier
            .button(shape, onAdd)
            .background(Halia.colors.surface)
            .padding(horizontal = 20.dp),
        leading = { AppIcon(AppLook.of(app.packageName, app.label), 40.dp) }
    )
    if (!isLast) CardLine()
}
