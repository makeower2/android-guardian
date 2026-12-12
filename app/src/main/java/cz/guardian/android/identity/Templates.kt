package cz.guardian.android.identity

/**
 * Šablony žádostí. Výsledek NENÍ zaručen – provozovatel může žádost odmítnout
 * (např. kvůli zákonné povinnosti) nebo sídlit mimo EU.
 */
object Templates {
    data class Input(
        val service: String,
        val url: String,
        val what: String,
        val name: String = "",
        val contact: String = "",
        val correction: String = "",
    )

    fun subject(type: RequestType, i: Input): String = when (type) {
        RequestType.ERASURE -> "Žádost o výmaz osobních údajů (čl. 17 GDPR)"
        RequestType.RECTIFICATION -> "Žádost o opravu osobních údajů (čl. 16 GDPR)"
        RequestType.OBJECTION -> "Námitka proti zpracování osobních údajů (čl. 21 GDPR)"
        RequestType.DELIST -> "Žádost o odstranění výsledku vyhledávání – ${i.service}"
    }

    fun build(type: RequestType, i: Input, english: Boolean = false): String =
        if (english) buildEn(type, i) else buildCz(type, i)

    private fun sign(i: Input) = buildString {
        append("\n\nS pozdravem\n")
        append(i.name.ifBlank { "[jméno a příjmení]" }).append('\n')
        append(i.contact.ifBlank { "[kontaktní e-mail]" })
    }

    private fun buildCz(type: RequestType, i: Input): String {
        val head = "Dobrý den,\n\n"
        val where = "Údaje se nacházejí na adrese: ${i.url.ifBlank { "[odkaz]" }}\nJde o tyto údaje: ${i.what.ifBlank { "[popis údajů]" }}\n\n"
        val deadline = "Prosím o vyřízení bez zbytečného odkladu, nejpozději do jednoho měsíce od doručení (čl. 12 odst. 3 GDPR), a o potvrzení, jak jste žádost vyřídili. " +
            "Pokud jste údaje předali dalším příjemcům, informujte je prosím o této žádosti (čl. 19 GDPR)."
        val body = when (type) {
            RequestType.ERASURE -> "podle článku 17 obecného nařízení o ochraně osobních údajů (GDPR) žádám o výmaz mých osobních údajů, které zpracováváte a zveřejňujete ve službě ${i.service}.\n\n" +
                where + "Ke zpracování jsem nedal(a) souhlas a nevidím pro něj oprávněný důvod. " + deadline
            RequestType.RECTIFICATION -> "podle článku 16 GDPR žádám o opravu mých nepřesných osobních údajů ve službě ${i.service}.\n\n" +
                where + "Správné znění: ${i.correction.ifBlank { "[správné údaje]" }}\n\n" + deadline
            RequestType.OBJECTION -> "podle článku 21 GDPR vznáším námitku proti zpracování mých osobních údajů ve službě ${i.service}, včetně profilování a přímého marketingu.\n\n" +
                where + "Žádám o ukončení zpracování a výmaz údajů. " + deadline
            RequestType.DELIST -> "žádám o odstranění výsledku vyhledávání, který se zobrazuje při hledání mého jména nebo kontaktu.\n\n" +
                where + "Zobrazení těchto údajů zasahuje do mého soukromí a není ve veřejném zájmu. Žádám o vyřazení odkazu z výsledků vyhledávání podle práva na výmaz (čl. 17 GDPR). " +
                "Beru na vědomí, že tím nedojde k odstranění údajů z původní stránky."
        }
        return head + body + sign(i)
    }

    private fun buildEn(type: RequestType, i: Input): String {
        val where = "The data is located at: ${i.url.ifBlank { "[link]" }}\nThe data concerned: ${i.what.ifBlank { "[description]" }}\n\n"
        val deadline = "Please handle this request without undue delay and within one month (Art. 12(3) GDPR) and confirm the outcome. If you disclosed the data to other recipients, please inform them (Art. 19 GDPR)."
        val body = when (type) {
            RequestType.ERASURE -> "Under Article 17 of the GDPR I request the erasure of my personal data processed and published in ${i.service}.\n\n$where I have not consented to this processing. $deadline"
            RequestType.RECTIFICATION -> "Under Article 16 of the GDPR I request the rectification of inaccurate personal data in ${i.service}.\n\n${where}Correct data: ${i.correction.ifBlank { "[correct data]" }}\n\n$deadline"
            RequestType.OBJECTION -> "Under Article 21 of the GDPR I object to the processing of my personal data in ${i.service}, including profiling and direct marketing.\n\n${where}Please stop the processing and erase the data. $deadline"
            RequestType.DELIST -> "I request the removal of a search result displayed for my name or contact details.\n\n${where}I request delisting under the right to erasure (Art. 17 GDPR). I understand the original page will not be removed."
        }
        return "Hello,\n\n" + body + "\n\nKind regards\n" + i.name.ifBlank { "[name]" } + "\n" + i.contact.ifBlank { "[contact e-mail]" }
    }

    const val FOLLOW_UP_DAYS = 30
}
