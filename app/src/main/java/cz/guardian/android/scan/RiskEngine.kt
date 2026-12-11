package cz.guardian.android.scan

enum class RiskLevel(val label: String) {
    NONE("Bez citlivých oprávnění"),
    NORMAL("Běžná aplikace s citlivým oprávněním"),
    UNUSUAL("Neobvyklá kombinace oprávnění"),
    SUSPICIOUS("Podezřelá konfigurace"),
}

data class AppAssessment(
    val app: AppInfo,
    val level: RiskLevel,
    val points: Int,
    /** Udělená citlivá oprávnění (lidsky). */
    val capabilities: List<String>,
    /** Aktivní privilegované přístupy (usnadnění, správce, oznámení). */
    val privileged: List<String>,
    /** Oprávnění, o která aplikace žádá, ale jejich stav běžná aplikace nevidí. */
    val requestedOnly: List<String>,
    val reasons: List<String>,
    val remoteTool: Boolean,
    val sourceLabel: String,
)

/**
 * Hodnocení podle KOMBINACE oprávnění a konfigurace, ne podle názvu (bod 10 zadání).
 * Výsledek nikdy neříká „spyware“ – jen jak neobvyklá je konfigurace.
 */
object RiskEngine {

    /** Známé nástroje pro vzdálené ovládání. Samy o sobě nejsou škodlivé. */
    val REMOTE_TOOLS: Map<String, String> = mapOf(
        "com.teamviewer.quicksupport.market" to "TeamViewer QuickSupport",
        "com.teamviewer.host.market" to "TeamViewer Host",
        "com.teamviewer.teamviewer.market.mobile" to "TeamViewer",
        "com.anydesk.anydeskandroid" to "AnyDesk",
        "com.carriez.flutter_hbb" to "RustDesk",
        "com.sand.airdroid" to "AirDroid",
        "com.sand.airdroidbiz" to "AirDroid Business",
        "com.sand.airmirror" to "AirMirror",
        "com.splashtop.streamer.addon.knox" to "Splashtop",
        "com.splashtop.sos" to "Splashtop SOS",
        "com.realvnc.server" to "RealVNC Server",
        "com.google.chromeremotedesktop" to "Chrome Remote Desktop",
        "com.microsoft.rdc.androidx" to "Microsoft Remote Desktop",
        "com.rsupport.mobizen.gp" to "Mobizen",
        "com.zoho.assist.agent" to "Zoho Assist",
    )

    fun assess(
        app: AppInfo,
        accessibility: Set<String>,
        admins: Set<String>,
        listeners: Set<String>,
        sdk: Int,
    ): AppAssessment {
        val caps = mutableListOf<String>()
        val priv = mutableListOf<String>()
        val reqOnly = mutableListOf<String>()
        val reasons = mutableListOf<String>()
        var pts = 0

        val fine = app.has(Perm.FINE)
        val loc = fine || app.has(Perm.COARSE)
        val bgLoc = if (sdk >= 29) app.has(Perm.BACKGROUND) else loc
        val mic = app.has(Perm.MIC)
        val cam = app.has(Perm.CAMERA)
        val sms = app.has(Perm.READ_SMS) || app.has(Perm.RECEIVE_SMS) || app.has(Perm.RECEIVE_MMS)
        val callLog = app.has(Perm.CALL_LOG) || app.has(Perm.OUTGOING_CALLS)
        val contacts = app.has(Perm.CONTACTS)
        val acc = app.packageName in accessibility
        val admin = app.packageName in admins
        val listener = app.packageName in listeners

        if (loc) { caps += if (fine) "Přesná poloha" else "Přibližná poloha"; pts += 4 }
        if (bgLoc) { caps += "Poloha i na pozadí"; pts += 16 }
        if (mic) { caps += "Mikrofon"; pts += 10 }
        if (cam) { caps += "Kamera"; pts += 8 }
        if (sms) { caps += "Čtení / příjem SMS"; pts += 15 }
        if (callLog) { caps += "Výpis hovorů"; pts += 8 }
        if (contacts) { caps += "Kontakty"; pts += 4 }
        if (acc) { priv += "Služba usnadnění přístupu (aktivní)"; pts += 40 }
        if (admin) { priv += "Správce zařízení (aktivní)"; pts += 30 }
        if (listener) { priv += "Přístup ke všem oznámením (aktivní)"; pts += 25 }
        if (app.requests(Perm.USAGE_STATS)) { reqOnly += "Žádá přístup k údajům o používání"; pts += 5 }
        if (app.requests(Perm.OVERLAY)) { reqOnly += "Žádá zobrazení přes jiné aplikace" }
        if (app.requests(Perm.INSTALL)) { reqOnly += "Žádá instalaci dalších aplikací" }

        val smsForward = (app.has(Perm.READ_SMS) || app.has(Perm.RECEIVE_SMS)) && app.has(Perm.SEND_SMS)
        if (smsForward) { pts += 10; reasons += "Umí SMS číst i odesílat – technicky může přeposílat ověřovací kódy jinam." }

        val remote = app.packageName in REMOTE_TOOLS
        if (remote) { pts += 10; reasons += "Jde o nástroj pro vzdálený přístup (${REMOTE_TOOLS[app.packageName]})." }

        val outside = InstallSource.isOutsideStore(app.installer)
        val hidden = !app.hasLauncher
        val surveillance = listOf(bgLoc, mic, cam, sms, callLog, contacts, listener, acc).count { it }
        val strongAccess = acc || admin || listener
        val sensitive = caps.isNotEmpty() || priv.isNotEmpty()

        if (!app.isSystem && outside && sensitive) { pts += 10; reasons += "Nainstalováno mimo obchod s aplikacemi (${InstallSource.describe(app.installer)})." }
        if (!app.isSystem && hidden && sensitive) { pts += 15; reasons += "Aplikace nemá vlastní spouštěcí ikonu, přesto má citlivý přístup." }

        val level = when {
            !sensitive && !remote -> RiskLevel.NONE
            // Předinstalované aplikace nelze běžně odinstalovat a stalkerware jimi nebývá.
            app.isSystem -> RiskLevel.NORMAL
            hidden && (strongAccess || bgLoc || sms || mic) -> {
                reasons += "Skrytá aplikace s přístupem, který umožňuje sledování."
                RiskLevel.SUSPICIOUS
            }
            acc && outside && (bgLoc || sms || mic || listener) -> {
                reasons += "Aktivní služba usnadnění u aplikace z neznámého zdroje, spolu s polohou/SMS/mikrofonem/oznámeními."
                RiskLevel.SUSPICIOUS
            }
            remote && acc -> {
                reasons += "Nástroj pro vzdálený přístup má zapnutou službu usnadnění – umožňuje vzdálené OVLÁDÁNÍ telefonu."
                RiskLevel.SUSPICIOUS
            }
            smsForward && (outside || hidden || strongAccess) -> {
                reasons += "Přeposílání SMS u aplikace mimo obchod, skryté nebo s privilegovaným přístupem."
                RiskLevel.SUSPICIOUS
            }
            surveillance >= 5 || (strongAccess && surveillance >= 3) -> {
                reasons += "Kombinace více sledovacích schopností v jedné aplikaci ($surveillance)."
                RiskLevel.UNUSUAL
            }
            else -> RiskLevel.NORMAL
        }

        return AppAssessment(
            app = app,
            level = level,
            points = pts,
            capabilities = caps,
            privileged = priv,
            requestedOnly = reqOnly,
            reasons = reasons,
            remoteTool = remote,
            sourceLabel = InstallSource.describe(app.installer),
        )
    }
}
