package cz.guardian.android

import android.app.Application
import cz.guardian.android.work.Monitoring
import cz.guardian.android.work.Notifier

class GuardianApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.createChannel(this)
        Monitoring.apply(this, replace = false)
    }
}
