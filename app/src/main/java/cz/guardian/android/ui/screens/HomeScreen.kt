package cz.guardian.android.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.guardian.android.scan.CheckStatus
import cz.guardian.android.scan.Report
import cz.guardian.android.scan.RiskLevel
import cz.guardian.android.scan.SettingsAction
import cz.guardian.android.ui.ActionButton
import cz.guardian.android.ui.Dim
import cz.guardian.android.ui.Dot
import cz.guardian.android.ui.GCard
import cz.guardian.android.ui.GuardianViewModel
import cz.guardian.android.ui.Nav
import cz.guardian.android.ui.Route
import cz.guardian.android.ui.SectionTitle
import cz.guardian.android.ui.Tab
import cz.guardian.android.ui.UiState
import cz.guardian.android.ui.severityColor
import cz.guardian.android.ui.theme.G
import cz.guardian.android.work.Notifier

@Composable
fun HomeScreen(s: UiState, vm: GuardianViewModel, nav: Nav, opened: (SettingsAction) -> Unit) {
    val r = s.report
    val ctx = LocalContext.current
    var showBreakdown by rememberSaveable { mutableStateOf(false) }
    var canNotify by remember { mutableStateOf(Notifier.canNotify(ctx)) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        canNotify = granted
        vm.notificationPermissionResult(granted)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("ANDROID GUARDIAN", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = G.green)
        if (r != null) Dim("${r.device.title} · ${r.device.androidLabel} · ${r.device.skin}")

        // ---- Skóre ----
        GCard {
            val score = r?.score
            val v: Int? = score?.value
            val color = when {
                v == null -> G.grey
                v >= 80 -> G.green
                v >= 50 -> G.orange
                else -> G.red
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Dim("Bezpečnostní skóre")
                    Text(v?.toString() ?: "–", style = MaterialTheme.typography.displayMedium, color = color, fontWeight = FontWeight.Bold)
                    Dim("ze 100 · jen z provedených kontrol")
                }
                if (s.scanning) CircularProgressIndicator(Modifier.size(40.dp))
            }
            if (score != null) {
                Spacer(Modifier.height(8.dp))
                Text("Pokrytí: provedeno ${score.performed} z ${score.automaticTotal} automatických kontrol (${score.coveragePercent} %), ručně ověřeno ${score.manualDone} z ${score.manualTotal}.",
                    style = MaterialTheme.typography.bodySmall)
                if (score.coveragePercent < 70 || score.manualDone < score.manualTotal)
                    Text("Neprovedené a ruční kontroly nejsou započítány jako úspěšné. Skóre proto nepopisuje celé zabezpečení.",
                        style = MaterialTheme.typography.bodySmall, color = G.orange)
                Dim("Skóre nikdy neznamená stoprocentní ochranu. Pokročilý spyware může být pro běžnou aplikaci neviditelný.")
                TextButton(onClick = { showBreakdown = !showBreakdown }) {
                    Text(if (showBreakdown) "Skrýt, z čeho se skóre skládá" else "Z čeho se skóre skládá")
                }
                if (showBreakdown) {
                    Dim("Výchozí hodnota 100, srážky: vysoká závažnost −15, střední −7, nízká −2 za nález; nejvýše −30 za jednu kontrolu.")
                    if (score.items.isEmpty()) Dim("Žádné srážky – provedené kontroly nic nenašly.")
                    score.items.forEach { Text("−${it.penalty}  ${it.checkTitle}: ${it.note}", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }

        s.error?.let { GCard(accent = G.red) { Text(it, color = G.red) } }

        ProtectionSummaryCard(s, nav)

        Button(onClick = { vm.scan() }, enabled = !s.scanning, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Text(if (s.scanning) "Probíhá kontrola…" else "Spustit kompletní kontrolu")
        }

        // ---- Počty ----
        if (r != null) {
            val sensitiveApps = r.assessments.count { !it.app.isSystem && it.level != RiskLevel.NONE }
            val manualLeft = r.results.count { it.status == CheckStatus.MANUAL }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("Zjištěná rizika", r.score.risks.toString(), if (r.score.risks > 0) G.orange else G.green, Modifier.weight(1f)) { nav.goTab(Tab.CHECKS) }
                Stat("Závažná", r.score.serious.toString(), if (r.score.serious > 0) G.red else G.green, Modifier.weight(1f)) { nav.goTab(Tab.CHECKS) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("Aplikace s citlivými oprávněními", sensitiveApps.toString(), G.blue, Modifier.weight(1f)) { nav.goTab(Tab.APPS) }
                Stat("Kontroly nelze provést", r.score.unavailable.toString(), G.grey, Modifier.weight(1f)) { nav.goTab(Tab.CHECKS) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("Ruční kontroly zbývá", manualLeft.toString(), if (manualLeft > 0) G.grey else G.green, Modifier.weight(1f)) { nav.goTab(Tab.PEOPLE) }
                Stat("Poslední kontrola", Report.time(r.ts), G.blue, Modifier.weight(1f), small = true) { nav.goTab(Tab.HISTORY) }
            }
        }

        GCard(onClick = { nav.goTab(Tab.SETTINGS) }) {
            Text("Automatický dohled: " + if (s.monitoring) s.mode.label else "vypnut", fontWeight = FontWeight.SemiBold)
            Dim(if (s.monitoring) "Přibližně každých ${s.mode.hours} h. Android přesný čas nezaručuje – kontrolu může odložit kvůli baterii nebo pravidlům výrobce." else "Plánované kontroly neprobíhají.")
        }

        if (s.monitoring && !canNotify) {
            GCard(accent = G.orange) {
                Text("Upozornění jsou vypnutá", fontWeight = FontWeight.SemiBold)
                Dim("Automatický dohled zaznamená změny do historie, ale nemůže tě na ně upozornit. Povolení je volitelné.")
                if (Build.VERSION.SDK_INT >= 33) {
                    TextButton(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Povolit upozornění") }
                } else {
                    ActionButton(SettingsAction("Otevřít nastavení upozornění", cz.guardian.android.scan.ActionKind.APP_NOTIFICATIONS), opened)
                }
            }
        }

        // ---- Doporučené kroky ----
        if (r != null) {
            SectionTitle("Doporučené další kroky")
            val top = r.results.filter { it.status == CheckStatus.DONE }
                .flatMap { c -> c.findings.filter { it.severity.weight > 0 }.map { c to it } }
                .sortedByDescending { it.second.severity.ordinal }
                .take(5)
            if (top.isEmpty()) Dim("Provedené automatické kontroly nenašly nic, co by vyžadovalo akci.")
            top.forEach { (c, f) ->
                GCard(onClick = { nav.go(Route.Check(c.id)) }, accent = severityColor(f.severity)) {
                    Text(f.title, fontWeight = FontWeight.SemiBold)
                    Dim(f.recommendation)
                }
            }
            r.results.filter { it.status == CheckStatus.MANUAL }.take(3).forEach { c ->
                GCard(onClick = { nav.go(Route.GuideRoute(c.id)) }, accent = G.grey) {
                    Text("Ruční kontrola: ${c.title}", fontWeight = FontWeight.SemiBold)
                    Dim("Guardian tento údaj sám nevidí. Otevři návod.")
                }
            }
            if (r.device.vendorNotes.isNotEmpty()) {
                SectionTitle("Specifika tohoto zařízení")
                GCard(accent = G.blue) {
                    r.device.vendorNotes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    ActionButton(r.device.backgroundAction, opened)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Stat(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier, small: Boolean = false, onClick: () -> Unit) {
    GCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(color, label, 10.dp)
            Spacer(Modifier.width(6.dp))
            Text(value, style = if (small) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.headlineSmall, color = color, fontWeight = FontWeight.Bold)
        }
        Dim(label)
    }
}
