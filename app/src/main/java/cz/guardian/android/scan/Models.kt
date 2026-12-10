package cz.guardian.android.scan

/** Závažnost nálezu. `weight` = srážka z bezpečnostního skóre. */
enum class Severity(val weight: Int, val label: String) {
    INFO(0, "Informace"),
    LOW(2, "Nízká"),
    MEDIUM(7, "Střední"),
    HIGH(15, "Vysoká"),
    CRITICAL(25, "Kritická"),
}

/** Stav kontroly – odpovídá bodu 3.4 zadání. */
enum class CheckStatus(val label: String) {
    DONE("Provedena"),
    NEEDS_CONSENT("Vyžaduje souhlas uživatele"),
    MANUAL("Vyžaduje ruční kontrolu"),
    UNSUPPORTED("Nepodporováno touto verzí Androidu / zařízením"),
    RESTRICTED("Nedostupné kvůli omezení výrobce nebo Androidu"),
    ERROR("Kontrolu se nepodařilo provést"),
}

/** Původ údaje – bod 19 zadání. */
enum class Source(val label: String) {
    AUTO("Automaticky ověřený údaj"),
    SYSTEM("Dostupný systémový údaj"),
    MANUAL("Ruční kontrola uživatelem"),
    RECOMMENDATION("Doporučení"),
    UNVERIFIABLE("Nelze ověřit"),
}

enum class Category(val label: String) {
    LOCATION("Poloha"),
    MIC_CAMERA("Mikrofon a kamera"),
    MESSAGES("SMS, hovory a oznámení"),
    REMOTE("Vzdálený přístup a citlivá oprávnění"),
    PHONE("Telefonní číslo a SIM"),
    SYSTEM("Nastavení systému"),
    ACCOUNTS("Účty a komunikační aplikace"),
}

enum class ActionKind {
    APP_DETAILS, ACCESSIBILITY, NOTIF_LISTENERS, USAGE_ACCESS, OVERLAY, LOCATION, PRIVACY,
    SECURITY, DEVICE_ADMIN, VPN, DEV_OPTIONS, DEFAULT_APPS, URL, DIAL, LAUNCH_APP,
    APP_NOTIFICATIONS, UNKNOWN_SOURCES, BATTERY, AUTOSTART, NETWORK, CALL_SETTINGS,
}

/** Bezpečný odkaz do systémového nastavení nebo jiné aplikace. Nic neprovádí samo. */
data class SettingsAction(val label: String, val kind: ActionKind, val arg: String? = null)

data class Finding(
    /** Stabilní klíč pro porovnání s předchozí kontrolou. */
    val key: String,
    val title: String,
    val detail: String,
    val severity: Severity,
    val source: Source,
    val recommendation: String,
    val packageName: String? = null,
    val action: SettingsAction? = null,
)

data class CheckResult(
    val id: String,
    val title: String,
    val category: Category,
    /** Co se kontroluje – srozumitelně. */
    val what: String,
    val status: CheckStatus,
    val summary: String,
    val source: Source,
    val timestamp: Long,
    val findings: List<Finding> = emptyList(),
    /** Omezení kontroly – co Guardian NEVIDÍ. */
    val limits: String? = null,
    val statusReason: String? = null,
    val actions: List<SettingsAction> = emptyList(),
    val manual: Boolean = false,
) {
    val maxSeverity: Severity? get() = findings.maxByOrNull { it.severity.ordinal }?.severity
}
