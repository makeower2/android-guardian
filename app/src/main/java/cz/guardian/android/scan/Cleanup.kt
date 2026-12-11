package cz.guardian.android.scan

data class CleanupStep(
    val id: String,
    val group: String,
    val title: String,
    val why: String,
    val steps: List<String>,
    val actions: List<SettingsAction> = emptyList(),
    val requiresAnyPackage: List<String>? = null,
)

/**
 * „Úklid přístupů“: místo hledání cizích přihlášení se odhlásí VŠECHNA ostatní zařízení
 * a změní hesla. Funguje i na přístupy, které vznikly dávno a které nejdou poznat.
 */
object Cleanup {
    const val REMINDER_DAYS = 30L

    val all: List<CleanupStep> = listOf(
        CleanupStep("google_password", "Google účet", "Změň heslo k účtu Google",
            "Změna hesla odhlásí většinu ostatních zařízení, včetně těch, o kterých nevíš. Nové heslo nesmí nikdo znát a nesmí být použité jinde.",
            listOf("Otevři odkaz a zadej nové heslo (aspoň 12 znaků, nikde jinde nepoužité).", "Heslo nikomu neříkej a neukládej ho do poznámek v telefonu."),
            listOf(SettingsAction("Změnit heslo Google", ActionKind.URL, "https://myaccount.google.com/signinoptions/password"))),
        CleanupStep("google_devices", "Google účet", "Odhlas všechna ostatní zařízení",
            "Některá zařízení (např. chytré reproduktory, televize) zůstanou přihlášená i po změně hesla.",
            listOf("Otevři seznam zařízení.", "U KAŽDÉHO zařízení kromě tohoto telefonu zvol „Odhlásit se“ – i u těch, která poznáváš; pak se znovu přihlásíš sám/sama."),
            listOf(SettingsAction("Zařízení účtu Google", ActionKind.URL, "https://myaccount.google.com/device-activity"))),
        CleanupStep("google_recovery", "Google účet", "Zkontroluj obnovovací telefon a e-mail",
            "Útočník si často přidá vlastní obnovovací číslo, aby se dostal zpět i po změně hesla.",
            listOf("V části Zabezpečení zkontroluj „Telefon pro obnovení“ a „E-mail pro obnovení“.", "Cokoli, co není tvoje, smaž."),
            listOf(SettingsAction("Zabezpečení účtu Google", ActionKind.URL, "https://myaccount.google.com/security"))),
        CleanupStep("google_2fa", "Google účet", "Zapni dvoufázové ověření",
            "I když někdo zjistí heslo, bez druhého kroku se nepřihlásí. Nejlepší je přístupový klíč nebo výzva v telefonu, ne SMS.",
            listOf("Zapni dvoufázové ověření.", "Přidej přístupový klíč (passkey) nebo výzvu Google v telefonu.", "Odeber čísla a zařízení, která nejsou tvoje."),
            listOf(SettingsAction("Dvoufázové ověření", ActionKind.URL, "https://myaccount.google.com/signinoptions/two-step-verification"))),
        CleanupStep("google_thirdparty", "Google účet", "Odeber aplikace s přístupem k účtu",
            "Aplikace třetích stran mohou mít trvalý přístup k e-mailu, kontaktům nebo poloze i po změně hesla.",
            listOf("Projdi „Aplikace a služby třetích stran“.", "Odeber přístup všemu, co neznáš nebo nepoužíváš."),
            listOf(SettingsAction("Aplikace s přístupem", ActionKind.URL, "https://myaccount.google.com/connections"))),
        CleanupStep("maps_sharing", "Poloha", "Zastav neznámé sdílení polohy",
            "Sdílení polohy v Google Maps běží i po změně hesla.",
            listOf("Google Maps → profilový obrázek → Sdílení polohy.", "U každé osoby, o které nevíš nebo nechceš, zvol „Zastavit“."),
            listOf(SettingsAction("Otevřít Google Maps", ActionKind.LAUNCH_APP, Guides.MAPS)), listOf(Guides.MAPS)),
        CleanupStep("whatsapp", "WhatsApp", "Odhlas všechna propojená zařízení a nastav PIN",
            "Propojený počítač čte všechny zprávy. Změna hesla tu nepomůže – WhatsApp heslo nemá.",
            listOf("WhatsApp → ⋮ → Propojená zařízení.", "Klepni na KAŽDÉ zařízení → Odhlásit.", "Nastavení → Účet → Dvoufázové ověření → Zapnout a nastav vlastní PIN."),
            listOf(SettingsAction("Otevřít WhatsApp", ActionKind.LAUNCH_APP, Guides.WHATSAPP)), listOf(Guides.WHATSAPP, Guides.WHATSAPP_BUSINESS)),
        CleanupStep("telegram", "Telegram", "Ukonči všechny ostatní relace a nastav heslo",
            "Přihlášená relace vidí celou historii běžných chatů.",
            listOf("Telegram → Nastavení → Zařízení → „Ukončit všechny ostatní relace“.", "Nastavení → Soukromí a zabezpečení → Dvoufázové ověření → nastav heslo."),
            listOf(SettingsAction("Otevřít Telegram", ActionKind.LAUNCH_APP, Guides.TELEGRAM)), listOf(Guides.TELEGRAM, "org.telegram.messenger.web", "org.thunderdog.challegram")),
        CleanupStep("signal", "Signal", "Odpoj propojená zařízení a zapni zámek registrace",
            "Propojené zařízení dostává všechny nové zprávy.",
            listOf("Signal → Nastavení → Propojená zařízení → odpoj všechna.", "Nastavení → Účet → Zámek registrace → zapnout."),
            listOf(SettingsAction("Otevřít Signal", ActionKind.LAUNCH_APP, Guides.SIGNAL)), listOf(Guides.SIGNAL)),
        CleanupStep("meta", "Facebook / Messenger", "Odhlas ostatní zařízení a změň heslo",
            "Přihlášené zařízení vidí zprávy v Messengeru.",
            listOf("Facebook → Nastavení → Centrum účtů → Heslo a zabezpečení → Kde jste přihlášeni → odhlásit vše ostatní.", "Změň heslo a zapni dvoufázové ověření."),
            requiresAnyPackage = listOf(Guides.MESSENGER, Guides.FACEBOOK, "com.instagram.android")),
        CleanupStep("samsung", "Účet Samsung", "Změň heslo k účtu Samsung a odhlas zařízení",
            "Přes účet Samsung lze vidět polohu telefonu (Najít můj mobil).",
            listOf("Nastavení → účet Samsung → Zabezpečení a soukromí → změň heslo.", "V seznamu zařízení odhlas vše, co neznáš."),
            requiresAnyPackage = listOf(Guides.SAMSUNG_ACCOUNT)),
        CleanupStep("phone_lock", "Telefon", "Změň PIN telefonu",
            "Kdo zná tvůj PIN, může během chvíle nainstalovat sledovací aplikaci nebo vypnout ochranu.",
            listOf("Nastav nový PIN (aspoň 6 číslic) nebo heslo, které nikdo nezná.", "Odeber otisky prstů a obličeje, které nejsou tvoje."),
            listOf(SettingsAction("Zabezpečení telefonu", ActionKind.SECURITY))),
        CleanupStep("call_forwarding", "Telefonní číslo", "Zkontroluj přesměrování hovorů",
            "Přesměrováním lze přijímat tvé hovory a hlasové ověřovací kódy.",
            listOf("V Centru přístupů otevři „Přesměrování hovorů“ a ověř kód *#21#.", "Na operátorovi si nastav heslo pro změny SIM."),
            listOf(SettingsAction("Nastavení hovorů", ActionKind.CALL_SETTINGS))),
    )

    fun applicable(installed: Set<String>): List<CleanupStep> =
        all.filter { s -> s.requiresAnyPackage == null || s.requiresAnyPackage.any { it in installed } }
}
