package cz.guardian.android

import android.app.Application
import androidx.work.Configuration
import cz.guardian.android.work.Monitoring
import cz.guardian.android.work.Notifier

/** WorkManager se inicializuje na vyžádání (Configuration.Provider), ne přes App Startup. */
class GuardianApp : Application(), Configuration.Provider {
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setMinimumLoggingLevel(android.util.Log.ERROR).build()

    override fun onCreate() {
        super.onCreate()
        Notifier.createChannel(this)
        Monitoring.apply(this, replace = false)
    }
}
