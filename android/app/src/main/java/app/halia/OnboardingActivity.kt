package app.halia

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.halia.design.HaliaTheme
import app.halia.design.appColors
import app.halia.welcome.Welcome
import app.halia.welcome.WelcomeViewModel
import dagger.hilt.android.AndroidEntryPoint

/** The welcome: the first time, and again from the settings. */
@AndroidEntryPoint
class OnboardingActivity : ComponentActivity() {

    private val viewModel: WelcomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val dark = state?.let { isDark(it.theme) } ?: isSystemInDarkTheme()
            LaunchedEffect(dark) { showEdgeToEdge(dark) }
            HaliaTheme(appColors(dark)) { Welcome(state, viewModel, ::finishWelcome) }
        }
    }

    private fun finishWelcome() {
        viewModel.finish()
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        )
        finish()
    }
}
