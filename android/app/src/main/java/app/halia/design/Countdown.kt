package app.halia.design

import android.animation.ValueAnimator
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import kotlinx.coroutines.delay

/**
 * Milliseconds left of a wait of [totalMs] that started at [startMs], on the clock of
 * `SystemClock.elapsedRealtime`. For who has animations turned off it goes down once a second.
 */
@Composable
fun countdown(startMs: Long, totalMs: Long): State<Long> {
    fun left() = (startMs + totalMs - SystemClock.elapsedRealtime()).coerceIn(0, totalMs)
    val left = remember(startMs, totalMs) { mutableLongStateOf(left()) }
    LaunchedEffect(startMs, totalMs) {
        while (left.longValue > 0) {
            if (ValueAnimator.areAnimatorsEnabled()) {
                withFrameMillis { left.longValue = left() }
            } else {
                delay((left.longValue - 1) % SECOND_MS + 1)
                left.longValue = left()
            }
        }
    }
    return left
}

private const val SECOND_MS = 1_000L
