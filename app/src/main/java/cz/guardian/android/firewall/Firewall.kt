package cz.guardian.android.firewall

import android.content.Context
import android.content.Intent
import android.net.VpnService
import cz.guardian.android.data.EventRow
import cz.guardian.android.data.GuardianDb
import cz.guardian.android.scan.AppRef
import cz.guardian.android.scan.BlockReason
import cz.guardian.android.scan.FirewallPolicy
import cz.guardian.android.scan.FirewallSettings
import cz.guardian.android.scan.ScanReport
import cz.guardian.android.scan.Severity
import cz.guardian.android.work.Notifier

/**
 * Úložiště a řízení firewallu. Pravidla se vyhodnotí při každé kontrole a uloží;
 * běžící VPN služba si je přečte (applyRules), takže změna se projeví do pár sekund.
 */
object Firewall {
    private fun p(c: Context) = c.getSharedPreferences("guardian_firewall", Context.MODE_PRIVATE)

    fun settings(c: Context): FirewallSettings = p(c).let {
        FirewallSettings(
            enabled = it.getBoolean("enabled", false),
            autoSuspicious = it.getBoolean("auto_suspicious", true),
            blockRemote = it.getBoolean("block_remote", true),
            quarantineNew = it.getBoolean("quarantine_new", false),
            lockdown = it.getBoolean("lockdown", false),
            manualBlocked = it.getStringSet("manual", emptySet())!!.toSet(),
            allowed = it.getStringSet("allowed", emptySet())!!.toSet(),
            quarantine = it.getStringSet("quarantine", emptySet())!!.toSet(),
        )
    }

    private fun putSet(c: Context, key: String, v: Set<String>) = p(c).edit().putStringSet(key, HashSet(v)).apply()
    fun setFlag(c: Context, key: String, v: Boolean) = p(c).edit().putBoolean(key, v).apply()

    /** Ruční zablokování / odblokování aplikace. */
    fun setManualBlocked(c: Context, pkg: String, blocked: Boolean) {
        val s = settings(c)
        putSet(c, "manual", if (blocked) s.manualBlocked + pkg else s.manualBlocked - pkg)
        if (blocked) putSet(c, "allowed", s.allowed - pkg)
    }

    /** Výslovné schválení – zruší automatickou blokaci i karanténu. */
    fun setAllowed(c: Context, pkg: String, allowed: Boolean) {
        val s = settings(c)
        putSet(c, "allowed", if (allowed) s.allowed + pkg else s.allowed - pkg)
        if (allowed) { putSet(c, "quarantine", s.quarantine - pkg); putSet(c, "manual", s.manualBlocked - pkg) }
    }

    fun addToQuarantine(c: Context, pkgs: Collection<String>) {
        if (pkgs.isEmpty()) return
        val s = settings(c)
        putSet(c, "quarantine", s.quarantine + pkgs.filter { it !in s.allowed })
    }

    /** Aktuálně blokované aplikace a důvody (podle poslední kontroly). */
    fun effective(c: Context): Map<String, BlockReason> =
        p(c).getStringSet("effective", emptySet())!!.mapNotNull { e ->
            val i = e.indexOf('|'); if (i < 0) null
            else runCatching { e.substring(0, i) to BlockReason.valueOf(e.substring(i + 1)) }.getOrNull()
        }.toMap()

    /** Přepočítá pravidla po kontrole a předá je běžící VPN. */
    fun refresh(c: Context, report: ScanReport) {
        val s0 = settings(c)
        if (s0.enabled && s0.quarantineNew) addToQuarantine(c, report.newApps)
        val s = settings(c)
        val refs = report.assessments.map { AppRef(it.app.packageName, it.app.isSystem, it.level, it.remoteTool) }
        val decided = FirewallPolicy.decide(s, refs, c.packageName)
        val before = effective(c)
        p(c).edit().putStringSet("effective", decided.map { "${it.key}|${it.value.name}" }.toSet()).apply()
        if (s.enabled) {
            val added = decided.keys - before.keys
            if (added.isNotEmpty()) {
                val labels = report.assessments.associate { it.app.packageName to it.app.label }
                val db = GuardianDb.get(c)
                added.forEach { pkg ->
                    db.addEvent(EventRow(ts = System.currentTimeMillis(), type = "Firewall zablokoval aplikaci", source = "Firewall (automaticky)",
                        result = "${labels[pkg] ?: pkg}: ${decided.getValue(pkg).label}", severity = Severity.MEDIUM,
                        recommendation = "Pokud aplikaci znáš a věříš jí, schval ji na obrazovce Firewall."))
                }
            }
            GuardianVpnService.instance?.applyRules()
        }
    }

    fun isRunning(): Boolean = GuardianVpnService.instance?.isActive == true

    /** null = souhlas se VPN už je udělen; jinak systémový dialog, který musí potvrdit uživatel. */
    fun consentIntent(c: Context): Intent? = VpnService.prepare(c)

    fun start(c: Context) {
        setFlag(c, "enabled", true)
        c.startService(Intent(c, GuardianVpnService::class.java).setAction(GuardianVpnService.ACTION_START))
    }

    fun stop(c: Context) {
        setFlag(c, "enabled", false)
        GuardianVpnService.instance?.stopVpn(userInitiated = true)
    }

    fun onRevoked(c: Context) {
        GuardianDb.get(c).addEvent(EventRow(ts = System.currentTimeMillis(), type = "Firewall byl vypnut", source = "Systém Android",
            result = "Ochranu vypnul systém – jiná VPN nebo zásah v nastavení.", severity = Severity.HIGH,
            recommendation = "Pokud jsi to neudělal(a) ty, zapni firewall znovu a prověř aplikace se službou usnadnění."))
        Notifier.urgent(c, "Firewall Guardianu byl vypnut",
            "Ochranu vypnula jiná VPN nebo zásah v nastavení. Pokud to nebyl(a) ty, otevři Guardian.", Notifier.TARGET_FIREWALL)
    }
}
