package app.halia.wait

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.halia.R
import app.halia.design.Announcement
import app.halia.design.AppIcon
import app.halia.design.AskScreen
import app.halia.design.FilledPill
import app.halia.design.Gap
import app.halia.design.Halia
import app.halia.design.Label
import app.halia.design.OutlinedPill
import app.halia.design.Sky
import app.halia.design.Title

const val WAIT_SECONDS = 30

/** Half a minute before making Halia do less. The way back is always there. */
@Composable
fun WaitScreen(lowering: Lowering, onConfirm: () -> Unit, onKeep: () -> Unit) {
    BackHandler(onBack = onKeep)
    val start = rememberSaveable { SystemClock.elapsedRealtime() }
    var now by remember { mutableLongStateOf(start) }
    val totalMs = WAIT_SECONDS * 1_000L
    LaunchedEffect(Unit) {
        while (now - start < totalMs) withFrameMillis { now = SystemClock.elapsedRealtime() }
    }
    WaitContent(lowering, (totalMs - (now - start)).coerceAtLeast(0), onConfirm, onKeep)
}

@Composable
fun WaitContent(lowering: Lowering, leftMs: Long, onConfirm: () -> Unit, onKeep: () -> Unit) {
    val words = LocalContext.current.resources.words(lowering)
    val seconds = ((leftMs + 999) / 1_000).toInt()
    Sky {
        AskScreen(buttons = {
            OutlinedPill(
                if (seconds > 0) stringResource(words.waiting, seconds) else words.ready,
                onConfirm,
                left = leftMs / (WAIT_SECONDS * 1_000f)
            )
            FilledPill(words.keep, onKeep)
        }) {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Row(Modifier, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    lowering.app?.let { AppIcon(it, 32.dp) }
                    Label(words.context)
                }
                Gap(Halia.header)
                Title(words.title)
                Gap(10.dp)
                Text(words.effect)
                Gap(12.dp)
                Text(words.back, color = Halia.colors.sub)
                // The seconds would interrupt all the time: only the end is said
                Announcement(if (seconds == 0) stringResource(R.string.wait_over) else "")
            }
        }
    }
}
