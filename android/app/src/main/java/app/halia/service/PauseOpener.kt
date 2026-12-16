package app.halia.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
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

    fun open(pkg: String, isTimeUp: Boolean, videoQuota: Int = 0, focusBlock: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!cooldown.tryAcquire(now, ActionCooldown.PROMPT_MS)) return

        overlays.hideAll()
        val intent = Intent(service, TimePromptActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            putExtra(TimePromptActivity.EXTRA_PACKAGE, pkg)
            putExtra(TimePromptActivity.EXTRA_IS_TIME_UP, isTimeUp)
            putExtra(TimePromptActivity.EXTRA_VIDEO_QUOTA, videoQuota)
            putExtra(TimePromptActivity.EXTRA_FOCUS_BLOCK, focusBlock)
        }
        // The system can restrict the launch for a moment: nothing to do about it
        runCatching { service.startActivity(intent) }
    }
}
