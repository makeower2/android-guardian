package cz.guardian.android.scan

import android.content.Context
import cz.guardian.android.data.AppSnap
import cz.guardian.android.data.EventRow
import cz.guardian.android.data.GuardianDb
import cz.guardian.android.data.Prefs
import cz.guardian.android.device.DeviceInfo
import cz.guardian.android.device.DeviceProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class ScanReport(
    val ts: Long,
    val trigger: String,
    val device: DeviceProfile,
    val results: List<CheckResult>,
    val assessments: List<AppAssessment>,
    val score: Score,
    /** Nové nálezy a změny oproti minulé kontrole – podklad pro upozornění. */
    val changes: List<EventRow>,
    val guides: List<Guide>,
    /** Uživatelské aplikace nové od minulé kontroly. */
    val newApps: List<String> = emptyList(),
)

object Scanner {
    private val lock = Mutex()

    suspend fun run(ctx: Context, trigger: String): ScanReport = lock.withLock {
        withContext(Dispatchers.IO) { runLocked(ctx.applicationContext, trigger) }
    }

    private fun runLocked(ctx: Context, trigger: String): ScanReport {
        val now = System.currentTimeMillis()
        val db = GuardianDb.get(ctx)
        val device = DeviceInfo.detect(ctx)
        val apps = AppInventory.load(ctx)
        val sys = SystemProbe.read(ctx)
        val own = ctx.packageName

        val acc = sys.accessibility ?: emptySet()
        val admins = sys.deviceAdmins ?: emptySet()
        val listeners = sys.notificationListeners ?: emptySet()
        val assessments = apps.filter { it.packageName != own }
            .map { RiskEngine.assess(it, acc, admins, listeners, device.sdk) }

        val input = ScanInput(apps, sys, device, assessments.associateBy { it.app.packageName }, now, own, Prefs.simFingerprint(ctx))
        val installed = apps.map { it.packageName }.toSet()
        val guides = Guides.applicable(installed)
        val manual = db.manual()
        val results = Checks.all(input) + guides.map { Guides.toResult(it, manual[it.id], now, installed) }
        val score = ScoreCalc.compute(results)

        val firstScan = db.scanCount() == 0L
        val changes = mutableListOf<EventRow>()

        // 1) Nové nálezy oproti minulé kontrole
        val current = results.filter { it.status == CheckStatus.DONE }.flatMap { r -> r.findings.map { r to it } }
            .filter { it.second.severity.weight > 0 }
        val known = db.knownFindingKeys()
        if (!firstScan) {
            current.filter { it.second.key !in known }.forEach { (r, f) ->
                changes += EventRow(ts = now, type = "Nový nález", source = "${r.title} · ${f.source.label}",
                    result = f.title + if (f.detail.isNotBlank()) " – ${f.detail.lineSequence().first()}" else "",
                    severity = f.severity, recommendation = f.recommendation)
            }
        }
        db.replaceKnownFindings(current.map { it.second.key })

        // 2) Změny aplikací a oprávnění oproti snímku
        val prev = db.snapshot()
        val snaps = assessments.filter { !it.app.isSystem }.map {
            AppSnap(it.app.packageName, it.app.label, it.capabilities.toSet(), it.privileged.toSet())
        }
        val newApps = mutableListOf<String>()
        if (prev.isNotEmpty()) {
            snaps.forEach { s ->
                val old = prev[s.pkg]
                if (old == null) {
                    newApps += s.pkg
                    val sensitive = s.sensitive.isNotEmpty() || s.privileged.isNotEmpty()
                    changes += EventRow(ts = now, type = "Nová aplikace", source = "Správce balíčků (automaticky)",
                        result = s.label + if (sensitive) " – citlivé přístupy: " + (s.privileged + s.sensitive).joinToString() else "",
                        severity = if (s.privileged.isNotEmpty()) Severity.HIGH else if (sensitive) Severity.MEDIUM else Severity.INFO,
                        recommendation = "Ověř, že aplikaci instaloval(a) ty.")
                } else {
                    val newPriv = s.privileged - old.privileged
                    val newSens = s.sensitive - old.sensitive
                    if (newPriv.isNotEmpty()) changes += EventRow(ts = now, type = "Nový privilegovaný přístup", source = "Systém (automaticky)",
                        result = "${s.label}: ${newPriv.joinToString()}", severity = Severity.HIGH,
                        recommendation = "Pokud jsi přístup nepovoloval(a) ty, okamžitě ho odeber.")
                    if (newSens.isNotEmpty()) changes += EventRow(ts = now, type = "Nové citlivé oprávnění", source = "Správce balíčků (automaticky)",
                        result = "${s.label}: ${newSens.joinToString()}", severity = Severity.LOW,
                        recommendation = "Ověř, že jsi oprávnění udělil(a) vědomě.")
                }
            }
            val nowPkgs = snaps.map { it.pkg }.toSet()
            prev.values.filter { it.pkg !in nowPkgs }.forEach {
                changes += EventRow(ts = now, type = "Aplikace odebrána", source = "Správce balíčků (automaticky)",
                    result = it.label, severity = Severity.INFO, recommendation = "Bez akce, pokud jsi ji odinstaloval(a) ty.")
            }
        }
        db.replaceSnapshot(snaps)
        sys.sim?.let { Prefs.setSimFingerprint(ctx, it.fingerprint) }

        // 3) Protokol
        changes.forEach(db::addEvent)
        db.addEvent(EventRow(ts = now, type = if (firstScan) "První kontrola" else "Kontrola dokončena", source = trigger,
            result = "Skóre ${score.value ?: "–"}/100, provedeno ${score.performed} z ${score.automaticTotal} automatických kontrol, " +
                "nálezů ${score.risks} (závažných ${score.serious}), ručně ověřeno ${score.manualDone} z ${score.manualTotal}.",
            severity = if (score.serious > 0) Severity.HIGH else if (score.risks > 0) Severity.MEDIUM else Severity.INFO,
            recommendation = if (changes.isEmpty()) "" else "Nových změn: ${changes.size}."))
        db.addScan(now, trigger, score.value, score.performed, score.automaticTotal, score.risks, score.serious)

        return ScanReport(now, trigger, device, results, assessments, score, changes, guides, newApps)
    }
}
