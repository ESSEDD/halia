package app.halia.detection

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TikTokSensorTest {

    private fun source(id: String?) =
        node("""{"b":[0,0,1080,2410]${id?.let { ""","id":"$it"""" }.orEmpty()}}""")

    @Test
    fun `the feed pager is recognised in both TikTok packages`() {
        assertTrue(TikTokSensor.isFeedPager(source("com.zhiliaoapp.musically:id/viewpager")))
        assertTrue(TikTokSensor.isFeedPager(source("com.ss.android.ugc.trill:id/viewpager")))
    }

    @Test
    fun `other scrolling views are not the feed`() {
        assertFalse(TikTokSensor.isFeedPager(source("com.zhiliaoapp.musically:id/viewpager_2")))
        assertFalse(TikTokSensor.isFeedPager(source("com.zhiliaoapp.musically:id/my_viewpager")))
        assertFalse(TikTokSensor.isFeedPager(source("com.zhiliaoapp.musically:id/comment_list")))
    }

    @Test
    fun `a source without id is not the feed`() {
        assertFalse(TikTokSensor.isFeedPager(source(null)))
    }
}
