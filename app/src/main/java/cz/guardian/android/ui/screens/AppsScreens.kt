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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.guardian.android.scan.ActionKind
import cz.guardian.android.scan.Report
import cz.guardian.android.scan.RiskLevel
import cz.guardian.android.scan.SettingsAction
import cz.guardian.android.ui.ActionButton
import cz.guardian.android.ui.AppIcon
import cz.guardian.android.ui.DetailHeader
import cz.guardian.android.ui.Dim
import cz.guardian.android.ui.GCard
import cz.guardian.android.ui.GuardianViewModel
import cz.guardian.android.ui.KeyValue
import cz.guardian.android.ui.Nav
import cz.guardian.android.ui.Pill
import cz.guardian.android.ui.Route
import cz.guardian.android.ui.SectionTitle
import cz.guardian.android.ui.UiState
import cz.guardian.android.ui.theme.G

fun levelColor(l: RiskLevel): Color = when (l) {
    RiskLevel.NONE -> G.green
    RiskLevel.NORMAL -> G.blue
    RiskLevel.UNUSUAL -> G.orange
    RiskLevel.SUSPICIOUS -> G.red
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen(s: UiState, vm: GuardianViewModel, nav: Nav) {
    var query by rememberSaveable { mutableStateOf("") }
    var onlyRisky by rememberSaveable { mutableStateOf(false) }
    val list = s.report?.assessments.orEmpty()
        .filter { s.showSystem || !it.app.isSystem }
        .filter { it.level != RiskLevel.NONE }
        .filter { !onlyRisky || it.level == RiskLevel.UNUSUAL || it.level == RiskLevel.SUSPICIOUS }
        .filter { query.isBlank() || it.app.label.contains(query, true) || it.app.packageName.contains(query, true) }
        .sortedWith(compareByDescending<cz.guardian.android.scan.AppAssessment> { it.level.ordinal }.thenByDescending { it.points })

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            Text("Aplikace s citlivými oprávněními", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp))
            Dim("Hodnocení vychází z kombinace oprávnění, skrytí ikony a zdroje instalace – nikdy jen z názvu. „Podezřelá konfigurace“ není důkaz spywaru.")
            OutlinedTextField(query, { query = it }, label = { Text("Hledat aplikaci") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
                FilterChip(selected = onlyRisky, onClick = { onlyRisky = !onlyRisky }, label = { Text("Jen neobvyklé a podezřelé") })
                Spacer(Modifier.weight(1f))
                Dim("Systémové")
                Spacer(Modifier.width(6.dp))
                Switch(checked = s.showSystem, onCheckedChange = vm::setShowSystem)
            }
            Dim("Zobrazeno: ${list.size}")
        }
        items(list, key = { it.app.packageName }) { a ->
            GCard(onClick = { nav.go(Route.App(a.app.packageName)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(a.app.packageName)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.app.label, fontWeight = FontWeight.SemiBold)
                        Dim((a.privileged + a.capabilities).joinToString())
                    }
                }
                Row(Modifier.padding(top = 6.dp)) {
                    Pill(a.level.label, levelColor(a.level))
                    if (a.app.isSystem) { Spacer(Modifier.width(6.dp)); Pill("Systémová", G.grey) }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun AppDetailScreen(s: UiState, pkg: String, nav: Nav, opened: (SettingsAction) -> Unit) {
    val a = s.report?.assessments?.firstOrNull { it.app.packageName == pkg }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        DetailHeader(a?.app?.label ?: pkg, nav::back)
        if (a == null) { Dim("Aplikace už není nainstalována nebo ještě neproběhla kontrola."); return@Column }
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(pkg, 56.dp); Spacer(Modifier.width(12.dp))
            Column { Pill(a.level.label, levelColor(a.level)); Dim(pkg) }
        }
        GCard {
            KeyValue("Typ", if (a.app.isSystem) "Systémová / předinstalovaná" else "Uživatelsky instalovaná")
            KeyValue("Zdroj instalace", a.sourceLabel)
            KeyValue("Verze", a.app.versionName ?: "neznámá")
            KeyValue("Nainstalováno", Report.time(a.app.firstInstall))
            KeyValue("Poslední aktualizace", Report.time(a.app.lastUpdate))
            KeyValue("Vlastní ikona v launcheru", if (a.app.hasLauncher) "ano" else "ne")
            KeyValue("Vydavatel", "Android ho běžné aplikaci spolehlivě nesděluje")
        }
        if (a.reasons.isNotEmpty()) {
            SectionTitle("Proč je konfigurace riziková")
            a.reasons.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        }
        if (a.privileged.isNotEmpty()) {
            SectionTitle("Aktivní privilegované přístupy")
            a.privileged.forEach { Text("• $it", color = G.orange, style = MaterialTheme.typography.bodyMedium) }
        }
        SectionTitle("Udělená citlivá oprávnění")
        if (a.capabilities.isEmpty()) Dim("Žádná.") else a.capabilities.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        if (a.requestedOnly.isNotEmpty()) {
            SectionTitle("Žádá o speciální přístup (stav nelze ověřit)")
            a.requestedOnly.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        }
        SectionTitle("Doporučený postup")
        Dim(
            when (a.level) {
                RiskLevel.SUSPICIOUS -> "Ověř, zda aplikaci znáš a instaloval(a) jsi ji ty. Pokud ne: v nastavení odeber oprávnění a práva správce, vypni službu usnadnění a aplikaci odinstaluj. Pokud se bojíš o své bezpečí, zvaž nejdřív poradu s odborníkem – odstranění si může všimnout ten, kdo aplikaci nainstaloval."
                RiskLevel.UNUSUAL -> "Projdi, zda aplikace všechna oprávnění opravdu potřebuje. Nepotřebná odeber."
                else -> "Běžná aplikace. Oprávnění, která nepoužíváš, můžeš odebrat."
            }
        )
        Dim("Guardian nemůže sám odebírat oprávnění jiným aplikacím – Android to běžné aplikaci nedovolí. Změnu provedeš v systémovém nastavení.")
        ActionButton(SettingsAction("Otevřít nastavení aplikace", ActionKind.APP_DETAILS, pkg), opened)
        Spacer(Modifier.height(24.dp))
    }
}
