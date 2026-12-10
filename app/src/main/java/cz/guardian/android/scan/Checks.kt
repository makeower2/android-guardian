package cz.guardian.android.scan

import cz.guardian.android.device.DeviceInfo
import cz.guardian.android.device.DeviceProfile

class ScanInput(
    val apps: List<AppInfo>,
    val sys: SystemState,
    val device: DeviceProfile,
    val assessments: Map<String, AppAssessment>,
    val now: Long,
    val ownPackage: String,
    /** Otisk SIM z minulé kontroly (null = první kontrola). */
    val previousSim: String?,
) {
    val others = apps.filter { it.packageName != ownPackage }
    val userApps = others.filter { !it.isSystem }
    private val byPkg = apps.associateBy { it.packageName }
    fun label(pkg: String?): String = pkg?.let { byPkg[it]?.label ?: it } ?: "neznámá aplikace"
    fun isSystem(pkg: String) = byPkg[pkg]?.isSystem ?: false
}

/**
 * Automatické kontroly. Každá vrací pravdivý stav: pokud údaj nelze získat,
 * je výsledek RESTRICTED/UNSUPPORTED, nikdy „v pořádku“.
 */
object Checks {

    private val appSettings = { pkg: String -> SettingsAction("Otevřít nastavení aplikace", ActionKind.APP_DETAILS, pkg) }

    fun all(i: ScanInput): List<CheckResult> = listOf(
        ::location, ::backgroundLocation, ::microphone, ::camera, ::sms, ::callsAndContacts,
        ::notificationListeners, ::accessibility, ::deviceAdmins, ::appCombinations, ::remoteTools,
        ::usageAccess, ::overlay, ::vpn, ::installSources, ::developerOptions, ::screenLock,
        ::patchLevel, ::sim, ::profiles,
    ).map { check ->
        try {
            check(i)
        } catch (t: Throwable) {
            CheckResult(
                id = check.name, title = "Kontrola ${check.name}", category = Category.SYSTEM,
                what = "", status = CheckStatus.ERROR, source = Source.UNVERIFIABLE, timestamp = i.now,
                summary = "Kontrolu se nepodařilo provést (${t.javaClass.simpleName}). Výsledek není znám.",
            )
        }
    }

    // ---------------- Poloha ----------------

    fun location(i: ScanInput): CheckResult {
        val withLoc = i.others.filter { it.has(Perm.FINE) || it.has(Perm.COARSE) }
        val user = withLoc.filter { !it.isSystem }
        val findings = user.map {
            Finding(
                key = "loc:${it.packageName}", title = it.label,
                detail = if (it.has(Perm.FINE)) "Přesná poloha (GPS)" else "Přibližná poloha",
                severity = Severity.INFO, source = Source.AUTO, packageName = it.packageName,
                recommendation = "Pokud aplikace polohu ke své funkci nepotřebuje, odeber jí oprávnění.",
                action = appSettings(it.packageName),
            )
        }.toMutableList()
        if (i.sys.locationEnabled == false) {
            findings += Finding("loc:off", "Služba určování polohy je vypnutá", "Aplikace teď polohu nezískají.",
                Severity.INFO, Source.SYSTEM, "Bez akce.")
        }
        return CheckResult(
            id = "location", title = "Aplikace s přístupem k poloze", category = Category.LOCATION,
            what = "Které aplikace mají udělené oprávnění k přesné nebo přibližné poloze.",
            status = CheckStatus.DONE, source = Source.AUTO, timestamp = i.now, findings = findings,
            summary = "${user.size} uživatelských a ${withLoc.size - user.size} systémových aplikací má přístup k poloze.",
            limits = "Guardian vidí oprávnění aplikací v TOMTO telefonu. Nevidí, s kým sdílíš polohu uvnitř jiných aplikací (Google Maps, Life360…) – to je ruční kontrola v Centru přístupů osob.",
            actions = listOf(SettingsAction("Nastavení polohy", ActionKind.LOCATION), SettingsAction("Ochrana soukromí", ActionKind.PRIVACY)),
        )
    }

