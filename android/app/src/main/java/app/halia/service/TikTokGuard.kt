package app.halia.service

import android.view.accessibility.AccessibilityEvent
import app.halia.AccessibilityScreenNode
import app.halia.AppTargets
import app.halia.Recorder
import app.halia.data.HaliaData
import app.halia.detection.TikTokSensor
import app.halia.domain.history.Block
import app.halia.domain.history.HistoryEvent
import app.halia.domain.quota.FeedVideoCounter
import app.halia.domain.quota.VideoQuota
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

/**
 * TikTok's feed is the app itself, so there is no tab to cover: it counts the videos of the
 * session, or stops the feed altogether in strict mode.
 */
@ServiceScoped
class TikTokGuard @Inject constructor(
    private val data: HaliaData,
    private val protections: Protections,
    private val recorder: Recorder,
    private val screen: ActiveScreen,
    private val gate: SessionGate,
    private val exit: VideoExit
) {

    private val counter = FeedVideoCounter()

    fun onEntered(pkg: String) = counter.onAppEntered(
        sessionActive = data.sessions.isActive(AppTargets.canonicalKey(pkg))
    )

    fun onSessionGranted() = counter.onSessionGranted()

    /**
     * The vertical feed pager reports scrollY in whole pages (one page = one video).
     * Only new, never-seen positions count; going back up or refreshing doesn't.
     * Reads only the pager's id and bounds — never any video content.
     */
    fun onScroll(pkg: String, event: AccessibilityEvent) {
        val strict = protections.of(pkg).blockShortForm
        val quota = VideoQuota.forSession(protections.hasPause(pkg), protections.quota(pkg))
        if (!VideoQuota.isWatching(strict, quota)) return

        val pager = event.source?.let(::AccessibilityScreenNode) ?: return
        if (!TikTokSensor.isFeedPager(pager)) return

        val outcome = counter.onPagerScrolled(
            strictMode = strict,
            quota = quota,
            scrollY = event.scrollY,
            deltaY = event.deltaY,
            pageHeight = pager.bounds.height,
            screenHeight = screen.size.height
        )
        when (outcome) {
            FeedVideoCounter.Outcome.None -> Unit
            FeedVideoCounter.Outcome.BlockFeed ->
                if (exit.leaveFeed(pkg)) counter.onFeedBlocked()

            is FeedVideoCounter.Outcome.QuotaReached -> {
                recorder.record(pkg) { app, at -> HistoryEvent.Blocked(app, at, Block.QUOTA) }
                counter.onQuotaStop()
                gate.onQuotaReached(pkg, outcome.videos)
            }
        }
    }
}
