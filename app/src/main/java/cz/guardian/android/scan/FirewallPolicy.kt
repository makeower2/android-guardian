package cz.guardian.android.scan

enum class BlockReason(val label: String) {
    MANUAL("Zablokováno ručně"),
    SUSPICIOUS("Automaticky – podezřelá konfigurace"),
    REMOTE("Automaticky – nástroj pro vzdálený přístup"),
    QUARANTINE("Karanténa – nová aplikace čeká na schválení"),
    LOCKDOWN("Režim uzamčení"),
}

data class FirewallSettings(
    val enabled: Boolean = false,
    val autoSuspicious: Boolean = true,
    val blockRemote: Boolean = true,
    val quarantineNew: Boolean = false,
    val lockdown: Boolean = false,
    val manualBlocked: Set<String> = emptySet(),
    /** Výslovně schválené – přebíjí automatická pravidla (ne ruční blokaci). */
    val allowed: Set<String> = emptySet(),
    val quarantine: Set<String> = emptySet(),
)

data class AppRef(val pkg: String, val isSystem: Boolean, val level: RiskLevel, val remote: Boolean)

/**
 * Rozhodne, kterým aplikacím firewall odřízne internet. Čistá funkce – testovaná.
 * Systémové aplikace se automaticky neblokují nikdy (riziko rozbití telefonu), jen ručně.
 */
object FirewallPolicy {
    fun decide(s: FirewallSettings, apps: List<AppRef>, ownPackage: String): Map<String, BlockReason> {
        val out = LinkedHashMap<String, BlockReason>()
        for (a in apps) {
            if (a.pkg == ownPackage) continue
            if (a.pkg in s.manualBlocked) { out[a.pkg] = BlockReason.MANUAL; continue }
            if (a.isSystem || a.pkg in s.allowed) continue
            val reason = when {
                s.autoSuspicious && a.level == RiskLevel.SUSPICIOUS -> BlockReason.SUSPICIOUS
                s.blockRemote && a.remote -> BlockReason.REMOTE
                a.pkg in s.quarantine -> BlockReason.QUARANTINE
                s.lockdown -> BlockReason.LOCKDOWN
                else -> null
            }
            if (reason != null) out[a.pkg] = reason
        }
        return out
    }
}
