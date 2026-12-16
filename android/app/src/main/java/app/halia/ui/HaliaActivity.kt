package app.halia.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import app.halia.FocusStore
import app.halia.PrefsManager
import app.halia.StatsManager
import app.halia.SupervisedApps
import app.halia.data.HaliaData
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * A screen that reads stored data. [onReady] and [onReadyResume] replace onCreate and onResume:
 * they run inside them when the data is in memory, as it is unless this screen started the
 * process, and as soon as it is loaded otherwise.
 */
abstract class HaliaActivity : AppCompatActivity() {

    @Inject lateinit var data: HaliaData

    @Inject lateinit var prefs: PrefsManager

    @Inject lateinit var stats: StatsManager

    @Inject lateinit var supervised: SupervisedApps

    @Inject lateinit var focusStore: FocusStore

    /** How to show each supervised app. */
    val metas: List<AppMeta> get() = AppMeta.all(supervised)

    /** False until [onReady] runs: callbacks that can arrive earlier must check it. */
    protected var isReady = false
        private set

    protected open fun onReady(savedInstanceState: Bundle?) = Unit

    protected open fun onReadyResume() = Unit

    /** Not final only because Hilt puts a class of its own in between: override [onReady]. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The scope runs on Main.immediate: no detour through the queue when nothing has to wait
        lifecycleScope.launch {
            data.awaitLoaded()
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
