package cz.guardian.android.identity

/**
 * Modul Ochrana digitální identity – datové typy (čisté, bez Androidu).
 * Slouží výhradně k prověření VLASTNÍ identity uživatele.
 */
enum class IdType(val label: String, val hint: String) {
    PHONE("Telefonní číslo", "např. +420 777 123 456"),
    EMAIL("E-mail", "např. jmeno@seznam.cz"),
    NAME("Jméno a příjmení", "např. Jan Novák"),
    OTHER("Jiný údaj", "přezdívka, adresa, uživatelské jméno…"),
}

data class IdItem(val id: Long, val type: IdType, val value: String)

enum class FindingCategory(val label: String, val why: String) {
    CONTACT("Veřejné kontaktní údaje",
        "Kdokoli může tvůj kontakt použít k obtěžování, podvodným hovorům nebo k dohledání dalších údajů."),
    PROFILE("Veřejné profily",
        "Profil propojený s číslem nebo e-mailem prozrazuje jméno, fotky, známé a místa, kde se pohybuješ."),
    DIRECTORY("Internetové katalogy",
        "Katalogy spojují jméno s číslem či adresou a často je přebírají další weby."),
    PEOPLE_SEARCH("Databáze pro vyhledávání osob",
        "Tyto služby skládají údaje z více zdrojů do jednoho profilu, který si může koupit kdokoli."),
    PERSONAL_PAGE("Webové stránky s osobními údaji",
        "Stránka zveřejňuje osobní údaje – můžeš žádat o výmaz u provozovatele i o vyřazení z vyhledávače."),
    BREACH("Úniky dat",
        "Údaj se objevil v uniklé databázi. Útočníci ho používají k phishingu a zkoušení hesel."),
    OTHER("Další veřejné výskyty",
        "Ověř, zda jde opravdu o tebe a zda ti zveřejnění vadí."),
}

enum class Relevance(val label: String) { UNKNOWN("Neposouzeno"), RELEVANT("Relevantní"), IRRELEVANT("Nerelevantní") }

enum class FindingStatus(val label: String) { OPEN("Otevřený"), REQUESTED("Žádost podána"), RESOLVED("Vyřešeno") }

data class IdFinding(
    val id: Long = 0,
    val ts: Long,
    val itemType: IdType?,
    val category: FindingCategory,
    val site: String,
    val url: String,
    /** Co bylo skutečně nalezeno – slovy uživatele. */
    val what: String,
    val note: String = "",
    val relevance: Relevance = Relevance.UNKNOWN,
    val status: FindingStatus = FindingStatus.OPEN,
    val checkedTs: Long = ts,
)

enum class RequestType(val label: String, val where: String, val explain: String) {
    ERASURE("Výmaz údajů (čl. 17 GDPR)", "u zdroje",
        "Žádáš provozovatele webu, aby tvé údaje smazal. Stránka pak zmizí ze všech vyhledávačů."),
    RECTIFICATION("Oprava údajů (čl. 16 GDPR)", "u zdroje",
        "Žádáš opravu nepřesných nebo zastaralých údajů."),
    OBJECTION("Námitka proti zpracování (čl. 21 GDPR)", "u zdroje",
        "Nesouhlasíš se zpracováním pro oprávněný zájem nebo marketing."),
    DELIST("Vyřazení z výsledků vyhledávače", "u vyhledávače",
        "Stránka dál existuje, jen se nezobrazí při hledání tvého jména či čísla. Původní web údaje NEMAŽE."),
}

enum class RequestStatus(val label: String) {
    DRAFT("Připraveno, neodesláno"), SENT("Odesláno – čeká na odpověď"), ANSWERED("Přišla odpověď"),
    DONE("Vyřízeno – údaje odstraněny"), REJECTED("Odmítnuto"),
}

data class IdRequest(
    val id: Long = 0,
    val findingId: Long?,
    val service: String,
    val type: RequestType,
    val text: String,
    val created: Long,
    val sentTs: Long? = null,
    val followUpTs: Long? = null,
    val status: RequestStatus = RequestStatus.DRAFT,
)

data class IdSearch(val id: Long = 0, val ts: Long, val itemType: IdType, val engine: String, val pack: String)