    fun backgroundLocation(i: ScanInput): CheckResult {
        if (i.device.sdk < 29) {
            val loc = i.userApps.filter { it.has(Perm.FINE) || it.has(Perm.COARSE) }
            return CheckResult(
                id = "bg_location", title = "Poloha na pozadí", category = Category.LOCATION,
                what = "Aplikace, které mohou zjišťovat polohu i když je nepoužíváš.",
                status = CheckStatus.DONE, source = Source.SYSTEM, timestamp = i.now,
                summary = "Android ${i.device.androidRelease} nerozlišuje polohu na pozadí – všech ${loc.size} uživatelských aplikací s polohou ji může získat kdykoli.",
                findings = loc.map {
                    Finding("bgloc:${it.packageName}", it.label, "Na této verzi Androidu = přístup kdykoli",
                        Severity.INFO, Source.SYSTEM, "Zvaž odebrání polohy aplikacím, které ji nepotřebují.", it.packageName, appSettings(it.packageName))
                },
                limits = "Samostatné oprávnění „Povolit vždy“ existuje až od Androidu 10.",
            )
        }
        val bg = i.userApps.filter { it.has(Perm.BACKGROUND) }
        return CheckResult(
            id = "bg_location", title = "Poloha na pozadí („Povolit vždy“)", category = Category.LOCATION,
            what = "Aplikace s oprávněním zjišťovat polohu i když je nepoužíváš.",
            status = CheckStatus.DONE, source = Source.AUTO, timestamp = i.now,
            summary = if (bg.isEmpty()) "Žádná uživatelská aplikace nemá polohu „Povolit vždy“." else "${bg.size} uživatelských aplikací má polohu „Povolit vždy“.",
            findings = bg.map {
                Finding("bgloc:${it.packageName}", it.label, "Poloha i na pozadí – může tě sledovat průběžně.",
                    Severity.LOW, Source.AUTO, "Pokud nejde o aplikaci, které věříš (navigace, hledání zařízení), přepni na „Jen při používání“ nebo odeber.",
                    it.packageName, appSettings(it.packageName))
            },
            actions = listOf(SettingsAction("Ochrana soukromí", ActionKind.PRIVACY)),
        )
    }

    // ---------------- Mikrofon a kamera ----------------

    private fun sensor(i: ScanInput, id: String, perm: String, name: String): CheckResult {
        val all = i.others.filter { it.has(perm) }
        val user = all.filter { !it.isSystem }
        return CheckResult(
            id = id, title = "Aplikace s přístupem k: $name", category = Category.MIC_CAMERA,
            what = "Aplikace s uděleným oprávněním k zařízení „$name“.",
            status = CheckStatus.DONE, source = Source.AUTO, timestamp = i.now,
            summary = "${user.size} uživatelských a ${all.size - user.size} systémových aplikací má oprávnění „$name“.",
            findings = user.map {
                Finding("$id:${it.packageName}", it.label, "Oprávnění „$name“ uděleno",
                    Severity.INFO, Source.AUTO, "Odeber, pokud ho aplikace ke své funkci nepotřebuje.", it.packageName, appSettings(it.packageName))
            },
            limits = buildString {
                append("Zda je oprávnění „vždy“ nebo „jen při používání“, Android běžné aplikaci u cizích aplikací neprozradí (AppOps jiných aplikací jsou nepřístupné). ")
                append("Guardian nezaznamenává každé použití $name – to umí jen systém. ")
                if (i.device.sdk >= 31) append("Na tvém Androidu ukazuje systém zelenou tečku při použití a historii v přehledu ochrany soukromí.")
                else append("Systémový indikátor a historie přístupů jsou dostupné až od Androidu 12.")
            },
            actions = listOf(SettingsAction("Historie přístupů (ochrana soukromí)", ActionKind.PRIVACY)),
        )
    }

    fun microphone(i: ScanInput) = sensor(i, "mic", Perm.MIC, "mikrofon")
    fun camera(i: ScanInput) = sensor(i, "camera", Perm.CAMERA, "kamera")

    // ---------------- SMS, hovory, oznámení ----------------

