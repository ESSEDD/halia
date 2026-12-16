package app.halia.service

import android.accessibilityservice.AccessibilityService
import app.halia.AppTargets
import app.halia.Days
import app.halia.R
import app.halia.SupervisedApps
import app.halia.data.HaliaData
import app.halia.design.HaliaIcon
import app.halia.domain.usage.Goals
import app.halia.words.duration
import javax.inject.Inject

/** Says, once and without stopping anything, that an app has reached its goal of the day. */
class GoalNotice @Inject constructor(
    private val service: AccessibilityService,
    private val data: HaliaData,
    private val days: Days,
    private val supervised: SupervisedApps,
    private val overlays: ServiceOverlays
) {

    /** The last [seconds] in [pkg] have just been recorded, and it is still on screen. */
    fun onUsed(pkg: String, seconds: Int) {
        val app = AppTargets.canonicalKey(pkg)
        val goal = data.settings.value.app(app).goalMinutes ?: return
        val used = days.today().apps[app]?.usageSeconds ?: return
        if (!Goals.isReachedNow(used, seconds, goal)) return
        val res = service.resources
        overlays.hint.show(
            res.getString(R.string.goal_reached, supervised.displayName(app), res.duration(goal)),
            HaliaIcon.CLOCK,
            SHOWN_MS
        )
    }

    private companion object {
        const val SHOWN_MS = 5_000L
    }
}
