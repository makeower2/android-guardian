package cz.guardian.android.watch

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import cz.guardian.android.R
import cz.guardian.android.data.Prefs
import cz.guardian.android.firewall.Firewall
import cz.guardian.android.firewall.GuardianVpnService
import cz.guardian.android.scan.Scanner
import cz.guardian.android.scan.Severity
import cz.guardian.android.work.Monitoring
import cz.guardian.android.work.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Okamžitý dohled: služba v popředí, která do několika sekund zareaguje na
 * instalaci aplikace a na změnu služeb usnadnění, přístupu k oznámením nebo ladění USB.
 * Android vyžaduje trvalé oznámení – dohled tak nikdy neběží skrytě.
 */
class WatchService : Service() {

    companion object {
        private const val NOTIF_ID = 2001
        @Volatile var running = false
            private set

        fun start(c: Context) = runCatching { ContextCompat.startForegroundService(c, Intent(c, WatchService::class.java)) }.isSuccess
        fun stop(c: Context) { c.stopService(Intent(c, WatchService::class.java)) }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val handler = Handler(Looper.getMainLooper())
    private var pendingReason = ""
    private val runScan = Runnable { scanNow(pendingReason) }

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false) && intent.action == Intent.ACTION_PACKAGE_REMOVED) return
            trigger(when (intent.action) {
                Intent.ACTION_PACKAGE_ADDED -> "nainstalována aplikace"
                Intent.ACTION_PACKAGE_REMOVED -> "odinstalována aplikace"
                else -> "změna aplikace"
            })
        }
    }

    private val settingsObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) = trigger("změna citlivého nastavení")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val n = NotificationCompat.Builder(this, Notifier.CHANNEL_WATCH)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle("Guardian hlídá telefon")
            .setContentText("Reaguje na nové aplikace a změny služeb usnadnění, oznámení a ladění.")
            .setOngoing(true)
            .setContentIntent(Notifier.openIntent(this, Notifier.TARGET_HOME))
            .build()
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTIF_ID, n, type)
        running = true

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        // Balíčkové broadcasty posílá jen systém (chráněné), proto EXPORTED nevadí.
        ContextCompat.registerReceiver(this, packageReceiver, filter, ContextCompat.RECEIVER_EXPORTED)

        val cr = contentResolver
        listOf(
            Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
            Settings.Secure.getUriFor("enabled_notification_listeners"),
            Settings.Global.getUriFor(Settings.Global.ADB_ENABLED),
            Settings.Global.getUriFor(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED),
            Settings.Global.getUriFor("adb_wifi_enabled"),
        ).forEach { uri -> runCatching { cr.registerContentObserver(uri, false, settingsObserver) } }

        // Firewall obnovíme, pokud má běžet (např. po restartu telefonu).
        if (Firewall.settings(this).enabled && GuardianVpnService.instance?.isActive != true && VpnService.prepare(this) == null) {
            runCatching { Firewall.start(this) }
        }
        trigger("spuštění dohledu")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    private fun trigger(reason: String) {
        pendingReason = reason
        handler.removeCallbacks(runScan)
        handler.postDelayed(runScan, 3000)
    }

    private fun scanNow(reason: String) {
        scope.launch {
            runCatching {
                val r = Scanner.run(this@WatchService, "Okamžitá kontrola – $reason")
                Firewall.refresh(this@WatchService, r)
                val threshold = Prefs.mode(this@WatchService).notifyFrom
                Notifier.notifyChanges(this@WatchService,
                    r.changes.filter { it.severity.ordinal >= minOf(threshold.ordinal, Severity.MEDIUM.ordinal) }, urgent = true)
            }
        }
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(runScan)
        runCatching { unregisterReceiver(packageReceiver) }
        runCatching { contentResolver.unregisterContentObserver(settingsObserver) }
        scope.cancel()
        super.onDestroy()
    }
}

/** Po restartu telefonu nebo aktualizaci Guardianu obnoví dohled, firewall a plán kontrol. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val a = intent.action
        if (a != Intent.ACTION_BOOT_COMPLETED && a != Intent.ACTION_MY_PACKAGE_REPLACED && a != Intent.ACTION_LOCKED_BOOT_COMPLETED) return
        Monitoring.apply(context, replace = false)
        if (Prefs.watch(context)) WatchService.start(context)
        else if (Firewall.settings(context).enabled && VpnService.prepare(context) == null) runCatching { Firewall.start(context) }
    }
}
