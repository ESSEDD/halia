package app.halia

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.lifecycle.lifecycleScope
import app.halia.data.HaliaData
import app.halia.design.HaliaTheme
import app.halia.design.countdown
import app.halia.design.skyColors
import app.halia.domain.pause.PauseRules.Screen
import app.halia.domain.pause.TimeOfDay
import app.halia.main.Tab
import app.halia.pause.GoodNightScreen
import app.halia.pause.PauseActions
import app.halia.pause.PauseRequest
import app.halia.pause.PauseScreen
import app.halia.pause.PauseState
import app.halia.pause.PauseViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * The pause that the service puts on top of an app: on opening it, when its time or its videos run
 * out, during a schedule and where Reels or Shorts would open. It leads back to the app or to the home screen.
 */
@AndroidEntryPoint
class TimePromptActivity : ComponentActivity() {

    @Inject lateinit var data: HaliaData

    private val viewModel: PauseViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The scope runs on Main.immediate: with the data in memory, as it is when the service is
        // running, the pause is there in the first frame
        lifecycleScope.launch {
            data.awaitLoaded()
            if (viewModel.state == null) {
                viewModel.open(request(intent), isNew = savedInstanceState == null)
            }
            setContent { Content() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Otherwise onCreate is still waiting, and will read this one
        if (data.isLoaded) viewModel.open(request(intent), isNew = true)
    }

    private fun request(intent: Intent) = PauseRequest(
        app = intent.getStringExtra(EXTRA_PACKAGE) ?: AppTargets.INSTAGRAM,
        isTimeUp = intent.getBooleanExtra(EXTRA_IS_TIME_UP, false),
        videos = intent.getIntExtra(EXTRA_VIDEO_QUOTA, 0),
        isBlocked = intent.getBooleanExtra(EXTRA_FOCUS_BLOCK, false),
        isHidden = intent.getBooleanExtra(EXTRA_HIDDEN, false)
    )

    @Composable
    private fun Content() {
        val state = viewModel.state ?: return
        val goodNight = viewModel.goodNight
        val time = if (goodNight == null) viewModel.time else TimeOfDay.NIGHT
        val colors = skyColors(time, isDark(data.settings.value.theme))
        LaunchedEffect(colors) { showEdgeToEdge(colors.isInkLight) }
        BackHandler { leave() }
        HaliaTheme(colors) {
            if (goodNight == null) Pause(state) else GoodNightScreen(goodNight, ::leave)
        }
    }

    @Composable
    private fun Pause(state: PauseState) = key(viewModel.startMs) {
        val left = countdown(viewModel.startMs, state.waitSeconds * 1_000L)
        PauseScreen(
            state,
            viewModel.time,
            { left.value },
            PauseActions(
                onGoIn = {
                    viewModel.goIn(it)
                    finishAndRemoveTask()
                },
                onMoreVideos = {
                    viewModel.goOn(it)
                    finishAndRemoveTask()
                },
                onLeave = ::leave,
                onAdjust = { adjust(state) }
            )
        )
    }

    private fun leave() {
        if (!viewModel.leave()) return
        // Out of Reels, not out of the app: it is right behind
        if (viewModel.state?.screen != Screen.HIDDEN) {
            startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        finishAndRemoveTask()
    }

    /** Opens Halia on what explains this pause. */
    private fun adjust(state: PauseState) {
        val halia = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (state.focus != null && state.screen != Screen.HIDDEN) {
            halia.putExtra(MainActivity.EXTRA_TAB, Tab.SETTINGS.ordinal)
        } else {
            halia.putExtra(MainActivity.EXTRA_APP, state.app.packageName)
        }
        startActivity(halia)
        finishAndRemoveTask()
    }

    companion object {
        const val EXTRA_PACKAGE = "extra_package"
        const val EXTRA_IS_TIME_UP = "extra_is_time_up"
        const val EXTRA_FOCUS_BLOCK = "extra_focus_block"
        const val EXTRA_HIDDEN = "extra_hidden"
        const val EXTRA_VIDEO_QUOTA = "extra_video_quota"
    }
}
