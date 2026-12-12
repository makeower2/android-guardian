package cz.guardian.android.ui.screens

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.guardian.android.firewall.AppAccess
import cz.guardian.android.firewall.Firewall
import cz.guardian.android.scan.ActionKind
import cz.guardian.android.scan.Cleanup
import cz.guardian.android.scan.Report
import cz.guardian.android.scan.RiskLevel
import cz.guardian.android.scan.SettingsAction
import cz.guardian.android.scan.Severity
import cz.guardian.android.ui.ActionButton
import cz.guardian.android.ui.AppIcon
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
import cz.guardian.android.ui.theme.G
import cz.guardian.android.watch.SecurityAlertListener

/** Souhrnná karta na domovské obrazovce. */
@Composable
fun ProtectionSummaryCard(s: UiState, nav: Nav) {
    val active = listOf(s.watchRunning || s.watch, s.firewallRunning, s.alertsAccess && !s.alertsPaused, s.cleanupCompletedAt != null).count { it }
    GCard(onClick = { nav.go(Route.Protection) }, accent = if (active >= 3) G.green else if (active > 0) G.orange else G.grey) {
        Text("Aktivní ochrana: $active ze 4", fontWeight = FontWeight.SemiBold)
        StatusLine("Okamžitý dohled", s.watchRunning || s.watch)
        StatusLine("Firewall" + if (s.firewallRunning) " (blokuje ${s.blocked.size})" else "", s.firewallRunning)
        StatusLine("Hlídání přihlášení", s.alertsAccess && !s.alertsPaused)
        StatusLine("Úklid přístupů" + (s.cleanupCompletedAt?.let { " (${Report.time(it)})" } ?: ""), s.cleanupCompletedAt != null)
    }
}

@Composable
private fun StatusLine(label: String, on: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Dot(if (on) G.green else G.grey, if (on) "zapnuto" else "vypnuto", 10.dp)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(if (on) "zapnuto" else "vypnuto", style = MaterialTheme.typography.bodySmall, color = if (on) G.green else G.grey)
    }
}

