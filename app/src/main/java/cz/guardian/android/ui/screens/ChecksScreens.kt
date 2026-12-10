package cz.guardian.android.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.guardian.android.scan.CheckResult
import cz.guardian.android.scan.CheckStatus
import cz.guardian.android.scan.Report
import cz.guardian.android.scan.SettingsAction
import cz.guardian.android.ui.ActionButton
import cz.guardian.android.ui.AppIcon
import cz.guardian.android.ui.DetailHeader
import cz.guardian.android.ui.Dim
import cz.guardian.android.ui.Dot
import cz.guardian.android.ui.GCard
import cz.guardian.android.ui.GuardianViewModel
import cz.guardian.android.ui.KeyValue
import cz.guardian.android.ui.Nav
import cz.guardian.android.ui.Pill
import cz.guardian.android.ui.Route
import cz.guardian.android.ui.SectionTitle
import cz.guardian.android.ui.UiState
import cz.guardian.android.ui.resultColor
import cz.guardian.android.ui.resultWord
import cz.guardian.android.ui.severityColor
import cz.guardian.android.ui.theme.G

@Composable
fun ChecksScreen(s: UiState, vm: GuardianViewModel, nav: Nav) {
    val r = s.report
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            Text("Kontroly", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp))
            if (r != null) {
                val byStatus = r.results.groupingBy { it.status }.eachCount()
                Dim("${r.device.title} · ${r.device.androidLabel}")
                Dim(CheckStatus.entries.filter { (byStatus[it] ?: 0) > 0 }.joinToString(" · ") { "${it.label}: ${byStatus[it]}" })
            }
            Dim("Kontrola trvá několik sekund, proto se i u jednotlivých modulů provádí vždy kompletně – výsledky jsou tak vzájemně konzistentní.")
            Button(onClick = { vm.scan() }, enabled = !s.scanning, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(if (s.scanning) "Probíhá kontrola…" else "Znovu zkontrolovat")
            }
        }
        if (r == null) item { Dim("Zatím nejsou k dispozici výsledky.") }
        else r.results.groupBy { it.category }.forEach { (cat, list) ->
            item { SectionTitle(cat.label) }
            items(list, key = { it.id }) { c ->
                CheckRow(c) { nav.go(if (c.manual) Route.GuideRoute(c.id) else Route.Check(c.id)) }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun CheckRow(c: CheckResult, onClick: () -> Unit) {
    GCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(resultColor(c), resultWord(c))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(c.title, fontWeight = FontWeight.SemiBold)
                Dim("${c.status.label} · ${if (c.manual) "ručně" else "automaticky"} · ${resultWord(c)}")
            }
        }
        Text(c.summary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun CheckDetailScreen(s: UiState, id: String, vm: GuardianViewModel, nav: Nav, opened: (SettingsAction) -> Unit) {
    val c = s.report?.results?.firstOrNull { it.id == id }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        DetailHeader(c?.title ?: "Kontrola", nav::back)
        if (c == null) { Dim("Výsledek není k dispozici. Spusť kontrolu."); return@Column }
        Row { Pill(resultWord(c), resultColor(c)); Spacer(Modifier.width(8.dp)); Pill(c.status.label, G.grey) }
        GCard {
            Dim("Co se kontroluje")
            Text(c.what, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            KeyValue("Zdroj údaje", c.source.label)
            KeyValue("Datum kontroly", Report.time(c.timestamp))
            KeyValue("Způsob", if (c.manual) "Ruční" else "Automatický")
            Spacer(Modifier.height(8.dp))
            Text(c.summary, fontWeight = FontWeight.SemiBold)
            c.statusReason?.let { Dim(it) }
        }
        c.limits?.let { GCard(accent = G.grey) { Text("Co Guardian nevidí", fontWeight = FontWeight.SemiBold); Dim(it) } }
        c.actions.forEach { ActionButton(it, opened) }
        if (c.findings.isNotEmpty()) SectionTitle("Výsledky (${c.findings.size})")
        c.findings.sortedByDescending { it.severity.ordinal }.forEach { f ->
            GCard(accent = severityColor(f.severity)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (f.packageName != null) { AppIcon(f.packageName, 32.dp); Spacer(Modifier.width(10.dp)) }
                    Column(Modifier.weight(1f)) {
                        Text(f.title, fontWeight = FontWeight.SemiBold)
                        Row { Pill(f.severity.label, severityColor(f.severity)); Spacer(Modifier.width(6.dp)); Pill(f.source.label, G.grey) }
                    }
                }
                if (f.detail.isNotBlank()) Text(f.detail, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                Text("Co dělat: ${f.recommendation}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                Row {
                    f.action?.let { ActionButton(it, opened) }
                    if (f.packageName != null && s.report?.assessments?.any { it.app.packageName == f.packageName } == true) {
                        TextButton(onClick = { nav.go(Route.App(f.packageName)) }, modifier = Modifier.padding(top = 6.dp)) { Text("Detail aplikace") }
                    }
                }
            }
        }
        Button(onClick = { vm.scan("Opakovaná kontrola: ${c.title}") }, enabled = !s.scanning, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            Text(if (s.scanning) "Probíhá kontrola…" else "Zkontrolovat znovu")
        }
    }
}
