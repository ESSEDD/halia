package app.halia

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.view.accessibility.AccessibilityEvent
import app.halia.data.HaliaData
import app.halia.service.Supervision
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The door to Android: its lifecycle and its events go to [Supervision], which does the work.
 *
 * The name comes from the app's former one and has to stay. Android stores the services the user
 * turned on by class name: with another one, Halia would be off after the update until the user
 * went to the accessibility settings again.
 */
@AndroidEntryPoint
class AntiScrollAccessibilityService : AccessibilityService() {

    @Inject lateinit var data: HaliaData

    @Inject lateinit var signals: ServiceSignals

    @Inject lateinit var guard: HaliaGuard

    @Inject lateinit var nightSummary: NightSummary

    @Inject lateinit var widget: WidgetUpdater

    @Inject lateinit var loadedSupervision: Lazy<Supervision>

    /** Null until the stored data is in memory: nothing can be decided before. */
    private var supervision: Supervision? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            supervision?.onScreenOff()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Events are ignored until the data is there, and start() picks up whatever app is open
        // by that time
        scope.launch(Dispatchers.Main.immediate) {
            data.awaitLoaded()
            start()
        }
    }

    private fun start() {
        data.settings.update { it.copy(stoppedAtMs = null) }
        guard.clear()
        guard.schedule()
        widget.updateAll()
        nightSummary.schedule()
        registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
        DiagLog.log(this, "SERVICE connected")
        val started = loadedSupervision.get()
        supervision = started
        // Not immediate: a screen finishes what it is doing before the service reacts
        scope.launch { signals.collect(started::onSignal) }
        started.start()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event != null) supervision?.onEvent(event)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        supervision?.guard?.onConfigurationChanged(newConfig)
    }

    override fun onInterrupt() {
        supervision?.guard?.onInterrupt()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        // Service turned off (by the user or the system): let the user know right away
        if (data.isLoaded) {
            data.settings.update { it.copy(stoppedAtMs = System.currentTimeMillis()) }
            guard.notifyDisabled()
            widget.updateAll()
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        scope.cancel()
        supervision?.let {
            it.stop()
            unregisterReceiver(screenOffReceiver)
        }
        supervision = null
        DiagLog.log(this, "SERVICE destroyed")
        super.onDestroy()
    }
}
