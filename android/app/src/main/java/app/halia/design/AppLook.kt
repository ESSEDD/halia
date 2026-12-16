package app.halia.design

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import app.halia.AppTargets
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * How an app is shown: its name and, in the charts only, the colour people already know it by.
 * Colours are in the order of the apps, so that two neighbours can be told apart.
 */
@Immutable
data class AppLook(val packageName: String, val name: String, val light: Color, val dark: Color) {

    val color: Color
        @Composable get() = if (Halia.colors.isInkLight) dark else light

    /** Its icon on the pause. */
    val outline: HaliaIcon
        get() = when (packageName) {
            AppTargets.INSTAGRAM -> HaliaIcon.CAMERA
            AppTargets.YOUTUBE -> HaliaIcon.PLAYER
            AppTargets.TIKTOK_GLOBAL -> HaliaIcon.NOTE
            AppTargets.FACEBOOK -> HaliaIcon.LETTER_F
            else -> HaliaIcon.APPS
        }

    companion object {
        private val KNOWN = mapOf(
            AppTargets.INSTAGRAM to (0xFFEE8320 to 0xFFF59A3C),
            AppTargets.YOUTUBE to (0xFFE0261B to 0xFFF04A3E),
            AppTargets.TIKTOK_GLOBAL to (0xFF1E2433 to 0xFFD9DCE3),
            AppTargets.FACEBOOK to (0xFF1877F2 to 0xFF4A95F5),
            AppTargets.X to (0xFF6B7A94 to 0xFF8FA0BC),
            AppTargets.REDDIT to (0xFF9C4A1A to 0xFFC97B4A),
            "com.android.chrome" to (0xFF1E8E3E to 0xFF3DAA5C)
        )

        /** For the apps the user adds: one after another, none of them a colour above. */
        private val OTHERS = listOf(
            0xFF0B7C86 to 0xFF4DB9C2,
            0xFFA8447F to 0xFFDB86B7,
            0xFF7A6A1E to 0xFFC2AE55
        )

        /** @param position among the apps that the user added. */
        fun of(packageName: String, name: String, position: Int = 0): AppLook {
            val (light, dark) = KNOWN[packageName] ?: OTHERS[position % OTHERS.size]
            return AppLook(packageName, name, Color(light), Color(dark))
        }
    }
}

/** The real icon of the app, as installed; its initial while it is read or when it is not there. */
@Composable
fun AppIcon(app: AppLook, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    val key = app.packageName to pixels
    val icon by produceState(AppIcons.cache[key], key) {
        if (value == null) value = AppIcons.load(context, key)
    }
    val shape = RoundedCornerShape(size / 4)
    when (val bitmap = icon) {
        null -> Box(modifier.size(size).background(app.color, shape), Alignment.Center) {
            val letter = with(LocalDensity.current) { (size * 0.55f).toSp() }
            Text(
                app.name.take(1).uppercase(),
                color = Halia.colors.surface,
                style = HaliaType.button.copy(fontSize = letter, lineHeight = 1.sp)
            )
        }

        else -> Image(bitmap, null, modifier.size(size))
    }
}

private object AppIcons {
    val cache = ConcurrentHashMap<Pair<String, Int>, ImageBitmap>()

    suspend fun load(context: Context, key: Pair<String, Int>): ImageBitmap? =
        withContext(Dispatchers.IO) {
            val (app, size) = key
            runCatching {
                context.packageManager.getApplicationIcon(AppTargets.installed(context, app))
            }.getOrNull()?.toBitmap(size, size)?.asImageBitmap()?.also { cache[key] = it }
        }
}
