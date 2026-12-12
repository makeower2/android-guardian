package cz.guardian.android.firewall

import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import java.io.FileInputStream
import java.io.IOException

/**
 * Blokující firewall. Do VPN se směrují POUZE blokované aplikace (addAllowedApplication)
 * a jejich pakety se zahazují. Ostatní aplikace jdou na internet přímo, mimo VPN.
 * Guardian proto nepotřebuje oprávnění INTERNET a ničí provoz nečte ani nepřeposílá.
 */
class GuardianVpnService : VpnService() {

    companion object {
        const val ACTION_START = "cz.guardian.android.firewall.START"
        @Volatile var instance: GuardianVpnService? = null
            private set
    }

    private var tun: ParcelFileDescriptor? = null
    private var reader: Thread? = null
    @Volatile var isActive = false
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Spuštění systémem (trvalá VPN) přijde s akcí android.net.VpnService nebo bez akce.
        if (!Firewall.settings(this).enabled) {
            stopVpn(userInitiated = false)
            return START_NOT_STICKY
        }
        applyRules()
        return START_STICKY
    }

    @Synchronized
    fun applyRules() {
        if (!Firewall.settings(this).enabled) return
        val blocked = Firewall.effective(this).keys
        val b = Builder()
            .setSession("Guardian – firewall")
            .addAddress("10.111.222.1", 32)
            .addRoute("0.0.0.0", 0)
        runCatching { b.addAddress("fd00:6a:7264::1", 128).addRoute("::", 0) }
        // Prázdný seznam by znamenal „VPN pro všechny aplikace“ a odřízl by celý telefon.
        // Guardian se proto přidá jen tehdy, když není co blokovat (jeho kontrola
        // aktualizací pak jde přes fyzickou síť – viz Updater).
        val added = blocked.count { pkg -> pkg != packageName && runCatching { b.addAllowedApplication(pkg) }.isSuccess }
        if (added == 0) b.addAllowedApplication(packageName)
        if (Build.VERSION.SDK_INT >= 29) b.setMetered(false)

        val newTun = try { b.establish() } catch (_: Exception) { null }
        if (newTun == null) {
            // Chybí souhlas se VPN (byl odebrán) – nelze pokračovat.
            isActive = false
            return
        }
        val old = tun
        tun = newTun
        startReader(newTun)
        runCatching { old?.close() }
        isActive = true
    }

    /** Čte a zahazuje pakety blokovaných aplikací. */
    private fun startReader(fd: ParcelFileDescriptor) {
        reader?.interrupt()
        reader = Thread({
            val input = FileInputStream(fd.fileDescriptor)
            val buf = ByteArray(32767)
            try {
                while (!Thread.currentThread().isInterrupted) {
                    if (input.read(buf) < 0) break
                }
            } catch (_: IOException) {
            }
        }, "guardian-fw").apply { isDaemon = true; start() }
    }

    @Synchronized
    fun stopVpn(userInitiated: Boolean) {
        isActive = false
        reader?.interrupt(); reader = null
        runCatching { tun?.close() }; tun = null
        if (userInitiated) stopSelf()
    }

    override fun onRevoke() {
        val wasEnabled = Firewall.settings(this).enabled
        stopVpn(userInitiated = false)
        if (wasEnabled) Firewall.onRevoked(this)
        stopSelf()
    }

    override fun onDestroy() {
        stopVpn(userInitiated = false)
        instance = null
        super.onDestroy()
    }
}
