package app.halia

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow

/** What the screens tell the accessibility service. Nobody hears it while the service is off. */
sealed interface ServiceSignal {

    /** The pause let the user into [app]. */
    data class SessionGranted(val app: String) : ServiceSignal

    data object SessionsCleared : ServiceSignal

    data object IndicatorStyleChanged : ServiceSignal
}

@Singleton
class ServiceSignals @Inject constructor() {

    private val signals = MutableSharedFlow<ServiceSignal>(extraBufferCapacity = 16)

    fun send(signal: ServiceSignal) {
        signals.tryEmit(signal)
    }

    suspend fun collect(onSignal: (ServiceSignal) -> Unit): Nothing = signals.collect(onSignal)
}
