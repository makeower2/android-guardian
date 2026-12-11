package cz.guardian.android.scan

import java.text.Normalizer

enum class AlertService(val label: String, val cleanupId: String) {
    GOOGLE("Google účet", "google_devices"),
    WHATSAPP("WhatsApp", "whatsapp"),
    TELEGRAM("Telegram", "telegram"),
    SIGNAL("Signal", "signal"),
    META("Facebook / Messenger / Instagram", "meta"),
    SMS_CODE("Ověřovací kód v SMS", "google_password"),
}

data class AlertMatch(val service: AlertService, val kind: String, val severity: Severity)

/**
 * Rozpozná bezpečnostní upozornění služeb (nové přihlášení, propojené zařízení,
 * změna hesla, nevyžádaný ověřovací kód). Pracuje jen s textem v paměti –
 * text se nikam neukládá, výsledkem je pouze kategorie.
 * Formulace služeb se mění; vzory jsou záměrně v jednom souboru.
 */
object AlertMatcher {

    val WATCHED_PACKAGES: Map<String, AlertService> = mapOf(
        "com.google.android.gms" to AlertService.GOOGLE,
        "com.google.android.gm" to AlertService.GOOGLE,
        "com.whatsapp" to AlertService.WHATSAPP,
        "com.whatsapp.w4b" to AlertService.WHATSAPP,
        "org.telegram.messenger" to AlertService.TELEGRAM,
        "org.telegram.messenger.web" to AlertService.TELEGRAM,
        "org.thunderdog.challegram" to AlertService.TELEGRAM,
        "org.thoughtcrime.securesms" to AlertService.SIGNAL,
        "com.facebook.orca" to AlertService.META,
        "com.facebook.katana" to AlertService.META,
        "com.instagram.android" to AlertService.META,
    )

    private val LOGIN = listOf(
        "nove prihlaseni", "prihlaseni", "prihlasil", "prihlasen", "new login", "new sign-in", "sign-in", "signed in",
        "log in", "logged in", "login", "detected a login", "nove zarizeni", "new device",
    )
    private val LINKED = listOf("propojen", "linked device", "device linked", "nove zarizeni", "new device")
    private val GOOGLE_SECURITY = listOf(
        "upozorneni zabezpeceni", "kriticke upozorneni", "bezpecnostni upozorneni", "security alert",
        "nove prihlaseni", "new sign-in", "heslo bylo zmeneno", "zmena hesla", "password changed", "password was changed",
        "nekdo zna vase heslo", "someone has your password", "obnovovaci", "recovery", "neobvykla aktivita",
        "suspicious", "podezrel", "pristup k vasemu uctu", "access to your google account",
    )
    private val CODE = listOf("kod", "code", "heslo pro jednorazove", "one-time")
    private val CODE_SERVICES = listOf("whatsapp", "telegram", "google", "g-", "signal", "facebook", "instagram", "microsoft", "apple")

    fun normalize(s: String?): String =
        Normalizer.normalize(s.orEmpty(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

    private fun String.hasAny(words: List<String>) = words.any { it in this }

    /** @param isSmsApp notifikace pochází z výchozí SMS aplikace */
    fun match(pkg: String, title: String?, text: String?, isSmsApp: Boolean): AlertMatch? {
        val t = normalize(title).trim()
        val body = normalize(text)
        val all = "$t $body"

        if (isSmsApp) {
            return if (body.hasAny(CODE) && body.hasAny(CODE_SERVICES) && Regex("\\d{3}[- ]?\\d{3}|\\d{4,8}").containsMatchIn(body))
                AlertMatch(AlertService.SMS_CODE, "Přišel ověřovací kód k účtu. Pokud jsi o něj nežádal(a), někdo se může pokoušet převzít tvůj účet.", Severity.MEDIUM)
            else null
        }

        return when (WATCHED_PACKAGES[pkg]) {
            AlertService.GOOGLE -> {
                // Gmail: jen zprávy, které se týkají Googlu (ne každý e-mail se slovem „přihlášení“).
                if (pkg == "com.google.android.gm" && "google" !in all) null
                else if (all.hasAny(GOOGLE_SECURITY)) AlertMatch(AlertService.GOOGLE, "Google hlásí bezpečnostní událost (nové přihlášení, změnu hesla nebo podezřelou aktivitu).", Severity.HIGH)
                else null
            }
            // U komunikačních aplikací jen oznámení samotné služby (titulek = název služby), ne zprávy od lidí.
            AlertService.TELEGRAM -> if (t == "telegram" && body.hasAny(LOGIN))
                AlertMatch(AlertService.TELEGRAM, "Telegram hlásí přihlášení z nového zařízení.", Severity.HIGH) else null
            AlertService.WHATSAPP -> if (t == "whatsapp" && (body.hasAny(LINKED) || body.hasAny(LOGIN)))
                AlertMatch(AlertService.WHATSAPP, "WhatsApp hlásí propojení nového zařízení nebo přihlášení.", Severity.HIGH) else null
            AlertService.SIGNAL -> if ((t == "signal" || t.isEmpty()) && body.hasAny(LINKED))
                AlertMatch(AlertService.SIGNAL, "Signal hlásí propojení nového zařízení.", Severity.HIGH) else null
            AlertService.META -> if (t in setOf("facebook", "messenger", "instagram", "meta") && body.hasAny(LOGIN))
                AlertMatch(AlertService.META, "Meta hlásí přihlášení z nového zařízení.", Severity.HIGH) else null
            else -> null
        }
    }
}
