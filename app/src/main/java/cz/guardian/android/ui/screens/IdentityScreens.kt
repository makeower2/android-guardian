@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package cz.guardian.android.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cz.guardian.android.identity.Catalog
import cz.guardian.android.identity.Engine
import cz.guardian.android.identity.FindingCategory
import cz.guardian.android.identity.FindingStatus
import cz.guardian.android.identity.IdFinding
import cz.guardian.android.identity.IdItem
import cz.guardian.android.identity.IdLevel
import cz.guardian.android.identity.IdRequest
import cz.guardian.android.identity.IdSummary
import cz.guardian.android.identity.IdType
import cz.guardian.android.identity.IdentityScore
import cz.guardian.android.identity.PeopleService
import cz.guardian.android.identity.Queries
import cz.guardian.android.identity.Relevance
import cz.guardian.android.identity.RemovalOption
import cz.guardian.android.identity.RequestStatus
import cz.guardian.android.identity.RequestType
import cz.guardian.android.identity.ServiceKind
import cz.guardian.android.identity.Templates
import cz.guardian.android.identity.Variants
import cz.guardian.android.scan.ActionKind
import cz.guardian.android.scan.Report
import cz.guardian.android.scan.SettingsAction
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
import cz.guardian.android.ui.theme.G

// ---------------------------------------------------------------------------
// Pomocné funkce
// ---------------------------------------------------------------------------

fun idLevelColor(l: IdLevel?): Color = when (l) {
    IdLevel.OK -> G.green
    IdLevel.ATTENTION -> G.orange
    IdLevel.RISK -> G.red
    else -> G.grey
}

private fun openUrl(ctx: Context, url: String) = Actions.open(ctx, SettingsAction("Odkaz", ActionKind.URL, url))

private fun relevanceColor(r: Relevance) = when (r) { Relevance.RELEVANT -> G.red; Relevance.IRRELEVANT -> G.grey; Relevance.UNKNOWN -> G.orange }

private fun requestColor(q: IdRequest, now: Long) = when {
    q.status == RequestStatus.DONE -> G.green
    q.status == RequestStatus.REJECTED -> G.red
    q.followUpTs != null && now > q.followUpTs && q.status == RequestStatus.SENT -> G.red
    q.status == RequestStatus.DRAFT -> G.grey
    else -> G.orange
}

@Composable
private fun Bullet(text: String, color: Color = Color.Unspecified) =
    Text("• $text", style = MaterialTheme.typography.bodySmall, color = color, modifier = Modifier.padding(top = 2.dp))

@Composable
private fun MenuCard(title: String, subtitle: String, accent: Color? = null, onClick: () -> Unit) {
    GCard(onClick = onClick, accent = accent) {
        Text(title, fontWeight = FontWeight.SemiBold)
        Dim(subtitle)
    }
}

// ---------------------------------------------------------------------------
// Karta na Domů (oblast B)
// ---------------------------------------------------------------------------

@Composable
fun IdentitySummaryCard(s: UiState, onOpen: () -> Unit) {
    val sum = s.id.summary
    GCard(onClick = onOpen, accent = idLevelColor(sum?.level)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(idLevelColor(sum?.level), sum?.level?.label ?: "Nezačato", 12.dp)
            Spacer(Modifier.width(8.dp))
            Text("Stav: " + (if (!s.id.consent) "Nezačato" else sum?.level?.label ?: "–"), fontWeight = FontWeight.SemiBold)
        }
        if (s.id.consent && sum != null) IdNumbers(sum)
        else Dim("Zjisti, kde se na internetu objevuje tvé číslo, e-mail nebo jméno, a požádej o jejich odstranění.")
        Dim("Hodnocení identity je samostatné – nezapočítává se do skóre telefonu.")
    }
}

@Composable
private fun IdNumbers(sum: IdSummary) {
    Text("Prověřeno ${sum.searchedItems} z ${sum.items} údajů · poslední kontrola: ${sum.lastSearch?.let { Report.time(it) } ?: "zatím žádná"}",
        style = MaterialTheme.typography.bodySmall)
    Text("Otevřené relevantní nálezy: ${sum.openRelevant} · neposouzené: ${sum.unreviewed}", style = MaterialTheme.typography.bodySmall)
    Text("Žádosti čekající na odpověď: ${sum.pendingRequests}" + if (sum.overdueRequests > 0) " · po lhůtě: ${sum.overdueRequests}" else "",
        style = MaterialTheme.typography.bodySmall, color = if (sum.overdueRequests > 0) G.red else Color.Unspecified)
}

// ---------------------------------------------------------------------------
// Hlavní obrazovka modulu (záložka Identita)
// ---------------------------------------------------------------------------

