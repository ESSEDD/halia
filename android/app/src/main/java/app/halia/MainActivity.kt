package app.halia

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.halia.data.HaliaData
import app.halia.data.settings.Theme
import app.halia.design.HaliaTheme
import app.halia.design.appColors
import app.halia.main.MainScreen
import app.halia.main.MainViewModel
import app.halia.main.Requested
import app.halia.main.Tab
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var data: HaliaData

    @Inject lateinit var nightSummary: NightSummary

    @Inject lateinit var weeklySummary: WeeklySummary

    @Inject lateinit var guard: HaliaGuard

    @Inject lateinit var widget: WidgetUpdater

    private val viewModel: MainViewModel by viewModels()

    private var requested by mutableStateOf<Requested?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) readRequest(intent)
        setContent {
            // Nothing can be drawn before: not even whether it is in light or in dark
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val loaded = settings ?: return@setContent
            val dark = isDark(loaded.theme)
            LaunchedEffect(dark) { showEdgeToEdge(dark) }
            if (loaded.onboardingDone) {
                HaliaTheme(appColors(dark)) {
                    MainScreen(viewModel, requested) { requested = null }
                }
            } else {
                LaunchedEffect(Unit) {
                    startActivity(Intent(this@MainActivity, OnboardingActivity::class.java))
                    finish()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readRequest(intent)
    }

    private fun readRequest(intent: Intent) {
        val app = intent.getStringExtra(EXTRA_APP)
        val tab = Tab.entries.getOrNull(intent.getIntExtra(EXTRA_TAB, -1))
        requested = if (app != null) Requested(Tab.APPS, app) else tab?.let { Requested(it) }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            data.awaitLoaded()
            nightSummary.schedule()
            weeklySummary.schedule()
            guard.schedule()
            guard.check()
            widget.updateAll()
        }
    }

    companion object {
        /** The position of a [Tab]. */
        const val EXTRA_TAB = "extra_tab"

        /** The package name of an app, to open its screen. */
        const val EXTRA_APP = "extra_app"
    }
}

@Composable
fun isDark(theme: Theme): Boolean = when (theme) {
    Theme.SYSTEM -> isSystemInDarkTheme()
    Theme.LIGHT -> false
    Theme.DARK -> true
}

/** The sky reaches the edges, with the clock and the battery in an ink that is seen on it. */
fun ComponentActivity.showEdgeToEdge(dark: Boolean) {
    val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
    enableEdgeToEdge(style, style)
}
