package cz.guardian.android.scan

/** Kategorie Centra přístupů třetích osob (bod 12 zadání). */
enum class PeopleCategory(val letter: String, val label: String) {
    LOCATION("A", "Poloha"),
    GOOGLE("B", "Google účet"),
    MESSAGING("C", "Komunikační aplikace"),
    REMOTE("D", "Vzdálený přístup"),
    PHONE("E", "Telefonní číslo"),
}

data class MmiCode(val code: String, val meaning: String, val changesSettings: Boolean = false)

data class Guide(
    val id: String,
    val title: String,
    val category: PeopleCategory,
    val checkCategory: Category,
    val what: String,
    val why: String,
    val steps: List<String>,
    val ifProblem: List<String>,
    val actions: List<SettingsAction> = emptyList(),
    /** Návod se zobrazí jen, pokud je nainstalována některá z aplikací (null = vždy). */
    val requiresAnyPackage: List<String>? = null,
    val codes: List<MmiCode> = emptyList(),
)

data class ManualMark(val ts: Long, val ok: Boolean)

/**
 * Ruční kontroly. Údaje jako „s kým sdílím polohu v Google Maps“ nebo „která zařízení
 * jsou přihlášena k WhatsAppu“ běžná aplikace oficiálně získat NEMŮŽE – proto je
 * Guardian nepředstírá a vede uživatele krok za krokem.
 * Cesty v menu se mohou s aktualizacemi aplikací měnit.
 */
object Guides {

    const val MAPS = "com.google.android.apps.maps"
    const val WHATSAPP = "com.whatsapp"
    const val WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    const val TELEGRAM = "org.telegram.messenger"
    const val SIGNAL = "org.thoughtcrime.securesms"
    const val MESSENGER = "com.facebook.orca"
    const val FACEBOOK = "com.facebook.katana"
    const val SAMSUNG_ACCOUNT = "com.osp.app.signin"

    val FAMILY_LOCATION_APPS: Map<String, String> = mapOf(
        "com.life360.android.safetymapd" to "Life360",
        "org.findmykids.app" to "Findmykids",
        "com.glympse.android.glympseapp" to "Glympse",
        "com.google.android.apps.kids.familylink" to "Google Family Link (rodič)",
        "com.google.android.apps.kids.familylinkhelper" to "Google Family Link (dítě)",
        "com.geozilla.family" to "GeoZilla",
        "com.wondershare.famisafe" to "FamiSafe",
        "com.qustodio.qustodioapp" to "Qustodio",
        "com.kaspersky.safekids" to "Kaspersky Safe Kids",
    )