@Composable
fun IdentityScreen(s: UiState, vm: GuardianViewModel, nav: Nav) {
    var own by rememberSaveable { mutableStateOf(false) }
    var confirmWipe by remember { mutableStateOf(false) }
    val id = s.id
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Text("Ochrana digitální identity", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp))
        Dim("Zjisti, jaké tvé osobní údaje mohou cizí lidé najít na internetu, a jak je odstranit.")

        if (!id.consent) {
            GCard(accent = G.blue) {
                Text("Jak modul funguje", fontWeight = FontWeight.SemiBold)
                Bullet("Tvé údaje (číslo, e-mail, jméno) zůstávají jen v tomto telefonu.")
                Bullet("Guardian sám internet neprohledává. Připraví přesné dotazy a otevře je v tvém prohlížeči – dotaz tak dostane jen vyhledávač, který zvolíš.")
                Bullet("Co najdeš, uložíš jako nález (v prohlížeči Sdílet → Guardian). Guardian vysvětlí rizika a připraví žádost o odstranění.")
                Bullet("Žádosti nikdy neodesílá sám. Vždy je odešleš ty.")
                Bullet("Bezplatně nelze automaticky hlídat celý internet. Guardian tvrdí jen to, co jsi skutečně našel/našla.")
            }
            GCard(accent = G.orange) {
                Text("Pouze pro vlastní údaje", fontWeight = FontWeight.SemiBold)
                Dim("Modul slouží k ochraně tvé identity. Vyhledávání a profilování jiných lidí bez jejich souhlasu může být protiprávní.")
                Row(verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.toggleable(value = own, role = Role.Checkbox, onValueChange = { own = it })) {
                    Checkbox(checked = own, onCheckedChange = null)
                    Text("Budu prověřovat pouze své vlastní údaje", style = MaterialTheme.typography.bodyMedium)
                }
                Button(onClick = { vm.idAcceptConsent() }, enabled = own, modifier = Modifier.fillMaxWidth()) { Text("Začít") }
            }
            Spacer(Modifier.height(24.dp))
            return@Column
        }

        GCard(accent = idLevelColor(id.summary?.level)) {
            Text("Stav: ${id.summary?.level?.label ?: "–"}", fontWeight = FontWeight.SemiBold, color = idLevelColor(id.summary?.level))
            id.summary?.let { IdNumbers(it); it.reasons.forEach { r -> Bullet(r) } }
        }

        MenuCard("Moje údaje (${id.items.size})", "Číslo, e-mail, jméno a další údaje, které chceš hlídat.",
            if (id.items.isEmpty()) G.orange else null) { nav.go(Route.IdItems) }
        MenuCard("Zkontrolovat moje telefonní číslo", "Celý web, weby pro vyhledávání osob, katalogy, „kdo volal“.") { nav.go(Route.IdSearch(IdType.PHONE)) }
        MenuCard("Zkontrolovat můj e-mail", "Veřejný výskyt, úniky dat, doporučení k zabezpečení účtů.") { nav.go(Route.IdSearch(IdType.EMAIL)) }
        MenuCard("Najít moje veřejné údaje", "Jméno a příjmení a další údaje: profily, katalogy, dokumenty.") { nav.go(Route.IdSearch(IdType.NAME)) }
        val open = id.findings.count { it.relevance != Relevance.IRRELEVANT && it.status != FindingStatus.RESOLVED }
        MenuCard("Kde se objevují moje informace ($open)", "Uložené nálezy rozdělené podle kategorií.", if (open > 0) G.orange else null) { nav.go(Route.IdFindings) }
        MenuCard("Služby typu ClarityCheck", "Katalog služeb pro vyhledávání osob a kde žádat o odstranění.") { nav.go(Route.IdCatalog) }
        val pending = id.requests.count { it.status == RequestStatus.SENT || it.status == RequestStatus.ANSWERED || it.status == RequestStatus.DRAFT }
        MenuCard("Jak odstranit moje údaje ($pending)", "Žádosti o výmaz, opravu nebo vyřazení z vyhledávače a jejich evidence.") { nav.go(Route.IdRequests) }
        MenuCard("Historie kontrol", "Předchozí kontroly a přehled změn.") { nav.go(Route.IdHistory) }

        GCard(accent = G.blue) {
            Text("Bezplatné automatické hlídání: Google „Výsledky o vás“", fontWeight = FontWeight.SemiBold)
            Dim("Google umí upozornit, když se ve výsledcích objeví tvé číslo, e-mail nebo adresa, a nabídne žádost o odstranění. Upozornění posílá Google, ne Guardian. Dostupnost v Česku ověř.")
            TextButton(onClick = { Catalog.byId("google_rav")?.let { nav.go(Route.IdService(it.id)) } }) { Text("Podrobnosti") }
        }

        SectionTitle("Nastavení modulu")
        GCard {
            Text("Výchozí vyhledávač", fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Engine.entries.forEach { e -> FilterChip(selected = id.engine == e, onClick = { vm.idSetEngine(e) }, label = { Text(e.label) }) }
            }
            Text("Připomenout novou kontrolu po", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(30, 90, 180).forEach { d -> FilterChip(selected = id.reminderDays == d, onClick = { vm.idSetReminderDays(d) }, label = { Text("$d dnech") }) }
            }
            Dim("Připomínka přijde jen při zapnutém automatickém dohledu (Nastavení). Samotné hledání je vždy ruční.")
        }
        GCard(accent = G.blue) {
            Text("Co tento modul neumí", fontWeight = FontWeight.SemiBold)
            Bullet("Nepřetržitě hlídat celý internet – to bezplatně a legálně nejde.")
            Bullet("Automaticky číst výsledky vyhledávačů nebo placených databází (CAPTCHA, podmínky služeb, poplatky).")
            Bullet("Ověřit, že nález patří opravdu tobě – stejné jméno nebo převedené číslo může mít někdo jiný.")
            Bullet("Zaručit odstranění údajů – provozovatel může žádost odmítnout nebo sídlit mimo EU.")
        }
        OutlinedButton(onClick = { confirmWipe = true }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text("Smazat údaje a historii ochrany identity", color = G.red)
        }
        Spacer(Modifier.height(24.dp))
    }
    if (confirmWipe) AlertDialog(
        onDismissRequest = { confirmWipe = false },
        title = { Text("Smazat údaje ochrany identity?") },
        text = { Text("Smaže zadané údaje, nálezy, žádosti a historii kontrol identity. Ochrana telefonu zůstane beze změny.") },
        confirmButton = { TextButton(onClick = { confirmWipe = false; vm.idWipe() }) { Text("Smazat", color = G.red) } },
        dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Zrušit") } },
    )
}

