package cz.guardian.android.identity

/** Úroveň ochrany identity – samostatná, NESČÍTÁ se se skóre telefonu. */
enum class IdLevel(val label: String) {
    NOT_STARTED("Nezačato"), OK("V pořádku"), ATTENTION("Vyžaduje pozornost"), RISK("Otevřená rizika"),
}

data class IdSummary(
    val level: IdLevel,
    val items: Int,
    val searchedItems: Int,
    val lastSearch: Long?,
    val openRelevant: Int,
    val unreviewed: Int,
    val pendingRequests: Int,
    val overdueRequests: Int,
    val reasons: List<String>,
)

object IdentityScore {
    const val STALE_DAYS = 90
    private const val DAY = 24L * 3600 * 1000

    fun compute(items: List<IdItem>, searches: List<IdSearch>, findings: List<IdFinding>, requests: List<IdRequest>, now: Long): IdSummary {
        val reasons = mutableListOf<String>()
        val recent = searches.filter { now - it.ts <= STALE_DAYS * DAY }
        val searchedTypes = recent.map { it.itemType }.toSet()
        val searchedItems = items.count { it.type in searchedTypes }
        val lastSearch = searches.maxOfOrNull { it.ts }
        val active = findings.filter { it.relevance != Relevance.IRRELEVANT && it.status != FindingStatus.RESOLVED }
        val openRelevant = active.count { it.relevance == Relevance.RELEVANT }
        val unreviewed = active.count { it.relevance == Relevance.UNKNOWN }
        val pending = requests.filter { it.status == RequestStatus.SENT || it.status == RequestStatus.ANSWERED }
        val overdue = pending.count { r -> r.followUpTs != null && now > r.followUpTs }
        val severe = active.any { it.relevance == Relevance.RELEVANT && it.category in setOf(FindingCategory.BREACH, FindingCategory.PEOPLE_SEARCH, FindingCategory.PERSONAL_PAGE) }

        if (items.isEmpty()) return IdSummary(IdLevel.NOT_STARTED, 0, 0, lastSearch, openRelevant, unreviewed, pending.size, overdue,
            listOf("Zadej své údaje a spusť první kontrolu."))

        if (searchedItems < items.size) reasons += "Prověřeno ${searchedItems} z ${items.size} údajů za posledních $STALE_DAYS dní."
        if (lastSearch != null && now - lastSearch > STALE_DAYS * DAY) reasons += "Poslední kontrola je starší než $STALE_DAYS dní."
        if (openRelevant > 0) reasons += "Otevřené relevantní nálezy: $openRelevant."
        if (unreviewed > 0) reasons += "Neposouzené nálezy: $unreviewed."
        if (overdue > 0) reasons += "Žádosti po lhůtě bez vyřízení: $overdue."

        val level = when {
            severe || overdue > 0 -> IdLevel.RISK
            searchedItems == 0 -> IdLevel.NOT_STARTED
            reasons.isNotEmpty() -> IdLevel.ATTENTION
            else -> IdLevel.OK
        }
        if (level == IdLevel.OK) reasons += "Všechny údaje prověřeny, žádné otevřené nálezy."
        return IdSummary(level, items.size, searchedItems, lastSearch, openRelevant, unreviewed, pending.size, overdue, reasons)
    }

    /** Přehled změn: nové a vyřešené nálezy od daného okamžiku. */
    data class Changes(val newFindings: Int, val resolved: Int, val requestsSent: Int)

    fun changesSince(since: Long, findings: List<IdFinding>, requests: List<IdRequest>) = Changes(
        newFindings = findings.count { it.ts > since },
        resolved = findings.count { it.status == FindingStatus.RESOLVED && it.checkedTs > since },
        requestsSent = requests.count { (it.sentTs ?: 0) > since },
    )

    /** Jednoduché odvození názvu webu z odkazu. */
    fun siteOf(url: String): String {
        val host = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://([^/?#:]+)").find(url.trim())?.groupValues?.get(1) ?: return ""
        return host.removePrefix("www.").removePrefix("m.")
    }

    fun extractUrl(text: String): String? = Regex("https?://\\S+").find(text)?.value?.trimEnd(')', ']', '.', ',', '"')
}
