package app.halia.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp

/** From the top of the screen to the first line: 48 dp, or more under a tall status bar. */
@Composable
fun topPadding(): Dp =
    (WindowInsets.systemBars.asPaddingValues().calculateTopPadding() + 12.dp).coerceAtLeast(48.dp)

/** From the last button to the bottom of the screen. */
@Composable
fun bottomPadding(): Dp =
    (WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 8.dp)
        .coerceAtLeast(32.dp)

/** The sky, edge to edge. */
@Composable
fun Sky(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxSize().background(Halia.colors.skyBrush)) { content() }
}

/** A screen of one column that scrolls when it does not fit. */
@Composable
fun ScrollingScreen(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = topPadding(), bottom = Halia.block)
            .padding(horizontal = Halia.screen),
        content = content
    )
}

/**
 * What is said at the top and the [buttons] at the bottom, always in the same place. When it does
 * not all fit, because of the size of the text or of the keyboard, the top scrolls.
 */
@Composable
fun AskScreen(
    buttons: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    bottom: Dp = bottomPadding(),
    content: @Composable ColumnScope.() -> Unit
) {
    AskLayout(
        modifier = modifier
            .fillMaxSize()
            .padding(top = topPadding(), bottom = bottom)
            .padding(horizontal = Halia.screen),
        top = {
            Column(Modifier.verticalScroll(rememberScrollState()).testTag("ask"), content = content)
        },
        buttons = {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(top = Halia.block),
                Arrangement.spacedBy(Halia.buttons),
                content = buttons
            )
        }
    )
}

/** The buttons take what they need, but always leave a part of the height for the top. */
@Composable
private fun AskLayout(
    top: @Composable () -> Unit,
    buttons: @Composable () -> Unit,
    modifier: Modifier
) = Layout(listOf(top, buttons), modifier) { (topMeasurable, buttonsMeasurable), constraints ->
    val loose = constraints.copy(minHeight = 0)
    val wantedByTop = topMeasurable.single().minIntrinsicHeight(constraints.maxWidth)
    val keptForTop = minOf(wantedByTop, constraints.maxHeight / 3)
    val below = buttonsMeasurable.single().measure(
        loose.copy(maxHeight = constraints.maxHeight - keptForTop)
    )
    val above = topMeasurable.single().measure(
        loose.copy(maxHeight = constraints.maxHeight - below.height)
    )
    layout(constraints.maxWidth, constraints.maxHeight) {
        above.place(0, 0)
        below.place(0, constraints.maxHeight - below.height)
    }
}

@Composable
fun Gap(size: Dp) = Spacer(Modifier.size(size))
