package app.halia.pause

import androidx.compose.runtime.Stable

/**
 * The wait before going in.
 *
 * @property leftMs changes on every frame.
 */
@Stable
internal class Wait(
    val seconds: Int,
    val leftMs: () -> Long,
    val canSkip: Boolean,
    val onSkip: () -> Unit
) {
    val secondsLeft: Int get() = ((leftMs() + 999) / 1_000).toInt()
}
