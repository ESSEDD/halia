package app.halia.detection

import kotlin.math.abs

/**
 * Finds YouTube's Shorts shelf by its shape, since it exposes no text: a full-width header
 * followed by half-width portrait tiles (regular videos are full-width landscape cards). Reads
 * bounds and visibility only, never titles or thumbnails. Rules as in v1.
 */
internal class ShortsShelfFinder(private val screen: ScreenSize) {

    private val tileWidth = (screen.width * 0.38f).toInt()..(screen.width * 0.62f).toInt()

    private class Tiles {
        /** Half-width portrait tiles: Shorts. */
        val portrait = mutableListOf<Bounds>()

        /** Other half-width tiles: perhaps Shorts cut by the edge of the screen. */
        val partial = mutableListOf<Bounds>()
        val headers = mutableListOf<Bounds>()
    }

    /** The shelf inside [feed] (tiles and header), not clamped to the app's bars. */
    fun find(feed: ScreenNode): Bounds? {
        val tiles = collectTiles(feed)
        addCutRows(tiles)
        if (tiles.portrait.isEmpty()) return null
        val shelf = growWithPartials(tiles.portrait.reduce(Bounds::union), tiles.partial)
        // A single portrait tile is not a shelf
        if (tiles.portrait.size < 2 && shelf.width < screen.width * 0.9f) return null
        val header = tiles.headers.filter { abs(it.bottom - shelf.top) <= HEADER_GAP }
            .minByOrNull { it.top }
        return if (header != null) shelf.copy(top = header.top) else shelf
    }

    /** Breadth-first and bounded: at most [MAX_NODES] nodes, [MAX_DEPTH] levels deep. */
    private fun collectTiles(feed: ScreenNode): Tiles {
        val tiles = Tiles()
        val queue = ArrayDeque(listOf(feed to 0))
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val (node, depth) = queue.removeFirst()
            visited++
            val isTile = node !== feed && node.isVisible && classify(node.bounds, tiles)
            // No need to look inside a tile
            if (!isTile && depth < MAX_DEPTH) node.children.forEach { queue.add(it to depth + 1) }
        }
        return tiles
    }

    /** Files [b] as a tile or a header; true when it is a tile. */
    private fun classify(b: Bounds, tiles: Tiles): Boolean {
        if (b.width in tileWidth && b.height > 60) {
            if (b.height > b.width * 1.25f) tiles.portrait.add(b) else tiles.partial.add(b)
            return true
        }
        if (b.width > screen.width * 0.9f && b.height in 1..(screen.height / 10)) {
            tiles.headers.add(b)
        }
        return false
    }

    /**
     * Two half-width tiles side by side are a Shorts row even when cut by a screen edge:
     * regular YouTube videos are always full width.
     */
    private fun addCutRows(tiles: Tiles) {
        val partial = tiles.partial
        partial.forEachIndexed { i, a ->
            partial.drop(i + 1).filter { b -> isSameRow(a, b) }.forEach { b ->
                tiles.portrait.add(a)
                tiles.portrait.add(b)
            }
        }
        partial.removeAll(tiles.portrait.toSet())
    }

    private fun isSameRow(a: Bounds, b: Bounds) = abs(a.top - b.top) <= ROW_TOLERANCE &&
        abs(a.bottom - b.bottom) <= ROW_TOLERANCE &&
        abs(a.left - b.left) > screen.width * 0.4f

    /** Adds the partial tiles stacked directly above or below the shelf, until none is left. */
    private fun growWithPartials(start: Bounds, partial: MutableList<Bounds>): Bounds {
        var shelf = start
        do {
            val grew = partial.removeAll { tile ->
                val touches = abs(tile.bottom - shelf.top) <= STACK_GAP ||
                    abs(tile.top - shelf.bottom) <= STACK_GAP
                if (touches) shelf = shelf.union(tile)
                touches
            }
        } while (grew)
        return shelf
    }

    private companion object {
        const val MAX_NODES = 500
        const val MAX_DEPTH = 9

        // Tolerances in pixels
        const val ROW_TOLERANCE = 8
        const val HEADER_GAP = 16
        const val STACK_GAP = 24
    }
}
