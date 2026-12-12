package cz.guardian.android.identity

import java.net.URLEncoder

/**
 * Sestavuje vyhledávací dotazy. Guardian je NEPROVÁDÍ sám – otevře je v prohlížeči
 * uživatele. Tím se neobchází CAPTCHA ani podmínky vyhledávačů a nic se neplatí.
 */
enum class Engine(val label: String, val base: String, val supportsOr: Boolean = true) {
    GOOGLE("Google", "https://www.google.com/search?q="),
    SEZNAM("Seznam", "https://search.seznam.cz/?q="),
    BING("Bing", "https://www.bing.com/search?q="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q="),
}

data class QueryPack(val id: String, val title: String, val explain: String, val query: String)

object Queries {
    val PEOPLE_SITES = listOf("claritycheck.com", "truecaller.com", "sync.me", "spokeo.com", "whitepages.com")
    val SOCIAL_SITES = listOf("facebook.com", "instagram.com", "linkedin.com", "tiktok.com", "x.com")
    val PASTE_SITES = listOf("pastebin.com", "ghostbin.site", "justpaste.it")
    val CZ_DIRECTORIES = listOf("firmy.cz", "zlatestranky.cz")

    private fun quoted(v: List<String>, max: Int = 4) = v.take(max).joinToString(" OR ") { "\"$it\"" }
    private fun sites(s: List<String>) = s.joinToString(" OR ") { "site:$it" }

    fun packs(type: IdType, value: String): List<QueryPack> {
        val v = Variants.of(type, value)
        val q = quoted(if (type == IdType.EMAIL) v.take(1) else v)
        val base = listOf(
            QueryPack("web", "Celý web", "Všechny stránky, kde se údaj objevuje v přesném znění.", q),
            QueryPack("people", "Weby pro vyhledávání osob", "ClarityCheck, Truecaller, Sync.ME a podobné služby.", "$q (${sites(PEOPLE_SITES)})"),
            QueryPack("social", "Sociální sítě", "Veřejné profily a příspěvky.", "$q (${sites(SOCIAL_SITES)})"),
            QueryPack("docs", "Dokumenty", "PDF, tabulky a dokumenty (seznamy, zápisy, přihlášky).", "$q (filetype:pdf OR filetype:xls OR filetype:xlsx OR filetype:doc OR filetype:docx)"),
        )
        val extra = when (type) {
            IdType.PHONE -> listOf(
                QueryPack("directory", "Katalogy a „kdo volal“", "Firemní katalogy a weby s hodnocením čísel.", "$q (${sites(CZ_DIRECTORIES)} OR \"kdo volal\" OR \"kdo mi volal\")"),
            )
            IdType.EMAIL -> listOf(
                QueryPack("paste", "Uniklé výpisy (paste weby)", "Weby, kam útočníci vkládají uniklá data.", "$q (${sites(PASTE_SITES)})"),
            )
            IdType.NAME -> listOf(
                QueryPack("directory", "Katalogy a rejstříky", "Firmy.cz, Zlaté stránky, obchodní rejstřík.", "$q (${sites(CZ_DIRECTORIES)} OR site:justice.cz)"),
            )
            IdType.OTHER -> emptyList()
        }
        return base + extra
    }

    fun url(engine: Engine, query: String): String = engine.base + URLEncoder.encode(query, "UTF-8")

    fun siteSearch(domain: String, type: IdType, value: String): String =
        "${quoted(Variants.of(type, value), 3)} site:$domain"
}