    val all: List<Guide> = listOf(
        Guide(
            id = "man_maps_sharing", title = "Sdílení polohy v Google Maps", category = PeopleCategory.LOCATION,
            checkCategory = Category.LOCATION,
            what = "Seznam lidí, kteří vidí tvou polohu v reálném čase přes Google Maps.",
            why = "Sdílení polohy jde zapnout během minuty, když má někdo telefon v ruce, a pak běží bez dalšího upozornění. Guardian tento seznam oficiálně přečíst nemůže.",
            steps = listOf(
                "Otevři Google Maps.",
                "Klepni na svůj profilový obrázek vpravo nahoře.",
                "Zvol „Sdílení polohy“.",
                "Projdi všechny osoby v horní liště. U každé uvidíš, jak dlouho sdílení trvá.",
                "Pokud máš ve telefonu více účtů Google, přepni účet a kontrolu zopakuj.",
            ),
            ifProblem = listOf(
                "Klepni na neznámou osobu → „Zastavit“.",
                "Změň heslo účtu Google a zkontroluj přihlášená zařízení (návod v sekci Google účet).",
                "Pokud tě někdo sleduje proti tvé vůli a bojíš se o bezpečí, zvaž nejprve plán bezpečnosti – náhlé vypnutí sdílení si dotyčný může všimnout.",
            ),
            actions = listOf(SettingsAction("Otevřít Google Maps", ActionKind.LAUNCH_APP, MAPS)),
        ),
        Guide(
            id = "man_family_location", title = "Rodinné a lokalizační aplikace", category = PeopleCategory.LOCATION,
            checkCategory = Category.LOCATION,
            what = "Nainstalované aplikace pro sdílení polohy v rodině nebo rodičovskou kontrolu.",
            why = "Tyto aplikace jsou legální, ale stejnou funkci lze zneužít ke sledování dospělého člověka.",
            steps = listOf(
                "Otevři každou z nalezených aplikací.",
                "Najdi seznam „kruhů“, „rodiny“ nebo „členů“.",
                "Ověř, kdo v něm je a zda o tom víš.",
                "Zkontroluj, zda aplikace nemá zapnuté sledování historie poloh.",
            ),
            ifProblem = listOf("Opusť kruh/rodinu, odhlas se a aplikaci odinstaluj.", "Změň heslo k účtu dané aplikace."),
            requiresAnyPackage = FAMILY_LOCATION_APPS.keys.toList(),
        ),
        Guide(
            id = "man_google_devices", title = "Zařízení přihlášená k účtu Google", category = PeopleCategory.GOOGLE,
            checkCategory = Category.ACCOUNTS,
            what = "Telefony, tablety a počítače, které mají přístup k tvému účtu Google (e-mail, fotky, poloha, zálohy).",
            why = "Kdo zná tvé heslo, může se přihlásit z vlastního zařízení a vidět e-maily, fotky i historii poloh.",
            steps = listOf(
                "Otevři odkaz níže (otevře se v prohlížeči, Guardian sám na internet nepřistupuje).",
                "Projdi seznam „Vaše zařízení“ → „Spravovat všechna zařízení“.",
                "U každého zařízení zkontroluj typ, místo a čas posledního přihlášení.",
                "Totéž lze v telefonu: Nastavení → Google → Spravovat účet Google → Zabezpečení → Vaše zařízení.",
            ),
            ifProblem = listOf(
                "U neznámého zařízení zvol „Odhlásit se“.",
                "Ihned změň heslo k účtu Google.",
                "Zapni dvoufázové ověření, nejlépe přes aplikaci nebo přístupový klíč (ne SMS).",
            ),
            actions = listOf(SettingsAction("Otevřít zařízení účtu Google", ActionKind.URL, "https://myaccount.google.com/device-activity")),
        ),
        Guide(
            id = "man_google_security", title = "Bezpečnostní události a kontrola zabezpečení Google", category = PeopleCategory.GOOGLE,
            checkCategory = Category.ACCOUNTS,
            what = "Nedávná přihlášení, změny hesla, obnovovací e-mail a telefon, aplikace třetích stran s přístupem k účtu.",
            why = "Útočník si často přidá vlastní obnovovací telefon nebo e-mail, aby si přístup udržel.",
            steps = listOf(
                "Spusť „Kontrolu zabezpečení“ (odkaz níže) a projdi všechny body.",
                "V části „Nedávná bezpečnostní aktivita“ ověř, že všechny události jsi udělal(a) ty.",
                "Ověř obnovovací telefonní číslo a e-mail – musí být tvoje.",
                "V části „Aplikace a služby třetích stran“ odeber vše, co neznáš.",
            ),
            ifProblem = listOf("Změň heslo, oprav obnovovací údaje, odeber neznámé aplikace.", "Odhlas všechna ostatní zařízení."),
            actions = listOf(
                SettingsAction("Kontrola zabezpečení Google", ActionKind.URL, "https://myaccount.google.com/security-checkup"),
                SettingsAction("Aplikace s přístupem k účtu", ActionKind.URL, "https://myaccount.google.com/connections"),
            ),
        ),
        Guide(
            id = "man_samsung_account", title = "Účet Samsung – zařízení a hledání telefonu", category = PeopleCategory.GOOGLE,
            checkCategory = Category.ACCOUNTS,
            what = "Zařízení přihlášená k účtu Samsung a funkce vzdáleného hledání/odemknutí telefonu.",
            why = "Kdo zná heslo k účtu Samsung, může přes službu hledání zařízení vidět polohu telefonu.",
            steps = listOf(
                "Nastavení → [tvé jméno] / Účet Samsung.",
                "Zkontroluj seznam zařízení a odhlas neznámá.",
                "Nastavení → Zabezpečení → Najít můj mobil / SmartThings Find: ověř, že účet je tvůj.",
            ),
            ifProblem = listOf("Změň heslo k účtu Samsung a zapni dvoufázové ověření."),
            requiresAnyPackage = listOf(SAMSUNG_ACCOUNT),
        ),
        Guide(
            id = "man_whatsapp", title = "WhatsApp – propojená zařízení", category = PeopleCategory.MESSAGING,
            checkCategory = Category.ACCOUNTS,
            what = "Počítače a další zařízení, na kterých běží tvůj WhatsApp (WhatsApp Web / Desktop).",
            why = "Stačí jednou naskenovat QR kód tvým telefonem a druhá osoba čte všechny tvé zprávy na svém počítači.",
            steps = listOf(
                "Otevři WhatsApp.",
                "Klepni na ⋮ (tři tečky) → „Propojená zařízení“.",
                "Zkontroluj seznam a čas poslední aktivity.",
                "Nastavení → Účet → Dvoufázové ověření: zapni a nastav vlastní PIN.",
            ),
            ifProblem = listOf("Klepni na neznámé zařízení → „Odhlásit“.", "Zapni dvoufázové ověření, aby nikdo nemohl WhatsApp aktivovat na jiném telefonu."),
            actions = listOf(SettingsAction("Otevřít WhatsApp", ActionKind.LAUNCH_APP, WHATSAPP)),
            requiresAnyPackage = listOf(WHATSAPP, WHATSAPP_BUSINESS),
        ),
        Guide(
            id = "man_telegram", title = "Telegram – aktivní relace", category = PeopleCategory.MESSAGING,
            checkCategory = Category.ACCOUNTS,
            what = "Všechna zařízení přihlášená k tvému účtu Telegram.",
            why = "Telegram je cloudový – přihlášené zařízení vidí celou historii běžných chatů.",
            steps = listOf(
                "Otevři Telegram → Nastavení → Zařízení.",
                "Projdi „Aktivní relace“.",
                "Nastavení → Soukromí a zabezpečení → Dvoufázové ověření: nastav heslo.",
            ),
            ifProblem = listOf("„Ukončit všechny ostatní relace“.", "Nastav dvoufázové ověření."),
            actions = listOf(SettingsAction("Otevřít Telegram", ActionKind.LAUNCH_APP, TELEGRAM)),
            requiresAnyPackage = listOf(TELEGRAM, "org.telegram.messenger.web", "org.thunderdog.challegram"),
        ),
        Guide(
            id = "man_signal", title = "Signal – propojená zařízení", category = PeopleCategory.MESSAGING,
            checkCategory = Category.ACCOUNTS,
            what = "Počítače a tablety propojené s tvým Signalem.",
            why = "Propojené zařízení přijímá všechny nové zprávy.",
            steps = listOf("Otevři Signal → Nastavení → Propojená zařízení.", "Nastavení → Účet → PIN Signalu a „Zámek registrace“: zapni."),
            ifProblem = listOf("Odpoj neznámé zařízení.", "Zapni zámek registrace."),
            actions = listOf(SettingsAction("Otevřít Signal", ActionKind.LAUNCH_APP, SIGNAL)),
            requiresAnyPackage = listOf(SIGNAL),
        ),
        Guide(
            id = "man_meta", title = "Facebook / Messenger – kde jste přihlášeni", category = PeopleCategory.MESSAGING,
            checkCategory = Category.ACCOUNTS,
            what = "Zařízení přihlášená k účtu Facebook/Messenger.",
            why = "Přihlášené zařízení vidí zprávy v Messengeru.",
            steps = listOf("Facebook → Nabídka → Nastavení a soukromí → Centrum účtů → Heslo a zabezpečení → Kde jste přihlášeni."),
            ifProblem = listOf("Odhlas neznámá zařízení a změň heslo.", "Zapni dvoufázové ověření."),
            requiresAnyPackage = listOf(MESSENGER, FACEBOOK),
        ),
        Guide(
            id = "man_call_forwarding", title = "Přesměrování hovorů (kontrolní kódy)", category = PeopleCategory.PHONE,
            checkCategory = Category.PHONE,
            what = "Zda operátor přesměrovává tvé hovory na jiné číslo.",
            why = "Přesměrování umožňuje jiné osobě přijímat tvé hovory – a tím i hlasové ověřovací kódy bank a služeb.",
            steps = listOf(
                "Klepni na kód – otevře se telefon s předvyplněným kódem. NIC se nevolá automaticky, vytočení potvrdíš sám/sama.",
                "Operátor odpoví zprávou na obrazovce.",
                "„Nepřesměrováno“ / „Služba neaktivní“ = v pořádku.",
                "Přesměrování na číslo hlasové schránky tvého operátora je u *#61#, *#62# a *#67# běžné a v pořádku.",
                "Přesměrování na neznámé číslo = problém.",
            ),
            ifProblem = listOf(
                "Kód ##002# zruší VŠECHNA přesměrování (včetně hlasové schránky). Mění nastavení – použij ho vědomě.",
                "Kontaktuj operátora a zeptej se, kdo a kdy přesměrování nastavil.",
                "Změň heslo / zákaznický PIN u operátora.",
            ),
            codes = listOf(
                MmiCode("*#21#", "Stav bezpodmínečného přesměrování (všech hovorů)."),
                MmiCode("*#61#", "Přesměrování, když hovor nepřijmeš."),
                MmiCode("*#62#", "Přesměrování, když jsi nedostupný(á)."),
                MmiCode("*#67#", "Přesměrování, když máš obsazeno."),
                MmiCode("##002#", "ZRUŠÍ všechna přesměrování včetně hlasové schránky.", changesSettings = true),
            ),
            actions = listOf(SettingsAction("Nastavení hovorů", ActionKind.CALL_SETTINGS)),
        ),
        Guide(
            id = "man_sim_security", title = "Ochrana SIM a čísla u operátora", category = PeopleCategory.PHONE,
            checkCategory = Category.PHONE,
            what = "Zabezpečení proti výměně SIM (SIM swap) a převzetí čísla.",
            why = "Kdo převezme tvé číslo, dostane i SMS kódy k bance a e-mailu. Běžná aplikace výměnu SIM spolehlivě nezjistí.",
            steps = listOf(
                "Nastav PIN na SIM kartě (Nastavení → Zabezpečení → Zámek SIM karty).",
                "U operátora si nastav heslo/zákaznický PIN pro změny SIM a přenos čísla.",
                "Zkontroluj v samoobsluze operátora seznam aktivních SIM a eSIM na tvé číslo.",
                "Varovný signál: telefon náhle ukazuje „Bez služby“, i když ostatní signál mají.",
            ),
            ifProblem = listOf(
                "Okamžitě volej operátorovi z jiného telefonu.",
                "Z jiného zařízení změň hesla k e-mailu a bance.",
                "Kontaktuj banku.",
            ),
            actions = listOf(SettingsAction("Nastavení mobilní sítě", ActionKind.NETWORK)),
        ),
        Guide(
            id = "man_sms_2fa", title = "Účty zabezpečené SMS kódem", category = PeopleCategory.PHONE,
            checkCategory = Category.PHONE,
            what = "Které tvé účty používají SMS jako druhý faktor nebo k obnovení hesla.",
            why = "SMS ověření je nejslabší druh dvoufázového ověření – zneužitelné přes výměnu SIM nebo přesměrování.",
            steps = listOf(
                "Sepiš si důležité účty: e-mail, banka, Google, Apple/Microsoft, sociální sítě, komunikační aplikace.",
                "U každého otevři nastavení zabezpečení a zjisti, jakou metodu ověření používá.",
                "Kde to jde, přepni na přístupový klíč (passkey) nebo ověřovací aplikaci.",
            ),
            ifProblem = listOf("Prioritně přepni e-mail – přes něj lze obnovit většinu ostatních účtů."),
        ),
    )

