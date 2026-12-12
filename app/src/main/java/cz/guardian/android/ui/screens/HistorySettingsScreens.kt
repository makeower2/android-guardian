package cz.guardian.android.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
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
import cz.guardian.android.BuildConfigInfo
import cz.guardian.android.data.Prefs
import cz.guardian.android.scan.ActionKind
import cz.guardian.android.scan.Report
import cz.guardian.android.scan.SettingsAction
import cz.guardian.android.ui.ActionButton
import cz.guardian.android.ui.Dim
import cz.guardian.android.ui.GCard
import cz.guardian.android.ui.GuardianViewModel
import cz.guardian.android.ui.Pill
import cz.guardian.android.ui.SectionTitle
import cz.guardian.android.ui.UiState
import cz.guardian.android.ui.severityColor
import cz.guardian.android.ui.theme.G
import cz.guardian.android.work.Notifier

@Composable
fun HistoryScreen(s: UiState, vm: GuardianViewModel) {
    val ctx = LocalContext.current
    var confirmShare by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) vm.exportTo(uri)
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            Text("Historie a protokol", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp))
            Dim("Historie je uložena pouze v tomto telefonu. Nikam se neodesílá.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                OutlinedButton(onClick = { exportLauncher.launch("guardian-report.txt") }) { Text("Exportovat") }
                OutlinedButton(onClick = { confirmShare = true }) { Text("Sdílet") }
                OutlinedButton(onClick = { confirmClear = true }) { Text("Smazat") }
            }
            if (s.events.isEmpty()) Dim("Zatím žádné události.")
        }
        items(s.events, key = { it.id }) { e ->
            GCard(accent = severityColor(e.severity)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(e.type, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Pill(e.severity.label, severityColor(e.severity))
                }
                Dim("${Report.time(e.ts)} · zdroj: ${e.source}")
                Text(e.result, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                if (e.recommendation.isNotBlank()) Dim("Doporučení: ${e.recommendation}")
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (confirmShare) AlertDialog(
        onDismissRequest = { confirmShare = false },
        title = { Text("Sdílet report?") },
        text = { Text("Report obsahuje model telefonu, výsledky kontrol a názvy aplikací. Neobsahuje zprávy ani hesla. Po potvrzení si vybereš, komu ho pošleš – tím data opustí telefon.") },
        confirmButton = {
            TextButton(onClick = {
                confirmShare = false
                vm.reportShared()
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "Android Guardian – report")
                    .putExtra(Intent.EXTRA_TEXT, vm.reportText())
                ctx.startActivity(Intent.createChooser(send, "Sdílet report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text("Rozumím, sdílet") }
        },
        dismissButton = { TextButton(onClick = { confirmShare = false }) { Text("Zrušit") } },
    )
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Smazat historii?") },
        text = { Text("Smaže se celý protokol událostí. Výsledky poslední kontroly zůstanou.") },
        confirmButton = { TextButton(onClick = { confirmClear = false; vm.clearHistory() }) { Text("Smazat") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Zrušit") } },
    )
}

@Composable
fun SettingsScreen(s: UiState, vm: GuardianViewModel, opened: (SettingsAction) -> Unit) {
    val ctx = LocalContext.current
    var confirmWipe by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Text("Nastavení", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp))

        SectionTitle("Aktualizace")
        UpdateCard(s, vm)

        SectionTitle("Automatický dohled")
        GCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Plánované kontroly", fontWeight = FontWeight.SemiBold)
                    Dim("Probíhají lokálně na pozadí.")
                }
                Switch(checked = s.monitoring, onCheckedChange = vm::setMonitoring)
            }
        }
        Prefs.Mode.entries.forEach { m ->
            GCard(modifier = Modifier.selectable(selected = s.mode == m, onClick = { vm.setMode(m) })) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = s.mode == m, onClick = { vm.setMode(m) })
                    Column {
                        Text(m.label + if (m == Prefs.Mode.ELEVATED) " (výchozí)" else "", fontWeight = FontWeight.SemiBold)
                        Dim(m.description)
                    }
                }
            }
        }
        GCard(accent = G.orange) {
            Text("Důležité omezení", fontWeight = FontWeight.SemiBold)
            Dim("Android nezaručuje přesné intervaly ani nepřetržité sledování. Plánovanou kontrolu může odložit úspora baterie, režim spánku nebo pravidla výrobce. Guardian není antivirus s trvale běžící ochranou.")
            s.report?.device?.backgroundAction?.let { ActionButton(it, opened) }
        }
        GCard {
            Text("Upozornění: " + if (Notifier.canNotify(ctx)) "povolena" else "vypnuta", fontWeight = FontWeight.SemiBold)
            ActionButton(SettingsAction("Nastavení upozornění Guardianu", ActionKind.APP_NOTIFICATIONS), opened)
        }

        SectionTitle("Oprávnění, která Guardian používá")
        PermRow("Přehled všech aplikací (QUERY_ALL_PACKAGES)", "Bez něj by Android 11+ ukázal jen zlomek aplikací a kontrola by byla nepravdivá. Uděluje se při instalaci.")
        PermRow("Stav sítě (ACCESS_NETWORK_STATE)", "Pouze zjištění, zda je aktivní VPN. Obsah provozu nečte.")
        PermRow("Upozornění (POST_NOTIFICATIONS)", "Volitelné. Jen pro hlášení nových nálezů." + if (Build.VERSION.SDK_INT < 33) " Na této verzi Androidu se uděluje automaticky." else "")
        PermRow("Spouštění po restartu (RECEIVE_BOOT_COMPLETED)", "Obnoví plánované kontroly, okamžitý dohled a firewall po restartu telefonu.")
        PermRow("Služba v popředí (FOREGROUND_SERVICE)", "Jen pokud zapneš Okamžitý dohled. Vždy s viditelným oznámením.")
        PermRow("VPN (BIND_VPN_SERVICE)", "Jen pokud zapneš Firewall. Do VPN jdou pouze blokované aplikace a jejich data se zahazují.")
        PermRow("Přístup k oznámením (volitelný)", "Jen pokud zapneš Hlídání přihlášení. Čte pouze oznámení Googlu, WhatsAppu, Telegramu, Signalu, Mety a SMS aplikace; text neukládá.")
        PermRow("Internet (INTERNET) – jen pro aktualizace", "Jediný dotaz na soubor s číslem verze v repozitáři projektu na GitHubu, a to jen když klepneš na „Zkontrolovat“ nebo zapneš automatickou kontrolu. Neodesílá žádné údaje o tobě ani o telefonu – GitHub uvidí jen IP adresu a čas.")
        GCard(accent = G.green) {
            Text("Guardian nic neodesílá", fontWeight = FontWeight.SemiBold)
            Dim("Internet používá výhradně ke kontrole čísla nejnovější verze. Výsledky kontrol, historie, údaje identity ani obsah oznámení telefon neopouštějí. Neobsahuje reklamy ani analytiku. Nepoužívá polohu, mikrofon ani kameru a nečte SMS. Oznámení čte jen tehdy, když sám/sama zapneš hlídání přihlášení.")
        }

        SectionTitle("Data")
        Dim("Všechna data jsou jen v tomto telefonu, v soukromém úložišti aplikace, a nezálohují se do cloudu.")
        Button(onClick = { confirmWipe = true }, colors = ButtonDefaults.buttonColors(containerColor = G.red), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text("Smazat všechna data Guardianu")
        }

        SectionTitle("O aplikaci")
        Dim("Android Guardian ${BuildConfigInfo.versionName(ctx)} · open-source knihovny: AndroidX, Jetpack Compose, Material 3, WorkManager (Apache 2.0), Kotlin (Apache 2.0).")
        Spacer(Modifier.height(24.dp))
    }
    if (confirmWipe) AlertDialog(
        onDismissRequest = { confirmWipe = false },
        title = { Text("Smazat všechna data?") },
        text = { Text("Smaže se historie, výsledky ručních kontrol, snímek aplikací i nastavení. Plánované kontroly se zastaví. Akci nelze vrátit.") },
        confirmButton = { TextButton(onClick = { confirmWipe = false; vm.wipeAll() }) { Text("Smazat vše") } },
        dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Zrušit") } },
    )
}