// ---------------------------------------------------------------------------
// Moje údaje
// ---------------------------------------------------------------------------

@Composable
fun IdItemsScreen(s: UiState, vm: GuardianViewModel, nav: Nav) {
    var type by rememberSaveable { mutableStateOf(IdType.PHONE) }
    var value by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable(s.id.ownerName) { mutableStateOf(s.id.ownerName) }
    var contact by rememberSaveable(s.id.ownerContact) { mutableStateOf(s.id.ownerContact) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        DetailHeader("Moje údaje", nav::back)
        Dim("Uloženo jen v tomto telefonu. Do historie a exportu reportu se samotné údaje nezapisují.")
        IdType.entries.forEach { t ->
            val list = s.id.items.filter { it.type == t }
            if (list.isNotEmpty()) {
                SectionTitle(t.label)
                list.forEach { item ->
                    GCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(item.value, modifier = Modifier.weight(1f))
                            TextButton(onClick = { vm.idDeleteItem(item) }) { Text("Odebrat", color = G.red) }
                        }
                    }
                }
            }
        }
        SectionTitle("Přidat údaj")
        GCard {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IdType.entries.forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) }) }
            }
            OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text(type.label) }, placeholder = { Text(type.hint) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = when (type) { IdType.PHONE -> KeyboardType.Phone; IdType.EMAIL -> KeyboardType.Email; else -> KeyboardType.Text }))
            val ok = Variants.valid(type, value)
            if (value.isNotBlank() && !ok) Dim(when (type) {
                IdType.PHONE -> "Zadej celé číslo (alespoň 6 číslic)."
                IdType.EMAIL -> "Zadej platnou e-mailovou adresu."
                IdType.NAME -> "Zadej jméno i příjmení."
                IdType.OTHER -> "Zadej alespoň 3 znaky."
            })
            Button(onClick = { vm.idAddItem(type, value); value = "" }, enabled = ok, modifier = Modifier.padding(top = 6.dp)) { Text("Přidat") }
        }
        SectionTitle("Podpis do žádostí (volitelné)")
        GCard {
            Dim("Doplní se do připravených žádostí o odstranění. Nikam se neodesílá.")
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Jméno a příjmení") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Kontaktní e-mail pro odpověď") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { vm.idSetOwner(name, contact) }) { Text("Uložit podpis") }
        }
        Dim("Guardian nikdy nežádá hesla ani přístupové údaje k účtům.")
        Spacer(Modifier.height(24.dp))
    }
}

// ---------------------------------------------------------------------------
// Kontrola telefonu / e-mailu / jména
// ---------------------------------------------------------------------------

