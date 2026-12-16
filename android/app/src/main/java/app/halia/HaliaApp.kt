package app.halia

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.os.StrictMode
import app.halia.data.HaliaData
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

@HiltAndroidApp
class HaliaApp : Application() {

    /** Asked for here so that it starts loading as soon as the process does. */
    @Inject lateinit var data: HaliaData

    @Inject lateinit var ownScreens: OwnScreens

    override fun onCreate() {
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
        super.onCreate()
        registerActivityLifecycleCallbacks(ownScreens)
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    /** The one that the screens and the accessibility service share. */
    @Provides
    @Singleton
    fun haliaData(@ApplicationContext context: Context) = HaliaData(context)
}

/**
 * Runs [block] once [data] is in memory: at once when it already is, which is always unless this
 * broadcast started the process.
 */
fun BroadcastReceiver.whenLoaded(data: HaliaData, block: () -> Unit) {
    if (data.isLoaded) {
        block()
        return
    }
    val pending = goAsync()
    MainScope().launch {
        try {
            data.awaitLoaded()
            block()
        } finally {
            pending.finish()
        }
    }
}