    fun sms(i: ScanInput): CheckResult {
        val def = i.sys.defaultSms
        val readers = i.userApps.filter {
            it.packageName != def && (it.has(Perm.READ_SMS) || it.has(Perm.RECEIVE_SMS) || it.has(Perm.RECEIVE_MMS))
        }
        val findings = readers.map {
            Finding("sms:${it.packageName}", it.label,
                "Může číst nebo přijímat SMS, ačkoli není výchozí SMS aplikací. SMS obsahují i ověřovací kódy k účtům.",
                Severity.MEDIUM, Source.AUTO,
                "Pokud aplikaci SMS nepotřebuje (např. ji neznáš), odeber oprávnění nebo ji odinstaluj.",
                it.packageName, appSettings(it.packageName))
        }.toMutableList()
        findings += Finding("sms:default", "Výchozí SMS aplikace: ${if (def == null) "nezjištěna" else i.label(def)}",
            "Výchozí SMS aplikace smí číst všechny SMS – to je v pořádku, pokud ji znáš.",
            Severity.INFO, Source.SYSTEM, "Ověř, že jde o aplikaci, kterou jsi zvolil(a).",
            def, SettingsAction("Výchozí aplikace", ActionKind.DEFAULT_APPS))
        return CheckResult(
            id = "sms", title = "Přístup k SMS", category = Category.MESSAGES,
            what = "Aplikace s oprávněním číst nebo přijímat SMS a výchozí SMS aplikace.",
            status = CheckStatus.DONE, source = Source.AUTO, timestamp = i.now, findings = findings,
            summary = if (readers.isEmpty()) "Kromě výchozí SMS aplikace nemá přístup k SMS žádná uživatelská aplikace."
            else "${readers.size} aplikací kromě výchozí může číst SMS.",
            limits = "Guardian obsah SMS nečte a nemá k němu oprávnění.",
        )
    }

    fun callsAndContacts(i: ScanInput): CheckResult {
        val dialer = i.sys.defaultDialer
        val callLog = i.userApps.filter { it.packageName != dialer && (it.has(Perm.CALL_LOG) || it.has(Perm.OUTGOING_CALLS)) }
        val contacts = i.userApps.filter { it.has(Perm.CONTACTS) }
        val findings = callLog.map {
            Finding("calllog:${it.packageName}", it.label, "Může číst výpis hovorů nebo sledovat odchozí hovory.",
                Severity.LOW, Source.AUTO, "Odeber, pokud aplikace není telefonní nebo blokátor hovorů, kterému věříš.",
                it.packageName, appSettings(it.packageName))
        }.toMutableList()
        if (contacts.isNotEmpty()) {
            findings += Finding("contacts:summary", "Přístup ke kontaktům: ${contacts.size} aplikací",
                contacts.take(12).joinToString { it.label } + if (contacts.size > 12) " a další…" else "",
                Severity.INFO, Source.AUTO, "Běžné u komunikačních aplikací. Podrobnosti v záložce Aplikace.")
        }
        return CheckResult(
            id = "calls", title = "Hovory a kontakty", category = Category.MESSAGES,
            what = "Aplikace s přístupem k výpisu hovorů, odchozím hovorům a kontaktům.",
            status = CheckStatus.DONE, source = Source.AUTO, timestamp = i.now, findings = findings,
            summary = "${callLog.size} aplikací (mimo výchozí telefon) vidí hovory, ${contacts.size} vidí kontakty.",
            actions = listOf(SettingsAction("Nastavení hovorů", ActionKind.CALL_SETTINGS)),
        )
    }

    fun notificationListeners(i: ScanInput): CheckResult {
        val set = i.sys.notificationListeners ?: return CheckResult(
            id = "notif_listeners", title = "Přístup k oznámením", category = Category.MESSAGES,
            what = "Aplikace, které čtou všechna oznámení.", status = CheckStatus.RESTRICTED,
            source = Source.UNVERIFIABLE, timestamp = i.now,
            summary = "Systém tento údaj nevydal. Zkontroluj ručně.",
            actions = listOf(SettingsAction("Otevřít přístup k oznámením", ActionKind.NOTIF_LISTENERS)),
        )
        val others = set.filter { it != i.ownPackage }
        return CheckResult(
            id = "notif_listeners", title = "Přístup k oznámením", category = Category.MESSAGES,
            what = "Aplikace, které mohou číst obsah VŠECH oznámení – včetně zpráv a ověřovacích kódů.",
            status = CheckStatus.DONE, source = Source.AUTO, timestamp = i.now,
            summary = if (others.isEmpty()) "Žádná aplikace nemá přístup k oznámením." else "${others.size} aplikací čte oznámení.",
            findings = others.map {
                val sys = i.isSystem(it)
                Finding("notif:$it", i.label(it),
                    "Může číst text všech oznámení (zprávy, kódy, e-maily).",
                    if (sys) Severity.INFO else Severity.MEDIUM, Source.AUTO,
                    "Legitimní např. pro chytré hodinky. Pokud aplikaci neznáš, odeber jí přístup k oznámením.",
                    it, SettingsAction("Přístup k oznámením", ActionKind.NOTIF_LISTENERS))
            },
            actions = listOf(SettingsAction("Otevřít přístup k oznámením", ActionKind.NOTIF_LISTENERS)),
        )
    }

