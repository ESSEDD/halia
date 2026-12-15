package app.halia.detection

/** A rectangle on screen, in pixels (pure Kotlin stand-in for Android's `Rect`). */
data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val centerX: Int get() = (left + right) shr 1
    val centerY: Int get() = (top + bottom) shr 1

    operator fun contains(other: Bounds): Boolean = left <= other.left &&
        top <= other.top &&
        right >= other.right &&
        bottom >= other.bottom

    fun union(other: Bounds): Bounds = Bounds(
        minOf(left, other.left),
        minOf(top, other.top),
        maxOf(right, other.right),
        maxOf(bottom, other.bottom)
    )
}

/** The device's screen: size in pixels and pixels per dp. */
data class ScreenSize(val width: Int, val height: Int, val density: Float)
