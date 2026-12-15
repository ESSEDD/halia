package app.halia.detection

/** TikTok: the feed is the app itself, so the only thing to recognise is its pager. */
object TikTokSensor {

    private const val FEED_PAGER_ID = ":id/viewpager"

    /**
     * Is the [source] of a scroll event the feed pager? The horizontal Following / For you pager
     * shares this id; `FeedVideoCounter` tells them apart by the scroll itself.
     */
    fun isFeedPager(source: ScreenNode): Boolean = source.viewId?.endsWith(FEED_PAGER_ID) == true
}