    // ---------------- Vzdálený přístup ----------------

    fun accessibility(i: ScanInput): CheckResult {
        val set = i.sys.accessibility ?: return CheckResult(
            id = "accessibility", title = "Služby usnadnění přístupu", category = Category.REMOTE,
            what = "Služby, které vidí obsah obrazovky a mohou ovládat telefon.", status = CheckStatus.RESTRICTED,
            source = Source.UNVERIFIABLE, timestamp = i.now, summary = "Systém tento údaj nevydal. Zkontroluj ručně.",
            actions = listOf(SettingsAction("Otevřít usnadnění přístupu", ActionKind.ACCESSIBILITY)),
        )
        return CheckResult(
            id = "accessibility", title = "Služby usnadnění přístupu", category = Category.REMOTE,
            what = "Aktivní služby usnadnění – vidí vše na obrazovce, čtou psaný text a mohou klikat za tebe.",
            status = CheckStatus.DONE, source = Source.AUTO, timestamp = i.now,
            summary = if (set.isEmpty()) "Žádná služba usnadnění není zapnutá." else "Zapnuto: ${set.size}.",
            findings = set.map {
                val sys = i.isSystem(it)
                Finding("acc:$it", i.label(it),
                    if (sys) "Systémová služba usnadnění (předinstalovaná)." else "Uživatelská aplikace s plnou kontrolou nad obrazovkou.",
                    if (sys) Severity.INFO else Severity.MEDIUM, Source.AUTO,
                    "Nejčastější cesta, jak stalkerware čte zprávy. Pokud jsi službu nezapínal(a) ty, vypni ji a aplikaci odinstaluj.",
                    it, SettingsAction("Otevřít usnadnění přístupu", ActionKind.ACCESSIBILITY))
            },
            actions = listOf(SettingsAction("Otevřít usnadnění přístupu", ActionKind.ACCESSIBILITY)),
        )
    }

    fun deviceAdmins(i: ScanInput): CheckResult {
        val set = i.sys.deviceAdmins ?: return CheckResult(
            id = "device_admin", title = "Správci zařízení", category = Category.REMOTE,
            what = "Aplikace s právy správce zařízení.", status = CheckStatus.RESTRICTED,
            source = Source.UNVERIFIABLE, timestamp = i.now, summary = "Systém tento údaj nevydal.",
            actions = listOf(SettingsAction("Otevřít správce zařízení", ActionKind.DEVICE_ADMIN)),
        )
        return CheckResult(
            id = "device_admin", title = "Správci zařízení", category = Category.REMOTE,
            what = "Aplikace s právy správce – mohou zamknout/vymazat telefon a bránit své odinstalaci.",
            status = CheckStatus.DONE, source = Source.AUTO, timestamp = i.now,
            summary = if (set.isEmpty()) "Žádný aktivní správce zařízení." else "Aktivní správci: ${set.size}.",
            findings = set.map {
                val sys = i.isSystem(it)
                Finding("admin:$it", i.label(it),
                    if (sys) "Předinstalovaný správce (např. hledání zařízení)." else "Uživatelská aplikace s právy správce zařízení.",
                    if (sys) Severity.INFO else Severity.MEDIUM, Source.AUTO,
                    "Pokud správce neznáš, odeber mu práva správce a poté aplikaci odinstaluj.",
                    it, SettingsAction("Otevřít správce zařízení", ActionKind.DEVICE_ADMIN))
            },
            actions = listOf(SettingsAction("Otevřít správce zařízení", ActionKind.DEVICE_ADMIN)),
        )
    }

