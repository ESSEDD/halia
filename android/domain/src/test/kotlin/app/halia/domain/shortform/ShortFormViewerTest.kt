package app.halia.domain.shortform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortFormViewerTest {

    private val viewer = ShortFormViewer()
    private val t0 = 10_000_000L

    private fun scan(
        at: Long,
        creator: String? = "@lucia",
        visible: Boolean = true,
        sheet: Boolean = false
    ) = viewer.onScan(visible, sheet, at) { creator }

    // --- Scans -------------------------------------------------------------------------------

    @Test
    fun `the first scan only starts tracking`() {
        var read = false
        assertFalse(viewer.onScan(true, false, t0) { "@x".also { read = true } })
        assertTrue(viewer.isInViewer)
        assertFalse("creator is not read on entry", read)
    }

    @Test
    fun `the creator is read only after the viewer settles for more than 900 ms`() {
        scan(t0)
        var read = false
        assertFalse(viewer.onScan(true, false, t0 + 900) { "@x".also { read = true } })
        assertFalse(read)
        assertFalse(scan(t0 + 901, creator = "@lucia"))
        assertEquals("@lucia", viewer.initialCreator)
    }

    @Test
    fun `the same creator keeps the viewer open`() {
        scan(t0)
        scan(t0 + 1_000, creator = "@lucia")
        assertFalse(scan(t0 + 2_000, creator = "@lucia"))
        assertFalse(scan(t0 + 9_000, creator = "@lucia"))
    }

    @Test
    fun `another creator means the user moved past the sent video`() {
        scan(t0)
        scan(t0 + 1_000, creator = "@lucia")
        assertTrue(scan(t0 + 2_000, creator = "@stranger"))
    }

    @Test
    fun `it keeps reporting until the block is acted on`() {
        scan(t0)
        scan(t0 + 1_000, creator = "@lucia")
        assertTrue(scan(t0 + 2_000, creator = "@stranger"))
        // Exit skipped by the cooldown: still moved past
        assertTrue(scan(t0 + 2_100, creator = "@stranger"))
        viewer.reset()
        assertFalse(viewer.isInViewer)
        assertNull(viewer.initialCreator)
    }

    @Test
    fun `an unknown or blank creator is ignored`() {
        scan(t0)
        assertFalse(scan(t0 + 1_000, creator = null))
        assertFalse(scan(t0 + 1_100, creator = "  "))
        assertNull(viewer.initialCreator)
        assertFalse(scan(t0 + 1_200, creator = "@lucia"))
        assertEquals("@lucia", viewer.initialCreator)
    }

    @Test
    fun `an open sheet pauses creator checks but keeps tracking`() {
        scan(t0)
        scan(t0 + 1_000, creator = "@lucia")
        assertFalse(scan(t0 + 2_000, creator = "@stranger", sheet = true))
        // The sheet hides the viewer for a moment: tracking survives
        assertFalse(scan(t0 + 2_100, visible = false, sheet = true))
        assertTrue(viewer.isInViewer)
        assertEquals("@lucia", viewer.initialCreator)
    }

    @Test
    fun `leaving the viewer without a sheet forgets it`() {
        scan(t0)
        scan(t0 + 1_000, creator = "@lucia")
        assertFalse(scan(t0 + 2_000, visible = false))
        assertFalse(viewer.isInViewer)
        // Coming back starts a new tracking: the first creator seen is the new reference
        scan(t0 + 3_000)
        assertFalse(scan(t0 + 4_000, creator = "@stranger"))
        assertEquals("@stranger", viewer.initialCreator)
    }

    // --- Scrolls -----------------------------------------------------------------------------

    @Test
    fun `scrolls are ignored while the viewer is not on screen`() {
        assertFalse(viewer.onScroll({ false }, t0, fromIndex = 3))
        assertFalse(viewer.isInViewer)
    }

    @Test
    fun `scrolls in the first 650 ms are the opening animation`() {
        scan(t0)
        assertFalse(viewer.onScroll({ true }, t0 + 100, fromIndex = 4))
        assertEquals(4, viewer.initialScrollIndex)
        assertFalse(viewer.onScroll({ true }, t0 + 649, fromIndex = 5))
        assertEquals("the first index is kept", 4, viewer.initialScrollIndex)
        assertTrue(viewer.onScroll({ true }, t0 + 650, fromIndex = 5))
    }

    @Test
    fun `a negative index during the grace is not recorded`() {
        scan(t0)
        viewer.onScroll({ true }, t0 + 100, fromIndex = -1)
        assertEquals(ShortFormViewer.NO_INDEX, viewer.initialScrollIndex)
    }

    @Test
    fun `a viewer found by a scroll is judged right away`() {
        var checked = false
        assertTrue(viewer.onScroll({ true.also { checked = true } }, t0, fromIndex = 2))
        assertTrue(checked)
        assertTrue(viewer.isInViewer)
        assertEquals(ShortFormViewer.NO_INDEX, viewer.initialScrollIndex)
    }

    @Test
    fun `visibility is not re-checked once tracking`() {
        scan(t0)
        assertTrue(viewer.onScroll({ error("not called") }, t0 + 1_000, fromIndex = 0))
    }

    @Test
    fun `any scroll of the viewer's own pager moves on`() {
        assertTrue(
            viewer.isMoveToNextVideo(true, deltaX = 0, deltaY = 0, scrollY = 0, fromIndex = -1)
        )
    }

    @Test
    fun `a vertical scroll over 5 px moves on, jitter does not`() {
        assertFalse(viewer.isMoveToNextVideo(false, 0, deltaY = 5, scrollY = 0, fromIndex = -1))
        assertFalse(viewer.isMoveToNextVideo(false, 0, deltaY = -5, scrollY = 0, fromIndex = -1))
        assertTrue(viewer.isMoveToNextVideo(false, 0, deltaY = 6, scrollY = 0, fromIndex = -1))
        assertTrue(viewer.isMoveToNextVideo(false, 0, deltaY = -6, scrollY = 0, fromIndex = -1))
        assertTrue(viewer.isMoveToNextVideo(false, 0, deltaY = 0, scrollY = 1, fromIndex = -1))
    }

    @Test
    fun `a horizontal-only scroll never moves on, not even on the exact pager`() {
        assertFalse(
            viewer.isMoveToNextVideo(true, deltaX = 30, deltaY = 0, scrollY = 900, fromIndex = 3)
        )
    }

    @Test
    fun `a diagonal scroll is judged like a vertical one`() {
        assertTrue(
            viewer.isMoveToNextVideo(false, deltaX = 30, deltaY = 10, scrollY = 0, fromIndex = -1)
        )
    }

    @Test
    fun `a different index than the first one moves on`() {
        scan(t0)
        viewer.onScroll({ true }, t0 + 100, fromIndex = 4)
        assertFalse(viewer.isMoveToNextVideo(false, 0, 0, 0, fromIndex = 4))
        assertTrue(viewer.isMoveToNextVideo(false, 0, 0, 0, fromIndex = 5))
        assertFalse("unknown index", viewer.isMoveToNextVideo(false, 0, 0, 0, fromIndex = -1))
    }

    @Test
    fun `without a first index, the index never decides`() {
        assertFalse(viewer.isMoveToNextVideo(false, 0, 0, 0, fromIndex = 9))
    }

    @Test
    fun `a scroll by nothing could be the viewer closing, unless the index changes`() {
        assertTrue(viewer.isUnclear(deltaX = 0, deltaY = 0, fromIndex = 3))
        assertFalse(viewer.isUnclear(deltaX = 0, deltaY = 300, fromIndex = 3))
        scan(t0)
        viewer.onScroll({ true }, t0 + 100, fromIndex = 4)
        assertTrue(viewer.isUnclear(deltaX = 0, deltaY = 0, fromIndex = 4))
        assertFalse(viewer.isUnclear(deltaX = 0, deltaY = 0, fromIndex = 5))
    }
}