@Composable
fun IdSearchScreen(s: UiState, vm: GuardianViewModel, nav: Nav, type: IdType) {
    val ctx = LocalContext.current
    val types = if (type == IdType.NAME) setOf(IdType.NAME, IdType.OTHER) else setOf(type)
    val items = s.id.items.filter { it.type in types }
    var selectedId by rememberSaveable { mutableLongStateOf(-1L) }
    val item: IdItem? = items.firstOrNull { it.id == selectedId } ?: items.firstOrNull()
    var newValue by rememberSaveable { mutableStateOf("") }
    var pendingOpen by remember { mutableStateOf<Triple<Engine, String, String>?>(null) }
    val engine = s.id.engine

    fun doOpen(e: Engine, packTitle: String, query: String) {
        if (openUrl(ctx, Queries.url(e, query))) vm.idSearched(item?.type ?: type, e, packTitle)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        DetailHeader(when (type) {
            IdType.PHONE -> "Zkontrolovat moje telefonní číslo"
            IdType.EMAIL -> "Zkontrolovat můj e-mail"
            else -> "Najít moje veřejné údaje"
        }, nav::back)

        if (items.isEmpty()) {
            GCard(accent = G.orange) {
                Text("Nejdřív zadej ${type.label.lowercase()}", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(value = newValue, onValueChange = { newValue = it }, placeholder = { Text(type.hint) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = when (type) { IdType.PHONE -> KeyboardType.Phone; IdType.EMAIL -> KeyboardType.Email; else -> KeyboardType.Text }))
                Button(onClick = { vm.idAddItem(type, newValue); newValue = "" }, enabled = Variants.valid(type, newValue)) { Text("Uložit") }
                Dim("Uloží se jen do tohoto telefonu.")
            }
            Spacer(Modifier.height(24.dp))
            return@Column
        }

        if (items.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items.forEach { i -> FilterChip(selected = i.id == item?.id, onClick = { selectedId = i.id }, label = { Text(i.value) }) }
        }
        item ?: return@Column
        GCard {
            Text("Hledané varianty zápisu", fontWeight = FontWeight.SemiBold)
            Variants.of(item.type, item.value).forEach { Bullet(it) }
            Dim("Weby zapisují údaje různě – proto se hledá ve všech variantách najednou.")
        }
        GCard {
            Text("Vyhledávač", fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Engine.entries.forEach { e -> FilterChip(selected = engine == e, onClick = { vm.idSetEngine(e) }, label = { Text(e.label) }) }
            }
            Dim("Hledání se otevře v prohlížeči. Vyhledávač uvidí hledaný údaj a tvou IP adresu – stejně jako při běžném hledání. Guardian nic neodesílá.")
        }

        SectionTitle("Kde hledat")
        Queries.packs(item.type, item.value).forEach { p ->
            GCard {
                Text(p.title, fontWeight = FontWeight.SemiBold)
                Dim(p.explain)
                TextButton(onClick = {
                    if (!s.id.engineNoticeSeen) pendingOpen = Triple(engine, p.title, p.query) else doOpen(engine, p.title, p.query)
                }) { Text("Hledat v ${engine.label}") }
            }
        }

        if (type == IdType.EMAIL) {
            SectionTitle("Úniky dat")
            GCard(accent = G.blue) {
                Dim("Zda je e-mail v uniklých databázích, zjistíš zdarma na těchto webech. E-mail tam zadáš sám/sama. Automatická kontrola přes API je placená, proto ji Guardian nepoužívá.")
                listOf("hibp", "mozilla_monitor").mapNotNull { Catalog.byId(it) }.forEach { svc ->
                    TextButton(onClick = { openUrl(ctx, svc.web); vm.idSearched(IdType.EMAIL, engine, svc.name) }) { Text("Otevřít ${svc.name}") }
                }
                OutlinedButton(onClick = { nav.go(Route.IdFinding(0, null, FindingCategory.BREACH.name)) }) { Text("Zapsat výsledek: e-mail je v úniku") }
            }
            GCard {
                Text("Doporučení k zabezpečení účtů", fontWeight = FontWeight.SemiBold)
                Bullet("Změň heslo u služeb z úniku a všude, kde jsi použil(a) stejné heslo.")
                Bullet("Každá služba má mít jiné heslo – pomůže správce hesel (např. Bitwarden, zdarma).")
                Bullet("Zapni dvoufázové ověření, nejlépe aplikací nebo bezpečnostním klíčem, ne SMS.")
                Bullet("Buď opatrný/á na e-maily, které se odvolávají na únik nebo „ověření účtu“ – phishing.")
                Bullet("Guardian nikdy nežádá tvé heslo.")
            }
        }
        if (type == IdType.PHONE) {
            SectionTitle("Služby pro identifikaci čísel")
            GCard {
                Dim("Vyhledá číslo na konkrétních webech. To, že služba existuje, NEZNAMENÁ, že tvé číslo obsahuje.")
                Catalog.all.filter { (it.kind == ServiceKind.PEOPLE_SEARCH || it.kind == ServiceKind.CALLER_ID) && it.domain != null }.forEach { svc ->
                    TextButton(onClick = {
                        val q = Queries.siteSearch(svc.domain!!, item.type, item.value)
                        if (!s.id.engineNoticeSeen) pendingOpen = Triple(engine, svc.name, q) else doOpen(engine, svc.name, q)
                    }) { Text("Hledat na ${svc.name}") }
                }
            }
        }

        GCard(accent = G.green) {
            Text("Našel/našla jsi něco?", fontWeight = FontWeight.SemiBold)
            Dim("V prohlížeči klepni na Sdílet → Android Guardian, nebo přidej nález ručně. Ulož jen to, co jsi na stránce skutečně viděl/a.")
            Button(onClick = { nav.go(Route.IdFinding(0, null, null)) }) { Text("Přidat nález") }
        }
        Spacer(Modifier.height(24.dp))
    }

    pendingOpen?.let { (e, title, q) ->
        AlertDialog(
            onDismissRequest = { pendingOpen = null },
            title = { Text("Otevřít vyhledávání v prohlížeči?") },
            text = {
                Text("Komu: ${e.label} (provozovatel vyhledávače).\nCo: hledaný údaj v přesném znění a běžné údaje prohlížeče (IP adresa, typ zařízení).\nProč: abys viděl/a, kde se údaj veřejně objevuje.\n\nGuardian sám nic neodesílá a výsledky nečte. Toto upozornění se zobrazí jen jednou.")
            },
            confirmButton = { TextButton(onClick = { pendingOpen = null; vm.idEngineNoticeSeen(); doOpen(e, title, q) }) { Text("Rozumím, otevřít") } },
            dismissButton = { TextButton(onClick = { pendingOpen = null }) { Text("Zrušit") } },
        )
    }
}

// ---------------------------------------------------------------------------
// Nálezy
// ---------------------------------------------------------------------------

@Composable
fun IdFindingsScreen(s: UiState, vm: GuardianViewModel, nav: Nav) {
    val ctx = LocalContext.current
    var showHidden by rememberSaveable { mutableStateOf(false) }
    val list = s.id.findings.filter { showHidden || (it.relevance != Relevance.IRRELEVANT && it.status != FindingStatus.RESOLVED) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        DetailHeader("Kde se objevují moje informace", nav::back)
        Dim("Nálezy, které jsi uložil/a. Guardian je sám nevyhledává a netvrdí, že údaj patří tobě, dokud to nepotvrdíš.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Zobrazit nerelevantní a vyřešené", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            Switch(checked = showHidden, onCheckedChange = { showHidden = it })
        }
        Button(onClick = { nav.go(Route.IdFinding(0, null, null)) }, modifier = Modifier.fillMaxWidth()) { Text("Přidat nález") }
        if (list.isEmpty()) Dim("Zatím žádné nálezy. Spusť kontrolu čísla, e-mailu nebo jména.", Modifier.padding(top = 8.dp))
        FindingCategory.entries.forEach { cat ->
            val inCat = list.filter { it.category == cat }
            if (inCat.isNotEmpty()) {
                SectionTitle("${cat.label} (${inCat.size})")
                inCat.forEach { f -> FindingCard(f, vm, nav) { openUrl(ctx, f.url) } }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun FindingCard(f: IdFinding, vm: GuardianViewModel, nav: Nav, open: () -> Unit) {
    GCard(accent = if (f.status == FindingStatus.RESOLVED) G.green else relevanceColor(f.relevance)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(f.site.ifBlank { "Neuvedený web" }, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Pill(if (f.status == FindingStatus.OPEN) f.relevance.label else f.status.label,
                if (f.status == FindingStatus.RESOLVED) G.green else relevanceColor(f.relevance))
        }
        Text("Nalezeno: ${f.what.ifBlank { "(nepopsáno)" }}", style = MaterialTheme.typography.bodyMedium)
        f.itemType?.let { Dim("Týká se: ${it.label}") }
        Dim("Proč je to důležité: ${f.category.why}")
        if (f.note.isNotBlank()) Dim("Poznámka: ${f.note}")
        if (f.url.isNotBlank()) Dim("Zdroj: ${f.url}")
        Dim("Uloženo ${Report.time(f.ts)} · naposledy změněno ${Report.time(f.checkedTs)}")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (f.url.isNotBlank()) TextButton(onClick = open) { Text("Otevřít zdroj") }
            TextButton(onClick = { nav.go(Route.IdFinding(f.id, null, null)) }) { Text("Upravit") }
            if (f.status != FindingStatus.RESOLVED) TextButton(onClick = { nav.go(Route.IdRequest(0, f.id, null)) }) { Text("Požádat o odstranění") }
            if (f.relevance != Relevance.RELEVANT) TextButton(onClick = { vm.idSetRelevance(f, Relevance.RELEVANT) }) { Text("Relevantní") }
            if (f.relevance != Relevance.IRRELEVANT) TextButton(onClick = { vm.idSetRelevance(f, Relevance.IRRELEVANT) }) { Text("Nerelevantní") }
            if (f.status != FindingStatus.RESOLVED) TextButton(onClick = { vm.idSetFindingStatus(f, FindingStatus.RESOLVED) }) { Text("Vyřešeno") }
            else TextButton(onClick = { vm.idSetFindingStatus(f, FindingStatus.OPEN) }) { Text("Znovu otevřít") }
        }
    }
}

@Composable
fun IdFindingEditScreen(s: UiState, vm: GuardianViewModel, nav: Nav, findingId: Long, prefillUrl: String?, prefillCategory: String?) {
    val ctx = LocalContext.current
    val existing = s.id.findings.firstOrNull { it.id == findingId && findingId != 0L }
    var url by rememberSaveable { mutableStateOf(existing?.url ?: prefillUrl.orEmpty()) }
    var site by rememberSaveable { mutableStateOf(existing?.site ?: IdentityScore.siteOf(prefillUrl.orEmpty())) }
    var category by rememberSaveable {
        mutableStateOf(existing?.category ?: prefillCategory?.let { runCatching { FindingCategory.valueOf(it) }.getOrNull() } ?: FindingCategory.OTHER)
    }
    var itemType by rememberSaveable { mutableStateOf(existing?.itemType ?: if (category == FindingCategory.BREACH) IdType.EMAIL else null) }
    var what by rememberSaveable { mutableStateOf(existing?.what.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(existing?.note.orEmpty()) }
    var savedNew by remember { mutableStateOf<IdFinding?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        DetailHeader(if (existing == null) "Nový nález" else "Upravit nález", nav::back)
        if (prefillUrl != null && existing == null) Dim("Odkaz převzat ze sdílení. Doplň, co jsi na stránce skutečně viděl/a.")
        OutlinedTextField(value = url, onValueChange = { url = it; if (site.isBlank() || site == IdentityScore.siteOf(url.dropLast(1))) site = IdentityScore.siteOf(it) },
            label = { Text("Odkaz na zdroj") }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
        OutlinedTextField(value = site, onValueChange = { site = it }, label = { Text("Název webu") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Kategorie", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FindingCategory.entries.forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) }) }
        }
        Dim(category.why)
        Text("Který údaj byl nalezen", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IdType.entries.forEach { t -> FilterChip(selected = itemType == t, onClick = { itemType = if (itemType == t) null else t }, label = { Text(t.label) }) }
        }
        OutlinedTextField(value = what, onValueChange = { what = it }, label = { Text("Co přesně bylo nalezeno") },
            placeholder = { Text("např. číslo s mým jménem a městem") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Poznámka (volitelné)") }, modifier = Modifier.fillMaxWidth())
        Dim("Ulož jen skutečně nalezené údaje. Není-li jisté, že jde o tebe, nech nález „neposouzený“.")
        Button(onClick = {
            val now = System.currentTimeMillis()
            val f = (existing ?: IdFinding(ts = now, itemType = null, category = category, site = "", url = "", what = ""))
                .copy(url = url.trim(), site = site.trim().ifBlank { IdentityScore.siteOf(url) }, category = category, itemType = itemType,
                    what = what.trim(), note = note.trim(), checkedTs = now)
            if (existing == null) vm.idSaveFinding(f) { newId -> savedNew = f.copy(id = newId) }
            else { vm.idSaveFinding(f); nav.back() }
        }, enabled = url.isNotBlank() || what.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Text("Uložit nález") }
        if (existing != null) TextButton(onClick = { vm.idDeleteFinding(existing); nav.back() }) { Text("Smazat nález", color = G.red) }
        Spacer(Modifier.height(24.dp))
    }

    savedNew?.let { f ->
        AlertDialog(
            onDismissRequest = { savedNew = null; nav.back() },
            title = { Text("Uložen nový výskyt: ${f.itemType?.label?.lowercase() ?: "osobní údaj"}") },
            text = { Text("Zdroj: ${f.site.ifBlank { "neuvedený web" }}\n\nMožné kroky:") },
            confirmButton = {
                Column {
                    TextButton(onClick = { savedNew = null; nav.back(); nav.go(Route.IdFindings) }) { Text("Zobrazit podrobnosti") }
                    if (f.url.isNotBlank()) TextButton(onClick = { openUrl(ctx, f.url) }) { Text("Otevřít původní stránku") }
                    TextButton(onClick = { savedNew = null; nav.back(); nav.go(Route.IdRequest(0, f.id, null)) }) { Text("Prověřit možnost odstranění") }
                    TextButton(onClick = { vm.idSetRelevance(f, Relevance.IRRELEVANT); savedNew = null; nav.back() }) { Text("Označit jako nerelevantní") }
                }
            },
            dismissButton = { TextButton(onClick = { savedNew = null; nav.back() }) { Text("Hotovo") } },
        )
    }
}

// ---------------------------------------------------------------------------
// Katalog služeb
// ---------------------------------------------------------------------------

@Composable
fun IdCatalogScreen(s: UiState, nav: Nav) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        DetailHeader("Služby typu ClarityCheck", nav::back)
        GCard(accent = G.orange) {
            Text("Důležité", fontWeight = FontWeight.SemiBold)
            Dim("Uvedení služby v katalogu NEZNAMENÁ, že obsahuje tvé údaje. To zjistíš jen hledáním.")
            Dim("Odkazy nebyly při vývoji ověřeny (vývojové prostředí neumožnilo weby otevřít). Než je použiješ, zkontroluj je a označ jako ověřené.")
        }
        ServiceKind.entries.forEach { kind ->
            val list = Catalog.all.filter { it.kind == kind }
            if (list.isNotEmpty()) {
                SectionTitle(kind.label)
                list.forEach { svc ->
                    val v = s.id.verified[svc.id]
                    GCard(onClick = { nav.go(Route.IdService(svc.id)) }, accent = if (v != null) G.green else null) {
                        Text(svc.name, fontWeight = FontWeight.SemiBold)
                        Dim(svc.removal.label)
                        Dim(if (v != null) "Ověřeno ${Report.time(v)}" else "Neověřeno")
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun IdServiceScreen(s: UiState, vm: GuardianViewModel, nav: Nav, serviceId: String) {
    val ctx = LocalContext.current
    val svc: PeopleService = Catalog.byId(serviceId) ?: run { Text("Služba nenalezena."); return }
    val verified = s.id.verified[svc.id]
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        DetailHeader(svc.name, nav::back)
        GCard {
            Text("Oficiální web", fontWeight = FontWeight.SemiBold); Dim(svc.web)
            Text("Jaké údaje může zpracovávat", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp)); Dim(svc.data)
            Text("Odstranění údajů", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            Text(svc.removal.label, color = when (svc.removal) { RemovalOption.YES, RemovalOption.SETTINGS -> G.green; RemovalOption.NOT_POSSIBLE -> G.red; else -> G.orange },
                style = MaterialTheme.typography.bodyMedium)
            Dim(svc.howTo)
            Text("Ochrana soukromí", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            Dim(svc.privacyUrl ?: "Odkaz neuveden – najdeš ho v patičce webu (Privacy / Ochrana osobních údajů).")
            Text("Žádost o odstranění", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            Dim(svc.removalUrl ?: "Formulář neuveden – hledej „Opt-out“, „Remove“ nebo kontakt na pověřence (DPO).")
            Text("Poslední ověření informací", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            Text(verified?.let { "Ověřeno tebou ${Report.time(it)}" } ?: "Neověřeno", color = if (verified != null) G.green else G.orange,
                style = MaterialTheme.typography.bodyMedium)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { openUrl(ctx, svc.web) }) { Text("Otevřít web") }
            svc.privacyUrl?.let { u -> TextButton(onClick = { openUrl(ctx, u) }) { Text("Zásady soukromí") } }
            svc.removalUrl?.let { u -> TextButton(onClick = { openUrl(ctx, u) }) { Text("Formulář pro odstranění") } }
        }
        if (svc.domain != null && s.id.items.isNotEmpty()) {
            SectionTitle("Hledat moje údaje na této službě")
            s.id.items.filter { it.type != IdType.OTHER }.forEach { item ->
                TextButton(onClick = {
                    if (openUrl(ctx, Queries.url(s.id.engine, Queries.siteSearch(svc.domain, item.type, item.value))))
                        vm.idSearched(item.type, s.id.engine, svc.name)
                }) { Text("${item.type.label}: ${item.value}") }
            }
            Dim("Hledá se přes ${s.id.engine.label} (dotaz site:). Výsledky samotné služby mohou být jen za poplatek – Guardian je neobchází.")
        }
        if (svc.removal != RemovalOption.NOT_POSSIBLE) Button(onClick = { nav.go(Route.IdRequest(0, null, svc.id)) }, modifier = Modifier.fillMaxWidth()) {
            Text("Připravit žádost o odstranění")
        }
        OutlinedButton(onClick = { vm.idSetVerified(svc.id, verified == null) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text(if (verified == null) "Odkazy jsem zkontroloval/a – označit jako ověřené dnes" else "Zrušit označení „ověřeno“")
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ---------------------------------------------------------------------------
// Žádosti o odstranění
// ---------------------------------------------------------------------------

@Composable
fun IdRequestsScreen(s: UiState, nav: Nav) {
    val now = System.currentTimeMillis()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        DetailHeader("Jak odstranit moje údaje", nav::back)
        GCard(accent = G.blue) {
            Text("Dvě různé cesty", fontWeight = FontWeight.SemiBold)
            Bullet("U zdroje (provozovatel webu): údaje se smažou nebo opraví na samotné stránce. Právo dle čl. 16, 17 a 21 GDPR.")
            Bullet("U vyhledávače: stránka dál existuje, jen se nezobrazí ve výsledcích hledání tvého jména či čísla.")
            Dim("Odpověď má přijít zpravidla do 1 měsíce. Výsledek není zaručen – provozovatel může odmítnout (např. zákonná povinnost) nebo sídlit mimo EU. Při neoprávněném odmítnutí můžeš podat stížnost u ÚOOÚ.")
        }
        Button(onClick = { nav.go(Route.IdRequest(0, null, null)) }, modifier = Modifier.fillMaxWidth()) { Text("Nová žádost") }
        if (s.id.requests.isEmpty()) Dim("Zatím žádné žádosti.", Modifier.padding(top = 8.dp))
        s.id.requests.forEach { q ->
            val c = requestColor(q, now)
            GCard(onClick = { nav.go(Route.IdRequest(q.id, q.findingId, null)) }, accent = c) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(q.service.ifBlank { "Bez názvu" }, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Pill(q.status.label, c)
                }
                Dim("${q.type.label} · ${q.type.where}")
                Dim("Vytvořeno ${Report.time(q.created)}" + (q.sentTs?.let { " · odesláno ${Report.time(it)}" } ?: ""))
                q.followUpTs?.let { f ->
                    if (q.status == RequestStatus.SENT) Text(if (now > f) "Lhůta uplynula – zkontroluj, zda byly údaje odstraněny." else "Kontrola: ${Report.time(f)}",
                        style = MaterialTheme.typography.bodySmall, color = if (now > f) G.red else Color.Unspecified)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun IdRequestEditScreen(s: UiState, vm: GuardianViewModel, nav: Nav, requestId: Long, findingId: Long?, serviceId: String?) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val existing = s.id.requests.firstOrNull { it.id == requestId && requestId != 0L }
    val finding = s.id.findings.firstOrNull { it.id == (existing?.findingId ?: findingId) }
    val svc = serviceId?.let { Catalog.byId(it) }

    var savedId by rememberSaveable { mutableLongStateOf(existing?.id ?: 0L) }
    var type by rememberSaveable { mutableStateOf(existing?.type ?: RequestType.ERASURE) }
    var service by rememberSaveable { mutableStateOf(existing?.service ?: svc?.name ?: finding?.site.orEmpty()) }
    var url by rememberSaveable { mutableStateOf(finding?.url.orEmpty()) }
    var what by rememberSaveable { mutableStateOf(finding?.what.orEmpty()) }
    var correction by rememberSaveable { mutableStateOf("") }
    var english by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf(existing?.text.orEmpty()) }
    var edited by rememberSaveable { mutableStateOf(existing != null) }
    var confirmEmail by remember { mutableStateOf(false) }
    var confirmSent by remember { mutableStateOf(false) }
    val current = s.id.requests.firstOrNull { it.id == savedId }
    val status = current?.status ?: RequestStatus.DRAFT

    fun generate() = Templates.build(type, Templates.Input(service, url, what, s.id.ownerName, s.id.ownerContact, correction), english)
    LaunchedEffect(type, service, url, what, correction, english, s.id.ownerName, s.id.ownerContact) { if (!edited) text = generate() }

    fun draft(): IdRequest = (current ?: IdRequest(findingId = finding?.id, service = service, type = type, text = text, created = System.currentTimeMillis()))
        .copy(service = service, type = type, text = text, findingId = finding?.id ?: current?.findingId)
    fun save(then: (IdRequest) -> Unit = {}) { val d = draft(); vm.idSaveRequest(d) { id -> savedId = id; then(d.copy(id = id)) } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        DetailHeader(if (current == null) "Nová žádost" else "Žádost: ${current.service}", nav::back)
        if (current != null) Pill(current.status.label, requestColor(current, System.currentTimeMillis()))

        Text("Typ žádosti", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RequestType.entries.forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) }) }
        }
        GCard(accent = if (type == RequestType.DELIST) G.blue else null) { Text("Kde: ${type.where}", fontWeight = FontWeight.SemiBold); Dim(type.explain) }

        OutlinedTextField(value = service, onValueChange = { service = it }, label = { Text("Služba / provozovatel") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Odkaz na údaje") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = what, onValueChange = { what = it }, label = { Text("Jaké údaje") }, modifier = Modifier.fillMaxWidth())
        if (type == RequestType.RECTIFICATION) OutlinedTextField(value = correction, onValueChange = { correction = it }, label = { Text("Správné znění") }, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Anglicky (pro zahraniční služby)", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            Switch(checked = english, onCheckedChange = { english = it })
        }
        if (s.id.ownerName.isBlank()) Dim("Tip: jméno a kontakt do podpisu doplníš v „Moje údaje“.")

        Text("Text žádosti (můžeš upravit)", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        OutlinedTextField(value = text, onValueChange = { text = it; edited = true }, modifier = Modifier.fillMaxWidth(), minLines = 8)
        if (edited) TextButton(onClick = { edited = false; text = generate() }) { Text("Vytvořit text znovu podle šablony") }
        Dim("Výsledek žádosti není zaručen. Šablona není právní služba.")

        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { save(); vm.consumeMessage() }) { Text("Uložit koncept") }
            TextButton(onClick = { clipboard.setText(AnnotatedString(text)) }) { Text("Kopírovat text") }
            val form = svc?.removalUrl ?: Catalog.all.firstOrNull { it.name.equals(service, true) }?.removalUrl
            if (form != null) TextButton(onClick = { openUrl(ctx, form) }) { Text("Otevřít formulář provozovatele") }
            svc?.web?.let { w -> TextButton(onClick = { openUrl(ctx, w) }) { Text("Stránka provozovatele") } }
            TextButton(onClick = { confirmEmail = true }) { Text("Předat do e-mailu") }
        }

        if (status == RequestStatus.DRAFT) Button(onClick = { confirmSent = true }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) { Text("Žádost jsem odeslal/a") }
        else {
            Text("Změnit stav", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(RequestStatus.ANSWERED, RequestStatus.DONE, RequestStatus.REJECTED).forEach { st ->
                    FilterChip(selected = status == st, onClick = { current?.let { vm.idSetRequestStatus(it, st) } }, label = { Text(st.label) })
                }
            }
            if (status == RequestStatus.REJECTED) GCard(accent = G.orange) {
                Dim("Pokud odmítnutí považuješ za neoprávněné, můžeš podat stížnost u Úřadu pro ochranu osobních údajů. Přilož žádost a odpověď.")
                TextButton(onClick = { openUrl(ctx, "https://uoou.gov.cz") }) { Text("Otevřít web ÚOOÚ") }
            }
            if (status == RequestStatus.DONE) Dim("Ověř hledáním, že údaje opravdu zmizely. Vyhledávače mohou starou verzi zobrazovat ještě několik týdnů.")
        }
        if (current != null) TextButton(onClick = { vm.idDeleteRequest(current); nav.back() }) { Text("Smazat žádost", color = G.red) }
        Spacer(Modifier.height(24.dp))
    }

    if (confirmEmail) AlertDialog(
        onDismissRequest = { confirmEmail = false },
        title = { Text("Předat žádost e-mailové aplikaci?") },
        text = { Text("Otevře se tvá e-mailová aplikace s předvyplněným textem. Adresáta doplníš a e-mail odešleš sám/sama. Guardian nic neodesílá.") },
        confirmButton = {
            TextButton(onClick = {
                confirmEmail = false
                save()
                val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                    .putExtra(Intent.EXTRA_SUBJECT, Templates.subject(type, Templates.Input(service, url, what)))
                    .putExtra(Intent.EXTRA_TEXT, text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { ctx.startActivity(i) }
            }) { Text("Otevřít e-mail") }
        },
        dismissButton = { TextButton(onClick = { confirmEmail = false }) { Text("Zrušit") } },
    )
    if (confirmSent) AlertDialog(
        onDismissRequest = { confirmSent = false },
        title = { Text("Potvrdit odeslání?") },
        text = { Text("Označ jen tehdy, když jsi žádost opravdu odeslal/a (e-mailem nebo formulářem). Guardian připomene kontrolu za ${Templates.FOLLOW_UP_DAYS} dní.") },
        confirmButton = { TextButton(onClick = { confirmSent = false; save { vm.idMarkSent(it) } }) { Text("Ano, odesláno") } },
        dismissButton = { TextButton(onClick = { confirmSent = false }) { Text("Zrušit") } },
    )
}

// ---------------------------------------------------------------------------
// Historie
// ---------------------------------------------------------------------------

@Composable
fun IdHistoryScreen(s: UiState, nav: Nav) {
    val now = System.currentTimeMillis()
    val ch30 = IdentityScore.changesSince(now - 30L * 24 * 3600 * 1000, s.id.findings, s.id.requests)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        DetailHeader("Historie kontrol", nav::back)
        GCard {
            Text("Přehled změn za posledních 30 dní", fontWeight = FontWeight.SemiBold)
            Bullet("Nové nálezy: ${ch30.newFindings}")
            Bullet("Vyřešené nálezy: ${ch30.resolved}")
            Bullet("Odeslané žádosti: ${ch30.requestsSent}")
        }
        SectionTitle("Provedené kontroly (${s.id.searches.size})")
        if (s.id.searches.isEmpty()) Dim("Zatím žádná kontrola.")
        s.id.searches.take(100).forEach { q ->
            GCard {
                Text("${q.itemType.label} – ${q.pack}", fontWeight = FontWeight.SemiBold)
                Dim("${Report.time(q.ts)} · ${q.engine} · hledáno v prohlížeči")
            }
        }
        val ev = s.events.filter { it.source == "Ochrana identity" }
        if (ev.isNotEmpty()) {
            SectionTitle("Události")
            ev.take(100).forEach { e -> GCard { Text(e.type, fontWeight = FontWeight.SemiBold); Dim("${Report.time(e.ts)} · ${e.result}") } }
        }
        Spacer(Modifier.height(24.dp))
    }
}