    fun appCombinations(i: ScanInput): CheckResult {
        val flagged = i.assessments.values
            .filter { it.level == RiskLevel.SUSPICIOUS || it.level == RiskLevel.UNUSUAL }
            .sortedByDescending { it.points }
        return CheckResult(
            id = "app_risk", title = "Rizikové kombinace oprávnění", category = Category.REMOTE,
            what = "Hodnocení každé aplikace podle kombinace oprávnění, skrytí ikony a zdroje instalace – ne podle názvu.",
            status = CheckStatus.DONE, source = Source.AUTO, timestamp = i.now,
            summary = if (flagged.isEmpty()) "Žádná aplikace nemá podezřelou ani neobvyklou kombinaci oprávnění."
            else "${flagged.count { it.level == RiskLevel.SUSPICIOUS }} podezřelých a ${flagged.count { it.level == RiskLevel.UNUSUAL }} neobvyklých konfigurací.",
            findings = flagged.map { a ->
                Finding("risk:${a.app.packageName}:${a.level}", "${a.app.label} – ${a.level.label}",
                    (a.reasons + ("Oprávnění: " + (a.privileged + a.capabilities).joinToString())).joinToString("\n"),
                    if (a.level == RiskLevel.SUSPICIOUS) Severity.HIGH else Severity.MEDIUM, Source.AUTO,
                    "Nejde o důkaz špehování. Ověř, zda aplikaci znáš a instaloval(a) jsi ji ty. Pokud ne: odeber oprávnění, odeber práva správce a odinstaluj ji.",
                    a.app.packageName, appSettings(a.app.packageName))
            },
            limits = "Pokročilý spyware může využívat systémová oprávnění nebo zranitelnosti, které běžná aplikace nevidí. Prázdný výsledek není záruka čistého telefonu.",
        )
    }

    fun remoteTools(i: ScanInput): CheckResult {
        val acc = i.sys.accessibility ?: emptySet()
        val tools = i.others.filter { it.packageName in RiskEngine.REMOTE_TOOLS }
        return CheckResult(
            id = "remote_tools", title = "Aplikace pro vzdálený přístup", category = Category.REMOTE,
            what = "Nainstalované nástroje pro vzdálené zobrazení nebo ovládání telefonu (TeamViewer, AnyDesk, AirDroid…).",
            status = CheckStatus.DONE, source = Source.AUTO, timestamp = i.now,
            summary = if (tools.isEmpty()) "Žádný známý nástroj pro vzdálený přístup není nainstalován." else "Nainstalováno: ${tools.size}.",
            findings = tools.map {
                val active = it.packageName in acc
                Finding("remote:${it.packageName}:$active", it.label,
                    if (active) "Má zapnutou službu usnadnění – může telefon vzdáleně OVLÁDAT." else "Nástroj je nainstalován; zapnutá služba usnadnění nebyla zjištěna.",
                    if (active) Severity.HIGH else Severity.LOW, Source.AUTO,
                    "Pokud jsi ho neinstaloval(a) ty (nebo podpora, které věříš), odinstaluj ho. Častý trik podvodníků: „technik banky“ vás nechá nainstalovat AnyDesk.",
                    it.packageName, appSettings(it.packageName))
            },
            limits = "Seznam obsahuje jen známé nástroje. Jiné aplikace mohou vzdálený přístup umožňovat také – viz kombinace oprávnění a služby usnadnění.",
        )
    }

    private fun requestedOnly(i: ScanInput, id: String, perm: String, title: String, what: String, action: SettingsAction): CheckResult {
        val apps = i.userApps.filter { it.requests(perm) }
        return CheckResult(
            id = id, title = title, category = Category.REMOTE, what = what,
            status = CheckStatus.DONE, source = Source.UNVERIFIABLE, timestamp = i.now,
            summary = "${apps.size} uživatelských aplikací o toto oprávnění žádá. Zda ho mají skutečně povolené, musíš ověřit v nastavení.",
            findings = apps.map {
                Finding("$id:${it.packageName}", it.label, "Žádá oprávnění (stav nelze ověřit).",
                    Severity.INFO, Source.UNVERIFIABLE, "Zkontroluj v nastavení, zda je povoleno, a pokud ho aplikace nepotřebuje, vypni ho.",
                    it.packageName, action)
            },
            limits = "Jde o „speciální přístup“ řízený přes AppOps. Jeho skutečný stav u cizích aplikací běžná aplikace nevidí.",
            actions = listOf(action),
        )
    }

