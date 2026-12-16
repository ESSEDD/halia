package app.halia.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import app.halia.HaliaApp
import kotlinx.coroutines.launch

/**
 * A screen that reads stored data. [onReady] and [onReadyResume] replace onCreate and onResume:
 * they run inside them when the data is in memory, as it is unless this screen started the
 * process, and as soon as it is loaded otherwise.
 */
abstract class HaliaActivity : AppCompatActivity() {

    /** False until [onReady] runs: callbacks that can arrive earlier must check it. */
    protected var isReady = false
        private set

    protected open fun onReady(savedInstanceState: Bundle?) = Unit

    protected open fun onReadyResume() = Unit

    final override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The scope runs on Main.immediate: no detour through the queue when nothing has to wait
        lifecycleScope.launch {
            HaliaApp.data.awaitLoaded()
            isReady = true
            onReady(savedInstanceState)
            if (lifecycle.currentState == Lifecycle.State.RESUMED) onReadyResume()
        }
    }

    final override fun onResume() {
        super.onResume()
        if (isReady) onReadyResume()
    }
}