@Composable
fun ProtectionScreen(s: UiState, vm: GuardianViewModel, nav: Nav, opened: (SettingsAction) -> Unit) {
    val ctx = LocalContext.current
    var confirmWatch by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        DetailHeader("Aktivní ochrana", nav::back)
        Dim("Moduly, které proti sledování zasahují, ne jen hlásí. Každý je dobrovolný a lze ho kdykoli vypnout.")

        // 1) Hlídání přihlášení
        SectionTitle("1. Hlídání nových přihlášení")
        GCard(accent = if (s.alertsAccess && !s.alertsPaused) G.green else G.grey) {
            Text(if (s.alertsAccess) (if (s.alertsPaused) "Pozastaveno" else "Zapnuto") else "Vypnuto", fontWeight = FontWeight.SemiBold)
            Dim("Když Google, WhatsApp, Telegram, Signal nebo Meta oznámí nové přihlášení či propojené zařízení – nebo přijde nevyžádaný ověřovací kód – Guardian okamžitě spustí poplach.")
            Dim("Čte jen oznámení těchto služeb a výchozí SMS aplikace. Text nikam neukládá; do historie zapíše jen „Telegram: nové přihlášení“. Nemá přístup k internetu.")
            Dim("Nezachytí přihlášení, která vznikla dříve – na ta je Úklid přístupů.", Modifier.padding(top = 4.dp))
            if (!s.alertsAccess) {
                Button(onClick = {
                    val cn = ComponentName(ctx, SecurityAlertListener::class.java)
                    val intents = buildList {
                        if (Build.VERSION.SDK_INT >= 30) add(Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, cn.flattenToString()))
                        add(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                    val ok = intents.any { runCatching { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
                    if (ok) vm.leftForSettings("Přístup k oznámením pro hlídání přihlášení")
                }, modifier = Modifier.padding(top = 8.dp)) { Text("Povolit „Guardian – hlídání přihlášení“") }
                if (Build.VERSION.SDK_INT >= 33) {
                    GCard(accent = G.orange) {
                        Text("Je přepínač šedý nebo nejde zapnout?", fontWeight = FontWeight.SemiBold)
                        Dim("Android 13+ to u aplikací instalovaných mimo obchod blokuje. Otevři Informace o aplikaci → ⋮ (vpravo nahoře) → „Povolit omezená nastavení“ a zkus to znovu.")
                        ActionButton(SettingsAction("Informace o aplikaci Guardian", ActionKind.APP_DETAILS), opened)
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Hlídat", modifier = Modifier.weight(1f))
                    Switch(checked = !s.alertsPaused, onCheckedChange = { vm.setAlertsPaused(!it) })
                }
                ActionButton(SettingsAction("Odebrat přístup k oznámením", ActionKind.NOTIF_LISTENERS), opened)
            }
        }

        // 2) Okamžitý dohled
        SectionTitle("2. Okamžitý dohled")
        GCard(accent = if (s.watch) G.green else G.grey) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (s.watch) "Zapnuto" else "Vypnuto", fontWeight = FontWeight.SemiBold)
                    Dim("Do pár sekund zachytí novou aplikaci, zapnutí služby usnadnění, přístupu k oznámením nebo ladění USB – a hned spustí kontrolu, firewall a poplach.")
                }
                Switch(checked = s.watch, onCheckedChange = { if (it) confirmWatch = true else vm.setWatch(false) })
            }
            Dim("Cena: trvalé oznámení v liště (Android ho vyžaduje) a mírně vyšší spotřeba baterie. Správce zařízení a některé změny se stále zachytí až plánovanou kontrolou.")
        }

        // 3) Firewall
        SectionTitle("3. Firewall – blokování odesílání dat a vzdáleného ovládání")
        GCard(onClick = { nav.go(Route.Firewall) }, accent = if (s.firewallRunning) G.green else if (s.firewall.enabled) G.red else G.grey) {
            Text(when {
                s.firewallRunning -> "Zapnuto – blokuje ${s.blocked.size} aplikací"
                s.firewall.enabled -> "Má běžet, ale neběží!"
                else -> "Vypnuto"
            }, fontWeight = FontWeight.SemiBold, color = if (s.firewall.enabled && !s.firewallRunning) G.red else Color.Unspecified)
            Dim("Odřízne od internetu podezřelé aplikace a nástroje pro vzdálený přístup. Spyware pak nemůže odeslat zprávy, hesla ani polohu a telefon nejde ovládat na dálku.")
            TextButton(onClick = { nav.go(Route.Firewall) }) { Text("Otevřít firewall") }
        }

        // 4) Úklid
        SectionTitle("4. Úklid přístupů")
        val total = s.report?.let { r -> Cleanup.applicable(r.assessments.map { it.app.packageName }.toSet()).size } ?: Cleanup.all.size
        GCard(onClick = { nav.go(Route.Cleanup) }, accent = if (s.cleanupCompletedAt != null) G.green else G.orange) {
            Text(s.cleanupCompletedAt?.let { "Dokončeno ${Report.time(it)}" } ?: "Hotovo ${s.cleanupDone.size} z $total kroků", fontWeight = FontWeight.SemiBold)
            Dim("Odhlásí ze všech účtů VŠECHNA ostatní zařízení a změní hesla – i ta přihlášení, která vznikla dávno a nejdou poznat.")
            TextButton(onClick = { nav.go(Route.Cleanup) }) { Text("Spustit průvodce") }
        }

        GCard(accent = G.blue) {
            Text("Co ani aktivní ochrana nezvládne", fontWeight = FontWeight.SemiBold)
            listOf(
                "Zablokovat odeslání SMS jinou aplikací nebo přesměrování hovorů u operátora – Android to běžné aplikaci nedovolí. Guardian takové aplikace označí a nevyžádané kódy zachytí.",
                "Sám odinstalovat aplikaci nebo jí odebrat oprávnění – potvrzení musíš dát ty.",
                "Odhalit spyware zneužívající zranitelnosti systému.",
                "Zabránit útočníkovi s tvým odemčeným telefonem v ruce ochranu vypnout – Guardian to ale zaznamená a ohlásí.",
            ).forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (confirmWatch) AlertDialog(
        onDismissRequest = { confirmWatch = false },
        title = { Text("Zapnout okamžitý dohled?") },
        text = { Text("Guardian poběží trvale na pozadí s oznámením v liště. Při instalaci aplikace nebo změně citlivého nastavení hned spustí kontrolu. Nic neodesílá.") },
        confirmButton = { TextButton(onClick = { confirmWatch = false; vm.setWatch(true) }) { Text("Zapnout") } },
        dismissButton = { TextButton(onClick = { confirmWatch = false }) { Text("Zrušit") } },
    )
}

@Composable
fun FirewallScreen(s: UiState, vm: GuardianViewModel, nav: Nav, opened: (SettingsAction) -> Unit) {
    val ctx = LocalContext.current
    var explain by remember { mutableStateOf(false) }
    var showSystem by rememberSaveable { mutableStateOf(false) }
    var resetFor by remember { mutableStateOf<Pair<String, String>?>(null) }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) vm.firewallStart()
        else Toast.makeText(ctx, "Bez souhlasu se VPN nelze firewall zapnout.", Toast.LENGTH_LONG).show()
    }
    val fw = s.firewall
    val apps = s.report?.assessments.orEmpty()
        .filter { showSystem || !it.app.isSystem }
        .sortedWith(compareByDescending<cz.guardian.android.scan.AppAssessment> { it.app.packageName in s.blocked }
            .thenByDescending { it.level.ordinal }.thenBy { it.app.label.lowercase() })

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            DetailHeader("Firewall", nav::back)
            GCard(accent = if (s.firewallRunning) G.green else if (fw.enabled) G.red else G.grey) {
                Text(when {
                    s.firewallRunning -> "Zapnuto – internet odříznut ${s.blocked.size} aplikacím"
                    fw.enabled -> "Firewall má běžet, ale neběží (vypnut systémem nebo jinou VPN)"
                    else -> "Vypnuto"
                }, fontWeight = FontWeight.SemiBold)
                if (!s.firewallRunning) Button(onClick = { explain = true }, modifier = Modifier.padding(top = 8.dp)) {
                    Text(if (fw.enabled) "Znovu zapnout" else "Zapnout firewall")
                } else OutlinedButton(onClick = { vm.firewallStop() }, modifier = Modifier.padding(top = 8.dp)) { Text("Vypnout firewall") }
                if (s.firewallRunning) {
                    Dim("Doporučení: v nastavení VPN zapni pro Guardian „Trvalá VPN“, aby se firewall sám obnovil po restartu.")
                    ActionButton(SettingsAction("Nastavení VPN", ActionKind.VPN), opened)
                }
            }

            SectionTitle("Automatická pravidla")
            RuleSwitch("Blokovat podezřelé aplikace", "Aplikace hodnocené jako „Podezřelá konfigurace“.", fw.autoSuspicious) { vm.firewallFlag("auto_suspicious", it, "Blokovat podezřelé") }
            RuleSwitch("Blokovat vzdálený přístup", "TeamViewer, AnyDesk, AirDroid, RustDesk a další – zabrání ovládání telefonu na dálku.", fw.blockRemote) { vm.firewallFlag("block_remote", it, "Blokovat vzdálený přístup") }
            RuleSwitch("Karanténa nových aplikací", "Každá nově nainstalovaná aplikace bude bez internetu, dokud ji neschválíš.", fw.quarantineNew) { vm.firewallFlag("quarantine_new", it, "Karanténa nových aplikací") }
            RuleSwitch("Režim uzamčení", "Internet jen pro systémové a tebou schválené aplikace. Pro situace, kdy máš podezření, ale nevíš na co.", fw.lockdown, G.orange) { vm.firewallFlag("lockdown", it, "Režim uzamčení") }

            GCard(accent = G.blue) {
                Text("Omezení", fontWeight = FontWeight.SemiBold)
                listOf(
                    "Současně může běžet jen jedna VPN. Zapnutím jiné VPN se firewall vypne – Guardian tě upozorní.",
                    "Blokuje internet, ne SMS. Odesílání SMS jinou aplikací zablokovat nelze.",
                    "Zablokovaná aplikace může data sbírat a odeslat je, až ji odblokuješ. Podezřelé aplikace proto raději odinstaluj.",
                    "Systémové aplikace se automaticky neblokují (hrozilo by rozbití telefonu).",
                    "Obsah komunikace Guardian nečte ani nepřeposílá.",
                ).forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Aplikace")
                Spacer(Modifier.weight(1f))
                Dim("Systémové"); Spacer(Modifier.width(6.dp))
                Switch(checked = showSystem, onCheckedChange = { showSystem = it })
            }
            if (s.report == null) Dim("Seznam bude k dispozici po první kontrole.")
        }
        items(apps, key = { it.app.packageName }) { a ->
            val pkg = a.app.packageName
            val reason = s.blocked[pkg]
            val custom = pkg in fw.manualBlocked || pkg in fw.allowed
            GCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(pkg, 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.app.label, fontWeight = FontWeight.SemiBold)
                        Dim(reason?.label ?: if (pkg in fw.allowed) "Schváleno tebou" else "Internet povolen")
                        if (a.level == RiskLevel.SUSPICIOUS || a.level == RiskLevel.UNUSUAL) Pill(a.level.label, levelColor(a.level))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Switch(checked = reason == null, onCheckedChange = { allow ->
                            if (allow) resetFor = pkg to a.app.label else vm.setAppBlocked(pkg, a.app.label, true)
                        })
                        Dim(if (reason == null) "internet" else "blokováno")
                    }
                }
                if (custom) TextButton(onClick = { vm.resetAppRule(pkg, a.app.label) }) { Text("Vrátit na automatické pravidlo") }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    resetFor?.let { (pkg, label) ->
        ResetBeforeUnblockDialog(pkg, label, opened,
            onUnblock = { vm.setAppBlocked(pkg, label, false); resetFor = null },
            onDismiss = { resetFor = null })
    }

    if (explain) AlertDialog(
        onDismissRequest = { explain = false },
        title = { Text("Zapnout firewall?") },
        text = {
            Text("Guardian vytvoří místní VPN, do které pošle jen blokované aplikace, a jejich data zahodí. Ostatní aplikace jdou na internet normálně. " +
                "Nic se neodesílá na žádný server a obsah komunikace se nečte.\n\nPokud používáš jinou VPN (firemní, soukromou), firewall ji vypne – obě najednou běžet nemohou.\n\nAndroid se teď zeptá na souhlas s VPN.")
        },
        confirmButton = {
            TextButton(onClick = {
                explain = false
                val i = Firewall.consentIntent(ctx)
                if (i == null) vm.firewallStart() else consent.launch(i)
            }) { Text("Rozumím, zapnout") }
        },
        dismissButton = { TextButton(onClick = { explain = false }) { Text("Zrušit") } },
    )
}