    fun usageAccess(i: ScanInput) = requestedOnly(i, "usage_access", Perm.USAGE_STATS, "Přístup k údajům o používání",
        "Aplikace, které mohou vidět, jaké aplikace a kdy používáš.", SettingsAction("Otevřít přístup k údajům o používání", ActionKind.USAGE_ACCESS))

    fun overlay(i: ScanInput) = requestedOnly(i, "overlay", Perm.OVERLAY, "Zobrazení přes jiné aplikace",
        "Aplikace, které mohou kreslit přes ostatní aplikace (lze zneužít k falešným oknům).", SettingsAction("Otevřít zobrazení přes aplikace", ActionKind.OVERLAY))

    fun vpn(i: ScanInput): CheckResult {
        val active = i.sys.vpnActive
        val vpnApps = i.sys.vpnApps.filter { it != i.ownPackage && !i.isSystem(it) }
        val findings = mutableListOf<Finding>()
        if (active == true) {
            val owner = i.sys.alwaysOnVpnApp
            findings += Finding("vpn:active", "VPN je právě aktivní",
                "Veškerý síťový provoz telefonu prochází VPN. " +
                    (if (owner != null) "Trvalá VPN: ${i.label(owner)}." else "Kterou aplikací, systém běžné aplikaci neprozradí."),
                Severity.LOW, Source.AUTO,
                "Pokud VPN nepoužíváš vědomě (firemní, soukromá), zjisti v nastavení VPN, čí je, a vypni ji.",
                owner, SettingsAction("Otevřít nastavení VPN", ActionKind.VPN))
        }
        vpnApps.forEach {
            findings += Finding("vpnapp:$it", i.label(it), "Aplikace umí vytvořit VPN.",
                Severity.INFO, Source.AUTO, "Běžné u VPN, firewallů a blokátorů reklam. Ověř, že ji znáš.", it, appSettings(it))
        }
        return CheckResult(
            id = "vpn", title = "VPN", category = Category.REMOTE,
            what = "Zda je aktivní VPN a které aplikace mohou VPN vytvořit.",
            status = if (active == null) CheckStatus.RESTRICTED else CheckStatus.DONE,
            source = if (active == null) Source.UNVERIFIABLE else Source.AUTO, timestamp = i.now, findings = findings,
            summary = when (active) {
                null -> "Stav VPN se nepodařilo zjistit."
                true -> "VPN je aktivní. Aplikací s VPN: ${vpnApps.size}."
                false -> "VPN není aktivní. Aplikací s VPN: ${vpnApps.size}."
            },
            actions = listOf(SettingsAction("Otevřít nastavení VPN", ActionKind.VPN)),
        )
    }

    fun installSources(i: ScanInput): CheckResult {
        val outside = i.userApps.filter { app ->
            InstallSource.isOutsideStore(app.installer) &&
                (i.assessments[app.packageName]?.level ?: RiskLevel.NONE) != RiskLevel.NONE
        }
        val installers = i.userApps.filter { it.requests(Perm.INSTALL) }
        val findings = outside.map {
            Finding("sideload:${it.packageName}", it.label,
                "${InstallSource.describe(it.installer)}; má citlivá oprávnění.",
                if (it.installer == InstallSource.ADB) Severity.MEDIUM else Severity.LOW, Source.AUTO,
                "Stalkerware se instaluje ručně, protože v obchodech není. Pokud si instalaci nepamatuješ, prověř aplikaci.",
                it.packageName, appSettings(it.packageName))
        } + installers.map {
            Finding("installer:${it.packageName}", it.label, "Žádá o možnost instalovat další aplikace (stav nelze ověřit).",
                Severity.INFO, Source.UNVERIFIABLE, "Povol jen prohlížeči nebo správci souborů, které věříš, a jen dočasně.",
                it.packageName, SettingsAction("Instalace z neznámých zdrojů", ActionKind.UNKNOWN_SOURCES))
        }
        return CheckResult(
            id = "install_sources", title = "Instalace mimo obchod", category = Category.REMOTE,
            what = "Aplikace s citlivými oprávněními nainstalované mimo obchod a aplikace, které mohou instalovat další aplikace.",
            status = CheckStatus.DONE, source = Source.AUTO, timestamp = i.now, findings = findings,
            summary = "${outside.size} citlivých aplikací mimo obchod, ${installers.size} aplikací žádá o instalaci dalších.",
            limits = "Zdroj instalace u předinstalovaných a starších aplikací často není znám.",
            actions = listOf(SettingsAction("Instalace z neznámých zdrojů", ActionKind.UNKNOWN_SOURCES)),
        )
    }

