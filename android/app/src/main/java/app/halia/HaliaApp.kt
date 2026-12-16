package app.halia

import android.app.Application
import android.content.BroadcastReceiver
import android.os.StrictMode
import app.halia.data.HaliaData
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/** Holds the one [HaliaData] that the screens and the accessibility service share. */
class HaliaApp : Application() {

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            // The main thread also runs the accessibility service: waiting for the disk is a bug
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .penaltyLog()
                    .build()
            )
        }
        data = HaliaData(this)
    }

    companion object {
        /** Android creates the application before anything else in the process. */
        lateinit var data: HaliaData
            private set
    }
}

/**
 * Runs [block] once the data is in memory: at once when it already is, which is always unless this
 * broadcast started the process.
 */
fun BroadcastReceiver.whenDataLoaded(block: () -> Unit) {
    if (HaliaApp.data.isLoaded) {
        block()
        return
    }
    val pending = goAsync()
    MainScope().launch {
        try {
            HaliaApp.data.awaitLoaded()
            block()
        } finally {
            pending.finish()
        }
    }
}
