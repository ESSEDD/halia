package app.halia.settings

import android.content.Context
import androidx.compose.runtime.Immutable
import app.halia.Perms

@Immutable
data class Permissions(
    val accessibility: Boolean,
    val overlay: Boolean,
    val battery: Boolean,
    val notifications: Boolean
) {
    companion object {
        fun read(context: Context) = Permissions(
            Perms.isAccessibilityEnabled(context),
            Perms.canDrawOverlays(context),
            Perms.isBatteryUnrestricted(context),
            Perms.notificationsGranted(context)
        )
    }
}
