package app.halia.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import app.halia.TimePromptActivity
import app.halia.domain.shortform.ActionCooldown
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

/** Puts the pause on top of an app. */
@ServiceScoped
class PauseOpener @Inject constructor(
    private val service: AccessibilityService,
    private val overlays: ServiceOverlays
) {

    private val cooldown = ActionCooldown()

    /**
     * Asks Android not to shrink the app under the pause into a floating window, where its video
     * would go on over the pause. The option has no public name; an Android without it ignores it.
     */
    private val noFloatingVideo = Bundle().apply {
        putBoolean("android:activity.disallowEnterPictureInPictureWhileLaunching", true)
    }

    /** Where Reels or Shorts would open. No cooldown: it only follows a tap. */
    fun openHidden(pkg: String) = start(pkg) { putExtra(TimePromptActivity.EXTRA_HIDDEN, true) }

    /** They are on screen already: [leave] takes [pkg] out of them first. Not over another pause. */
    fun openHiddenAfter(pkg: String, leave: () -> Unit) {
        val now = SystemClock.elapsedRealtime()
        if (!cooldown.tryAcquire(now, ActionCooldown.PROMPT_MS)) return
        leave()
        openHidden(pkg)
    }

    fun open(pkg: String, videoQuota: Int = 0, focusBlock: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!cooldown.tryAcquire(now, ActionCooldown.PROMPT_MS)) return
        start(pkg) {
            putExtra(TimePromptActivity.EXTRA_VIDEO_QUOTA, videoQuota)
            putExtra(TimePromptActivity.EXTRA_FOCUS_BLOCK, focusBlock)
        }
    }

    private fun start(pkg: String, why: Intent.() -> Unit) {
        overlays.hideAll()
        val intent = Intent(service, TimePromptActivity::class.java)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            .putExtra(TimePromptActivity.EXTRA_PACKAGE, pkg)
            .apply(why)
        // The system can restrict the launch for a moment: nothing to do about it
        runCatching { service.startActivity(intent, noFloatingVideo) }
    }
}