    // ---------------- Nastavení systému ----------------

    fun developerOptions(i: ScanInput): CheckResult {
        val s = i.sys
        if (s.devOptions == null && s.adb == null) return CheckResult(
            id = "dev_options", title = "Možnosti vývojáře a ladění USB", category = Category.SYSTEM,
            what = "Zda je zapnuté ladění, které umožňuje ovládat telefon z počítače.", status = CheckStatus.RESTRICTED,
            source = Source.UNVERIFIABLE, timestamp = i.now, summary = "Údaj se nepodařilo přečíst.",
        )
        val f = mutableListOf<Finding>()
        val dev = SettingsAction("Otevřít možnosti vývojáře", ActionKind.DEV_OPTIONS)
        if (s.adbWifi == true) f += Finding("adb:wifi", "Bezdrátové ladění je ZAPNUTÉ",
            "Kdokoli s předchozím spárováním ve stejné síti může telefon ovládat a instalovat aplikace.",
            Severity.HIGH, Source.AUTO, "Pokud ho právě nepoužíváš, vypni ho.", action = dev)
        if (s.adb == true) f += Finding("adb:usb", "Ladění USB je zapnuté",
            "Přes kabel lze z důvěryhodného počítače instalovat aplikace a číst data.",
            Severity.MEDIUM, Source.AUTO, "Pokud nevyvíjíš aplikace, vypni ladění USB.", action = dev)
        else if (s.devOptions == true) f += Finding("dev:on", "Možnosti vývojáře jsou zapnuté",
            "Samy o sobě nejsou riziko, ale umožňují zapnout ladění.", Severity.LOW, Source.AUTO, "Pokud je nepoužíváš, vypni je.", action = dev)
        return CheckResult(
            id = "dev_options", title = "Možnosti vývojáře a ladění USB", category = Category.SYSTEM,
            what = "Zda je zapnuté ladění, které umožňuje ovládat telefon z počítače.",
            status = CheckStatus.DONE, source = Source.AUTO, timestamp = i.now, findings = f,
            summary = if (f.isEmpty()) "Ladění je vypnuté." else f.first().title + ".",
            limits = if (s.adbWifi == null) "Stav bezdrátového ladění systém nevydal." else null,
        )
    }

    fun screenLock(i: ScanInput): CheckResult {
        val v = i.sys.screenLock
        return CheckResult(
            id = "screen_lock", title = "Zámek obrazovky", category = Category.SYSTEM,
            what = "Zda je telefon chráněn PINem, heslem, gestem nebo biometrikou.",
            status = if (v == null) CheckStatus.RESTRICTED else CheckStatus.DONE,
            source = if (v == null) Source.UNVERIFIABLE else Source.AUTO, timestamp = i.now,
            summary = when (v) { null -> "Nelze ověřit."; true -> "Telefon má zabezpečený zámek."; false -> "Telefon NEMÁ zabezpečený zámek." },
            findings = if (v == false) listOf(Finding("lock:none", "Bez zámku obrazovky",
                "Kdokoli s fyzickým přístupem může během chvíle nainstalovat sledovací aplikaci.",
                Severity.HIGH, Source.AUTO, "Nastav PIN (alespoň 6 číslic) nebo heslo, které nikdo nezná.",
                action = SettingsAction("Otevřít zabezpečení", ActionKind.SECURITY))) else emptyList(),
            limits = "Guardian nezjistí, zda tvůj PIN zná jiná osoba. Pokud to připadá v úvahu, změň ho.",
        )
    }

