package cz.guardian.android.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.guardian.android.scan.ActionKind
import cz.guardian.android.scan.CheckResult
import cz.guardian.android.scan.MmiCode
import cz.guardian.android.scan.PeopleCategory
import cz.guardian.android.scan.Report
import cz.guardian.android.scan.SettingsAction
import cz.guardian.android.ui.ActionButton
import cz.guardian.android.ui.Actions
import cz.guardian.android.ui.DetailHeader
import cz.guardian.android.ui.Dim
import cz.guardian.android.ui.Dot
import cz.guardian.android.ui.GCard
import cz.guardian.android.ui.GuardianViewModel
import cz.guardian.android.ui.Nav
import cz.guardian.android.ui.Pill
import cz.guardian.android.ui.Route
import cz.guardian.android.ui.SectionTitle
import cz.guardian.android.ui.UiState
import cz.guardian.android.ui.resultColor
import cz.guardian.android.ui.resultWord
import cz.guardian.android.ui.theme.G

/** Které automatické kontroly patří do které kategorie Centra přístupů osob. */
private val AUTO_BY_CATEGORY = mapOf(
    PeopleCategory.LOCATION to listOf("location", "bg_location"),
    PeopleCategory.GOOGLE to emptyList(),
    PeopleCategory.MESSAGING to listOf("notif_listeners", "sms"),
    PeopleCategory.REMOTE to listOf("remote_tools", "accessibility", "device_admin", "vpn", "app_risk", "dev_options"),
    PeopleCategory.PHONE to listOf("sim"),
)

@Composable
fun PeopleScreen(s: UiState, nav: Nav) {
    val r = s.report
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Text("Centrum přístupů třetích osob", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp))
        Dim("Kde může mít jiná osoba přístup k tvé poloze, účtům, zprávám nebo telefonu. Část Guardian ověří sám, část musíš zkontrolovat ručně – aplikace jako Google Maps nebo WhatsApp tyto údaje jiným aplikacím nesdílí.")
        GCard(accent = G.blue) {
            Dim("Guardian nezjistí, KDO konkrétně má přístup, ani identitu osoby podle telefonního čísla. Pomůže ti najít místa, kde přístup existuje, a odebrat ho.")
        }
        Button(onClick = { nav.go(Route.Cleanup) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text("Úklid přístupů – odhlásit všechna cizí zařízení")
        }
        if (r == null) { Dim("Nejprve proběhne kontrola…"); return@Column }
        PeopleCategory.entries.forEach { cat ->
            val auto = AUTO_BY_CATEGORY[cat].orEmpty().mapNotNull { id -> r.results.firstOrNull { it.id == id } }
            val manual = r.guides.filter { it.category == cat }.mapNotNull { g -> r.results.firstOrNull { it.id == g.id } }
            SectionTitle("${cat.letter}. ${cat.label}")
            (manual + auto).forEach { c -> PeopleRow(c) { nav.go(if (c.manual) Route.GuideRoute(c.id) else Route.Check(c.id)) } }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PeopleRow(c: CheckResult, onClick: () -> Unit) {
    GCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(resultColor(c), resultWord(c))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(c.title, fontWeight = FontWeight.SemiBold)
                Dim(c.what)
            }
        }
        Row(Modifier.padding(top = 6.dp)) {
            Pill(if (c.manual) "Ruční kontrola" else "Automaticky", if (c.manual) G.grey else G.blue)
            Spacer(Modifier.width(6.dp))
            Pill(resultWord(c), resultColor(c))
        }
        Text(c.summary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun GuideScreen(s: UiState, id: String, vm: GuardianViewModel, nav: Nav, opened: (SettingsAction) -> Unit) {
    val g = s.report?.guides?.firstOrNull { it.id == id }
    val mark = s.manual[id]
    val ctx = LocalContext.current
    var dialCode by remember { mutableStateOf<MmiCode?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        DetailHeader(g?.title ?: "Ruční kontrola", nav::back)
        if (g == null) { Dim("Návod není k dispozici."); return@Column }
        Row {
            Pill("Ruční kontrola", G.grey); Spacer(Modifier.width(6.dp))
            Pill(when { mark == null -> "Neověřeno"; mark.ok -> "Bez problému"; else -> "Nahlášen problém" },
                when { mark == null -> G.grey; mark.ok -> G.green; else -> G.red })
        }
        mark?.let { Dim("Označeno: ${Report.time(it.ts)}") }
        GCard { Text("Co se kontroluje", fontWeight = FontWeight.SemiBold); Text(g.what, style = MaterialTheme.typography.bodyMedium) }
        GCard(accent = G.blue) { Text("Proč je to důležité", fontWeight = FontWeight.SemiBold); Dim(g.why) }

        SectionTitle("Postup")
        g.steps.forEachIndexed { i, step -> Text("${i + 1}. $step", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp)) }
        g.actions.forEach { ActionButton(it, opened) }
        if (g.actions.any { it.kind == ActionKind.URL }) Dim("Odkaz se otevře v prohlížeči. Guardian sám k internetu přístup nemá.")

        if (g.codes.isNotEmpty()) {
            SectionTitle("Kontrolní kódy")
            Dim("Dostupnost a odpověď závisí na operátorovi a telefonu. Výsledek není důkazem odposlechu ani jeho nepřítomnosti.")
            g.codes.forEach { code ->
                GCard(accent = if (code.changesSettings) G.orange else G.blue) {
                    Text(code.code, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Dim(code.meaning)
                    OutlinedButton(onClick = { dialCode = code }, modifier = Modifier.padding(top = 6.dp)) {
                        Text(if (code.changesSettings) "Připravit kód (mění nastavení)" else "Připravit kód v telefonu")
                    }
                }
            }
        }

        SectionTitle("Pokud najdeš problém")
        g.ifProblem.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }

        SectionTitle("Výsledek tvé kontroly")
        Dim("Guardian výsledek nemůže ověřit – zapíše ho do historie a započítá do skóre.")
        Button(onClick = { vm.setManual(g.id, g.title, true) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) { Text("Zkontrolováno – vše v pořádku") }
        Button(onClick = { vm.setManual(g.id, g.title, false) }, colors = ButtonDefaults.buttonColors(containerColor = G.red),
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) { Text("Našel/našla jsem problém") }
        if (mark != null) TextButton(onClick = { vm.setManual(g.id, g.title, null) }) { Text("Zrušit označení") }
        Spacer(Modifier.height(24.dp))
    }

    dialCode?.let { code ->
        AlertDialog(
            onDismissRequest = { dialCode = null },
            title = { Text("Otevřít telefon s kódem ${code.code}?") },
            text = {
                Text(
                    "Otevře se aplikace Telefon s předvyplněným kódem. Nic se nevytočí automaticky – vytočení musíš potvrdit sám/sama." +
                        if (code.changesSettings) "\n\nPOZOR: tento kód ZMĚNÍ nastavení u operátora – zruší všechna přesměrování včetně hlasové schránky." else ""
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val ok = Actions.open(ctx, SettingsAction("Telefon", ActionKind.DIAL, code.code))
                    if (!ok) android.widget.Toast.makeText(ctx, "Aplikaci Telefon nelze otevřít. Zadej kód ručně.", android.widget.Toast.LENGTH_LONG).show()
                    dialCode = null
                }) { Text("Otevřít telefon") }
            },
            dismissButton = { TextButton(onClick = { dialCode = null }) { Text("Zrušit") } },
        )
    }
}