@Composable
private fun PermRow(title: String, why: String) {
    GCard { Text(title, fontWeight = FontWeight.SemiBold); Dim(why) }
}

@Composable
fun OnboardingScreen(onStart: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text("ANDROID GUARDIAN", style = MaterialTheme.typography.headlineMedium, color = G.green, fontWeight = FontWeight.Bold)
        Text("Kontrola, zda k tvému telefonu, poloze a účtům nemá přístup jiná osoba.", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 12.dp))
        GCard(accent = G.green) {
            Text("Co Guardian dělá", fontWeight = FontWeight.SemiBold)
            listOf(
                "Zjistí model telefonu a verzi Androidu a podle toho určí, které kontroly jsou možné.",
                "Projde oprávnění aplikací: poloha, mikrofon, kamera, SMS, oznámení.",
                "Najde služby usnadnění, správce zařízení, VPN a nástroje pro vzdálený přístup.",
                "Provede tě ručními kontrolami tam, kam běžná aplikace nevidí (Google Maps, účet Google, WhatsApp, přesměrování hovorů).",
            ).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        }
        GCard(accent = G.orange) {
            Text("Co Guardian NEDOKÁŽE", fontWeight = FontWeight.SemiBold)
            listOf(
                "Odhalit veškerý spyware – pokročilý spyware může být pro běžnou aplikaci neviditelný.",
                "Zjistit, kdo konkrétně tě sleduje, ani identitu osoby podle čísla.",
                "Sám odebírat oprávnění jiným aplikacím – to uděláš v nastavení.",
                "Nepřetržitě sledovat činnost ostatních aplikací.",
            ).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        }
        GCard(accent = G.blue) {
            Text("Soukromí", fontWeight = FontWeight.SemiBold)
            Dim("Vše probíhá v telefonu. Aplikace nečte zprávy ani oznámení a nic o tobě neodesílá. Internet používá jen ke kontrole aktualizací, a to až když ji zapneš.")
        }
        GCard(accent = G.red) {
            Text("Pokud tě někdo ohrožuje", fontWeight = FontWeight.SemiBold)
            Dim("Náhlé odstranění sledovací aplikace si může všimnout ten, kdo ji nainstaloval. Pokud se bojíš o své bezpečí, poraď se nejdřív s odborníky (v ČR např. linka pomoci obětem nebo Policie ČR – 158).")
        }
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) { Text("Rozumím, spustit první kontrolu") }
    }
}