    fun patchLevel(i: ScanInput): CheckResult {
        val age = DeviceInfo.patchAgeDays(i.device.securityPatch)
        val f = when {
            age == null -> null
            age > 730 -> Severity.HIGH
            age > 365 -> Severity.MEDIUM
            age > 180 -> Severity.LOW
            else -> null
        }?.let {
            Finding("patch:${i.device.securityPatch}", "Bezpečnostní záplata je stará ${age!! / 30} měsíců",
                "Starší systém má známé zranitelnosti, které může zneužít pokročilý spyware.",
                it, Source.SYSTEM, "Zkontroluj aktualizace systému. Pokud výrobce už aktualizace nevydává, zvaž výměnu telefonu.",
                action = SettingsAction("Otevřít zabezpečení", ActionKind.SECURITY))
        }
        return CheckResult(
            id = "patch", title = "Bezpečnostní aktualizace", category = Category.SYSTEM,
            what = "Datum poslední bezpečnostní záplaty systému.",
            status = if (age == null) CheckStatus.UNSUPPORTED else CheckStatus.DONE,
            source = Source.SYSTEM, timestamp = i.now, findings = listOfNotNull(f),
            summary = "Úroveň záplaty: ${i.device.securityPatch ?: "nezjištěna"}" + (age?.let { " (stáří $it dní)" } ?: ""),
        )
    }

    fun sim(i: ScanInput): CheckResult {
        val s = i.sys.sim
        if (!i.sys.hasTelephony || s == null) return CheckResult(
            id = "sim", title = "SIM / eSIM", category = Category.PHONE,
            what = "Stav SIM a změny operátora mezi kontrolami.",
            status = CheckStatus.UNSUPPORTED, source = Source.SYSTEM, timestamp = i.now,
            summary = if (!i.sys.hasTelephony) "Zařízení nemá telefonní modul." else "Údaje o SIM se nepodařilo přečíst.",
        )
        val f = mutableListOf<Finding>()
        if (i.previousSim != null && i.previousSim != s.fingerprint) {
            f += Finding("sim:change:${s.fingerprint}", "Od minulé kontroly se změnil stav SIM nebo operátor",
                "Nyní: ${s.stateLabel}, operátor ${s.operatorName ?: s.operator ?: "nezjištěn"}.",
                Severity.MEDIUM, Source.AUTO,
                "Pokud jsi SIM neměnil(a) ani necestoval(a), a telefon navíc ztratil signál, kontaktuj neprodleně operátora – může jít o výměnu SIM (SIM swap).")
        }
        if (s.state == android.telephony.TelephonyManager.SIM_STATE_ABSENT) {
            f += Finding("sim:absent", "SIM karta není vložena", "", Severity.INFO, Source.SYSTEM, "Bez akce, pokud je to záměr.")
        }
        return CheckResult(
            id = "sim", title = "SIM / eSIM", category = Category.PHONE,
            what = "Stav SIM a změny operátora mezi kontrolami.",
            status = CheckStatus.DONE, source = Source.SYSTEM, timestamp = i.now, findings = f,
            summary = "${s.stateLabel}; operátor ${s.operatorName ?: "nezjištěn"}" +
                (s.slots?.let { "; slotů: $it" } ?: "") + (s.esimEnabled?.let { if (it) "; eSIM podporována" else "" } ?: ""),
            limits = "Bez dalších oprávnění Android nevydá číslo ani identifikátor SIM. Změna operátora sama o sobě není důkaz zneužití; výměnu SIM nejspolehlivěji odhalí ztráta signálu a ověření u operátora.",
            actions = listOf(SettingsAction("Nastavení mobilní sítě", ActionKind.NETWORK)),
        )
    }

    fun profiles(i: ScanInput): CheckResult {
        val n = i.sys.userProfiles
        return CheckResult(
            id = "profiles", title = "Pracovní a další profily", category = Category.SYSTEM,
            what = "Zda telefon obsahuje pracovní profil spravovaný organizací.",
            status = if (n == null) CheckStatus.RESTRICTED else CheckStatus.DONE,
            source = if (n == null) Source.UNVERIFIABLE else Source.AUTO, timestamp = i.now,
            summary = when { n == null -> "Nelze ověřit."; n > 1 -> "Telefon má $n profily."; else -> "Pouze osobní profil." },
            findings = if (n != null && n > 1) listOf(Finding("profiles:$n", "Existuje další profil (např. pracovní)",
                "Organizace, která pracovní profil spravuje, vidí data v něm – ne v osobním profilu.",
                Severity.INFO, Source.AUTO, "Pokud pracovní profil neznáš, zjisti v Nastavení → Účty, kdo ho spravuje.",
                action = SettingsAction("Otevřít zabezpečení", ActionKind.SECURITY))) else emptyList(),
        )
    }
}