@Composable
private fun RuleSwitch(title: String, desc: String, checked: Boolean, accent: Color? = null, onChange: (Boolean) -> Unit) {
    GCard(accent = accent) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.SemiBold); Dim(desc) }
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}

@Composable
fun CleanupScreen(s: UiState, vm: GuardianViewModel, nav: Nav, opened: (SettingsAction) -> Unit) {
    val r = s.report
    var override by rememberSaveable { mutableStateOf(false) }
    val installed = r?.assessments?.map { it.app.packageName }?.toSet().orEmpty()
    val steps = Cleanup.applicable(installed)
    val blockers = r?.results.orEmpty()
        .filter { it.id in setOf("accessibility", "device_admin", "app_risk", "dev_options", "remote_tools") }
        .flatMap { it.findings }
        .filter { it.severity.ordinal >= Severity.MEDIUM.ordinal }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        DetailHeader("Úklid přístupů", nav::back)
        Dim("Místo hledání cizích přihlášení odhlásíš VŠECHNA ostatní zařízení a změníš hesla. Tak ztratí přístup i ten, kdo je přihlášený dávno a v seznamu ho nepoznáš.")
        s.cleanupCompletedAt?.let {
            GCard(accent = G.green) {
                Text("Poslední úklid dokončen ${Report.time(it)}", fontWeight = FontWeight.SemiBold)
                Dim("Guardian připomene opakování za ${Cleanup.REMINDER_DAYS} dní.")
                TextButton(onClick = { vm.restartCleanup() }) { Text("Začít nový úklid") }
            }
        }

        SectionTitle("Krok 0: Je telefon čistý?")
        if (r == null) Dim("Nejprve proběhne kontrola telefonu…")
        else if (blockers.isEmpty()) GCard(accent = G.green) {
            Text("V telefonu nebylo nalezeno nic, co by mohlo odposlouchávat nová hesla.", fontWeight = FontWeight.SemiBold)
            Dim("Stav k ${Report.time(r.ts)}. Pokročilý spyware nelze vyloučit – máš-li silné podezření, měň hesla z jiného zařízení.")
        } else GCard(accent = G.red) {
            Text("Nejdřív vyřeš tyto nálezy", fontWeight = FontWeight.SemiBold, color = G.red)
            Dim("Aplikace se službou usnadnění nebo s právy správce může vidět, co píšeš. Nové heslo zadané v tomto telefonu by mohl získat i útočník.")
            blockers.take(8).forEach { f ->
                Text("• ${f.title}", style = MaterialTheme.typography.bodyMedium)
                f.packageName?.let { pkg -> TextButton(onClick = { nav.go(Route.App(pkg)) }) { Text("Prověřit aplikaci") } }
            }
            Row(verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.toggleable(value = override, role = Role.Checkbox, onValueChange = { override = it })) {
                Checkbox(checked = override, onCheckedChange = null)
                Text("Nálezy znám / hesla budu měnit z jiného zařízení", style = MaterialTheme.typography.bodySmall)
            }
        }

        val unlocked = r != null && (blockers.isEmpty() || override)
        SectionTitle("Kroky (${steps.count { it.id in s.cleanupDone }} z ${steps.size} hotovo)")
        var group = ""
        steps.forEach { st ->
            if (st.group != group) { group = st.group; Text(group, style = MaterialTheme.typography.labelLarge, color = G.textDim, modifier = Modifier.padding(top = 8.dp)) }
            val done = st.id in s.cleanupDone
            GCard(accent = if (done) G.green else if (unlocked) G.orange else G.grey) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = done, enabled = unlocked, onCheckedChange = { vm.setCleanupStep(st.id, st.title, it) })
                    Text(st.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                }
                if (unlocked && !done) {
                    Dim(st.why)
                    st.steps.forEachIndexed { i, t -> Text("${i + 1}. $t", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp)) }
                    st.actions.forEach { ActionButton(it, opened) }
                }
                s.cleanupDone[st.id]?.let { Dim("Hotovo ${Report.time(it)}") }
            }
        }
        if (unlocked) {
            val allDone = steps.all { it.id in s.cleanupDone }
            Button(onClick = { vm.finishCleanup(); nav.back() }, enabled = allDone,
                colors = ButtonDefaults.buttonColors(containerColor = G.green), modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text(if (allDone) "Dokončit úklid" else "Dokonči všechny kroky")
            }
            if (allDone && !s.alertsAccess) Dim("Další krok: zapni „Hlídání nových přihlášení“, ať o každém dalším přihlášení víš hned.")
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * Před odblokováním: aplikace mohla během blokace sbírat data (nahrávky, zprávy, polohu)
 * a po obnovení internetu by je odeslala. Guardian vede uživatele k vymazání dat
 * a odebrání oprávnění a odebrání oprávnění sám ověří.
 */
@Composable
private fun ResetBeforeUnblockDialog(pkg: String, label: String, opened: (SettingsAction) -> Unit, onUnblock: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    LifecycleResumeEffect(pkg) { tick++; onPauseOrDispose { } }
    val installed = remember(tick) { AppAccess.isInstalled(ctx, pkg) }
    val residual = remember(tick) { AppAccess.residual(ctx, pkg) }
    var dataCleared by rememberSaveable(pkg) { mutableStateOf(false) }
    var force by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Vyčistit „$label“ před odblokováním") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (!installed) {
                    Text("Aplikace už není nainstalovaná – není co čistit.", color = G.green)
                    return@Column
                }
                Text("Během blokace mohla aplikace data dál sbírat (nahrávky, zprávy, polohu) a po povolení internetu by je odeslala. Proto ji nejdřív vyčisti:", style = MaterialTheme.typography.bodySmall)
                Text("1. Úložiště → Vymazat data (Vymazat vše)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                Text("2. Oprávnění → u každého zvol Nepovolit", style = MaterialTheme.typography.bodySmall)
                Text("3. Vrať se sem – Guardian oprávnění zkontroluje", style = MaterialTheme.typography.bodySmall)
                ActionButton(SettingsAction("Otevřít nastavení aplikace", ActionKind.APP_DETAILS, pkg), opened)

                Text("Stále povoleno:", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                if (residual.isEmpty()) Text("nic – oprávnění jsou odebrána ✓", color = G.green, style = MaterialTheme.typography.bodySmall)
                else residual.forEach { Text("• $it", color = G.red, style = MaterialTheme.typography.bodySmall) }

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)
                    .toggleable(value = dataCleared, role = Role.Checkbox, onValueChange = { dataCleared = it })) {
                    Checkbox(checked = dataCleared, onCheckedChange = null)
                    Text("Data aplikace jsem vymazal(a)", style = MaterialTheme.typography.bodySmall)
                }
                Dim("Vymazání dat Guardian ověřit neumí – Android to běžné aplikaci nedovolí. Nejjistější je aplikaci odinstalovat a znovu stáhnout z obchodu.")
                if (force) Text("Odblokuješ bez vyčištění. Data nasbíraná během blokace může aplikace hned odeslat.", color = G.orange, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = {
            val clean = !installed || (residual.isEmpty() && dataCleared)
            TextButton(onClick = onUnblock, enabled = clean || force) { Text(if (clean) "Odblokovat" else "Odblokovat i tak") }
        },
        dismissButton = {
            Row {
                if (installed && !force && !(residual.isEmpty() && dataCleared)) TextButton(onClick = { force = true }) { Text("Bez čištění…") }
                TextButton(onClick = onDismiss) { Text("Nechat blokované") }
            }
        },
    )
}