@Composable
private fun UpdateCard(s: UiState, vm: GuardianViewModel) {
    val ctx = LocalContext.current
    var explain by remember { mutableStateOf(false) }
    val info = s.updateInfo
    val newer = info != null && cz.guardian.android.update.Updater.isNewer(info)
    GCard(accent = if (newer) G.orange else null) {
        Text("Nainstalovaná verze: ${BuildConfigInfo.versionName(ctx)}", fontWeight = FontWeight.SemiBold)
        when {
            s.updateChecking -> Dim("Zjišťuji nejnovější verzi…")
            s.updateError != null -> Text(s.updateError, color = G.orange, style = MaterialTheme.typography.bodySmall)
            newer -> {
                Text("K dispozici je verze ${info!!.versionName}", color = G.orange, fontWeight = FontWeight.SemiBold)
                if (info.notes.isNotBlank()) Dim(info.notes)
                Button(onClick = {
                    cz.guardian.android.ui.Actions.open(ctx, SettingsAction("Stáhnout", ActionKind.URL, cz.guardian.android.update.Updater.DOWNLOAD_URL))
                }) { Text("Stáhnout v prohlížeči") }
                Dim("Po stažení otevři soubor a zvol Aktualizovat. Android aktualizaci přijme jen se stejným podpisem – podvržené APK se přes Guardian nenainstaluje. Povolení instalace z prohlížeče pak zase vypni.")
            }
            info != null -> Dim("Máš nejnovější verzi.")
        }
        if (s.updateCheckedAt > 0) Dim("Naposledy zkontrolováno ${cz.guardian.android.scan.Report.time(s.updateCheckedAt)}")
        TextButton(onClick = { if (s.updateAuto || s.updateCheckedAt > 0) vm.checkUpdate() else explain = true }, enabled = !s.updateChecking) { Text("Zkontrolovat aktualizace") }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Kontrolovat automaticky", fontWeight = FontWeight.SemiBold)
                Dim("Nejvýš jednou denně, během plánované kontroly. Při nové verzi přijde upozornění.")
            }
            Switch(checked = s.updateAuto, onCheckedChange = { vm.setUpdateAuto(it) })
        }
    }
    if (explain) AlertDialog(
        onDismissRequest = { explain = false },
        title = { Text("Zkontrolovat aktualizace?") },
        text = { Text("Guardian stáhne malý soubor s číslem nejnovější verze z GitHubu (raw.githubusercontent.com). Neodesílá žádné tvé údaje; GitHub uvidí jen IP adresu a čas dotazu. Toto je jediné použití internetu v aplikaci.") },
        confirmButton = { TextButton(onClick = { explain = false; vm.checkUpdate() }) { Text("Zkontrolovat") } },
        dismissButton = { TextButton(onClick = { explain = false }) { Text("Zrušit") } },
    )
}
