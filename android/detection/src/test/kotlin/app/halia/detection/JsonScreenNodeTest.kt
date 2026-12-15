package app.halia.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** The fixtures must answer lookups the way Android does, or the sensor tests prove nothing. */
class JsonScreenNodeTest {

    private val root = node(
        """
        {"b":[0,0,100,200],"class":"Root","kids":[
          {"b":[0,0,100,50],"id":"app:id/a","text":"Reels and more","hidden":true},
          {"b":[0,50,100,90],"kids":[{"b":[10,50,40,80],"id":"app:id/a","desc":"REELS","click":true}]}
        ]}
        """
    )

    @Test
    fun `view ids match exactly and at any depth`() {
        assertEquals(2, root.findByViewId("app:id/a").size)
        assertEquals(0, root.findByViewId("a").size)
    }

    @Test
    fun `text matches by containment in text or description, ignoring case`() {
        assertEquals(2, root.findByText("reels").size)
        assertEquals(1, root.findByText("more").size)
    }

    @Test
    fun `properties, parents and bounds are read`() {
        val (first, second) = root.findByViewId("app:id/a")
        assertEquals(listOf(false, false), listOf(first.isVisible, first.isClickable))
        assertEquals(listOf(true, true), listOf(second.isVisible, second.isClickable))
        assertSame(root.children.last(), second.parent)
        assertEquals(30, second.bounds.width)
        assertEquals(30, second.bounds.height)
        assertNull(root.parent)
    }

    @Test
    fun `unlisted nodes are found by lookups but are nobody's children`() {
        val root =
            node("""{"b":[0,0,9,9],"unlisted":[{"b":[0,0,9,9],"id":"app:id/a","text":"hi"}]}""")
        assertEquals(1, root.findByViewId("app:id/a").size)
        assertEquals(1, root.findByText("HI").size)
        assertEquals(0, root.children.count())
    }
}
