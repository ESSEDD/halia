package app.halia.detection

/** A rectangle on screen, in pixels (pure Kotlin stand-in for Android's `Rect`). */
data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}
