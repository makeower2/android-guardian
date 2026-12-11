package cz.guardian.android.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.guardian.android.data.EventRow
import cz.guardian.android.data.GuardianDb
import cz.guardian.android.data.Prefs
import cz.guardian.android.scan.ManualMark
import cz.guardian.android.scan.Report
import cz.guardian.android.scan.ScanReport
import cz.guardian.android.scan.Scanner
import cz.guardian.android.scan.Severity
import cz.guardian.android.work.Monitoring
import androidx.core.app.NotificationManagerCompat
import cz.guardian.android.firewall.Firewall
import cz.guardian.android.scan.BlockReason
import cz.guardian.android.scan.FirewallSettings
import cz.guardian.android.watch.WatchService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val scanning: Boolean = false,
    val report: ScanReport? = null,
    val events: List<EventRow> = emptyList(),
    val error: String? = null,
    val mode: Prefs.Mode,
    val monitoring: Boolean,
    val showSystem: Boolean,
    val onboarded: Boolean,
    val manual: Map<String, ManualMark> = emptyMap(),
    val message: String? = null,
    // ---- Aktivní ochrana ----
    val watch: Boolean = false,
    val watchRunning: Boolean = false,
    val firewall: FirewallSettings = FirewallSettings(),
    val firewallRunning: Boolean = false,
    val blocked: Map<String, BlockReason> = emptyMap(),
    val alertsAccess: Boolean = false,
    val alertsPaused: Boolean = false,
    val cleanupDone: Map<String, Long> = emptyMap(),
    val cleanupCompletedAt: Long? = null,
    /** Cíl z oznámení (firewall, cleanup, history…) čekající na otevření. */
    val pendingTarget: String? = null,
)

class GuardianViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()
    private val db = GuardianDb.get(app)
    private var pendingRecheck = false

    private val _state = MutableStateFlow(
        UiState(mode = Prefs.mode(app), monitoring = Prefs.monitoring(app), showSystem = Prefs.showSystem(app), onboarded = Prefs.onboarded(app))
    )
    val state: StateFlow<UiState> = _state

    init { refreshHistory(); refreshProtection() }

    fun refreshProtection() {
        val c = ctx
        _state.update {
            it.copy(
                watch = Prefs.watch(c), watchRunning = WatchService.running,
                firewall = Firewall.settings(c), firewallRunning = Firewall.isRunning(), blocked = Firewall.effective(c),
                alertsAccess = c.packageName in NotificationManagerCompat.getEnabledListenerPackages(c),
                alertsPaused = Prefs.alertsPaused(c),
                cleanupDone = Prefs.cleanupDone(c), cleanupCompletedAt = Prefs.cleanupCompletedAt(c),
            )
        }
    }

    fun openTarget(target: String?) { if (target != null) _state.update { it.copy(pendingTarget = target) } }
    fun consumeTarget() = _state.update { it.copy(pendingTarget = null) }

    // ---- Okamžitý dohled ----
    fun setWatch(on: Boolean) {
        Prefs.setWatch(ctx, on)
        if (on) WatchService.start(ctx) else WatchService.stop(ctx)
        log("Okamžitý dohled", if (on) "Zapnut" else "Vypnut", if (on) Severity.INFO else Severity.LOW)
        viewModelScope.launch { kotlinx.coroutines.delay(500); refreshProtection() }
    }

    // ---- Firewall ----
    fun firewallStart() {
        Firewall.start(ctx)
        log("Firewall", "Zapnut", Severity.INFO)
        scan("Kontrola po zapnutí firewallu")
        viewModelScope.launch { kotlinx.coroutines.delay(1000); refreshProtection() }
    }

    fun firewallStop() {
        Firewall.stop(ctx)
        log("Firewall", "Vypnut uživatelem", Severity.LOW)
        refreshProtection()
    }

    fun firewallFlag(key: String, v: Boolean, label: String) {
        Firewall.setFlag(ctx, key, v)
        log("Firewall – pravidlo", "$label: ${if (v) "zapnuto" else "vypnuto"}")
        reapplyFirewall()
    }

    fun setAppBlocked(pkg: String, label: String, blocked: Boolean) {
        if (blocked) Firewall.setManualBlocked(ctx, pkg, true) else Firewall.setAllowed(ctx, pkg, true)
        log("Firewall – aplikace", "$label: ${if (blocked) "zablokován internet" else "povolena"}")
        reapplyFirewall()
    }

    fun resetAppRule(pkg: String, label: String) {
        Firewall.setAllowed(ctx, pkg, false); Firewall.setManualBlocked(ctx, pkg, false)
        log("Firewall – aplikace", "$label: pravidlo vráceno na automatické")
        reapplyFirewall()
    }

    private fun reapplyFirewall() {
        val r = _state.value.report
        viewModelScope.launch(Dispatchers.IO) {
            if (r != null) Firewall.refresh(ctx, r)
            refreshProtection()
        }
    }

    // ---- Hlídání přihlášení ----
    fun setAlertsPaused(v: Boolean) {
        Prefs.setAlertsPaused(ctx, v)
        log("Hlídání přihlášení", if (v) "Pozastaveno" else "Obnoveno", if (v) Severity.LOW else Severity.INFO)
        refreshProtection()
    }

    // ---- Úklid přístupů ----
    fun setCleanupStep(id: String, title: String, done: Boolean) {
        Prefs.setCleanupDone(ctx, id, done)
        log("Úklid přístupů", "$title: ${if (done) "hotovo" else "zrušeno"}")
        refreshProtection()
    }

    fun finishCleanup() {
        Prefs.setCleanupCompletedAt(ctx, System.currentTimeMillis())
        log("Úklid přístupů", "Úklid dokončen. Připomenutí za ${cz.guardian.android.scan.Cleanup.REMINDER_DAYS} dní.", Severity.INFO)
        refreshProtection()
    }

    fun restartCleanup() {
        Prefs.resetCleanup(ctx)
        log("Úklid přístupů", "Zahájen nový úklid")
        refreshProtection()
    }

    fun scan(trigger: String = "Ruční kompletní kontrola") {
        if (_state.value.scanning) return
        _state.update { it.copy(scanning = true, error = null) }
        viewModelScope.launch {
            try {
                val r = Scanner.run(ctx, trigger)
                withContext(Dispatchers.IO) { Firewall.refresh(ctx, r) }
                refreshProtection()
                val manual = withContext(Dispatchers.IO) { db.manual() }
                _state.update { it.copy(report = r, scanning = false, manual = manual) }
            } catch (t: Throwable) {
                _state.update { it.copy(scanning = false, error = "Kontrolu se nepodařilo dokončit (${t.javaClass.simpleName}). Zkus to znovu; pokud chyba trvá, restartuj telefon.") }
            }
            refreshHistory()
        }
    }

    fun refreshHistory() {
        viewModelScope.launch {
            val ev = withContext(Dispatchers.IO) { db.events() }
            _state.update { it.copy(events = ev) }
        }
    }

    private fun log(type: String, result: String, severity: Severity = Severity.INFO, rec: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            db.addEvent(EventRow(ts = System.currentTimeMillis(), type = type, source = "Akce uživatele", result = result, severity = severity, recommendation = rec))
            val ev = db.events()
            _state.update { it.copy(events = ev) }
        }
    }

    /** Uživatel odchází do systémového nastavení – po návratu kontrolu zopakujeme. */
    fun leftForSettings(what: String) {
        pendingRecheck = true
        log("Otevřeno nastavení", what)
    }

    fun onResume() {
        refreshProtection()
        if (pendingRecheck && _state.value.onboarded) {
            pendingRecheck = false
            scan("Kontrola po návratu z nastavení")
        }
    }

    fun completeOnboarding() {
        Prefs.setOnboarded(ctx)
        _state.update { it.copy(onboarded = true) }
        scan("První kontrola")
    }

    fun setManual(id: String, title: String, ok: Boolean?) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { db.setManual(id, ok, System.currentTimeMillis()) }
            log("Ruční kontrola", "$title: " + when (ok) { true -> "bez problému"; false -> "nahlášen problém"; null -> "označení zrušeno" },
                if (ok == false) Severity.HIGH else Severity.INFO)
            scan("Aktualizace po ruční kontrole")
        }
    }

    fun setMode(m: Prefs.Mode) {
        Prefs.setMode(ctx, m)
        Monitoring.apply(ctx, replace = true)
        _state.update { it.copy(mode = m) }
        log("Změna nastavení", "Režim dohledu: ${m.label}")
    }

    fun setMonitoring(v: Boolean) {
        Prefs.setMonitoring(ctx, v)
        Monitoring.apply(ctx, replace = true)
        _state.update { it.copy(monitoring = v) }
        log("Změna nastavení", if (v) "Automatický dohled zapnut" else "Automatický dohled vypnut", if (v) Severity.INFO else Severity.LOW)
    }

    fun setShowSystem(v: Boolean) {
        Prefs.setShowSystem(ctx, v)
        _state.update { it.copy(showSystem = v) }
    }

    fun notificationPermissionResult(granted: Boolean) =
        log("Oprávnění Guardianu", if (granted) "Upozornění povolena" else "Upozornění zamítnuta")

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            db.clearEvents()
            db.addEvent(EventRow(ts = System.currentTimeMillis(), type = "Historie smazána", source = "Akce uživatele", result = "Uživatel smazal historii.", severity = Severity.INFO, recommendation = ""))
            refreshHistory()
        }
    }

    fun wipeAll() {
        viewModelScope.launch {
            Firewall.stop(ctx)
            WatchService.stop(ctx)
            withContext(Dispatchers.IO) {
                db.wipe(); Prefs.clear(ctx)
                ctx.getSharedPreferences("guardian_firewall", android.content.Context.MODE_PRIVATE).edit().clear().commit()
            }
            Monitoring.cancel(ctx)
            _state.value = UiState(mode = Prefs.mode(ctx), monitoring = Prefs.monitoring(ctx), showSystem = false, onboarded = false, message = "Všechna data Guardianu byla smazána.")
        }
    }

    fun reportText(): String = Report.build(_state.value.report, _state.value.events.take(200))

    fun exportTo(uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(reportText().toByteArray()) } != null }.getOrDefault(false)
            }
            _state.update { it.copy(message = if (ok) "Report uložen do zvoleného souboru." else "Report se nepodařilo uložit.") }
            log("Export reportu", if (ok) "Report uložen do lokálního souboru" else "Export selhal")
        }
    }

    fun reportShared() = log("Sdílení reportu", "Uživatel potvrdil sdílení reportu", Severity.LOW)

    fun consumeMessage() = _state.update { it.copy(message = null) }
}