    fun applicable(installed: Set<String>): List<Guide> =
        all.filter { g -> g.requiresAnyPackage == null || g.requiresAnyPackage.any { it in installed } }

    fun installedFamilyApps(installed: Set<String>): List<String> =
        FAMILY_LOCATION_APPS.filterKeys { it in installed }.values.toList()

    /** Převede ruční návod na výsledek kontroly. Neoznačená = MANUAL (šedá, nezapočítaná). */
    fun toResult(g: Guide, mark: ManualMark?, now: Long, installed: Set<String>): CheckResult {
        val extra = if (g.id == "man_family_location") " Nalezeno: " + installedFamilyApps(installed).joinToString() + "." else ""
        return CheckResult(
            id = g.id, title = g.title, category = g.checkCategory, what = g.what + extra,
            status = if (mark == null) CheckStatus.MANUAL else CheckStatus.DONE,
            source = Source.MANUAL, timestamp = mark?.ts ?: now, manual = true,
            summary = when {
                mark == null -> "Neověřeno. Tuto kontrolu musíš provést ručně podle návodu."
                mark.ok -> "Zkontrolováno uživatelem – bez problému."
                else -> "Uživatel nahlásil problém."
            },
            findings = if (mark != null && !mark.ok) listOf(
                Finding("manual:${g.id}", "Ruční kontrola: ${g.title}", "Při ruční kontrole jsi označil(a) problém.",
                    Severity.HIGH, Source.MANUAL, g.ifProblem.firstOrNull() ?: "Postupuj podle návodu."),
            ) else emptyList(),
            limits = "Výsledek je tak spolehlivý, jak pečlivě byla ruční kontrola provedena. Guardian tento údaj sám ověřit nemůže.",
            actions = g.actions,
        )
    }
}
