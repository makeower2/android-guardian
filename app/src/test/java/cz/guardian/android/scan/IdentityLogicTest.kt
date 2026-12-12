package cz.guardian.android.scan

import cz.guardian.android.identity.Catalog
import cz.guardian.android.identity.Engine
import cz.guardian.android.identity.FindingCategory
import cz.guardian.android.identity.FindingStatus
import cz.guardian.android.identity.IdFinding
import cz.guardian.android.identity.IdItem
import cz.guardian.android.identity.IdLevel
import cz.guardian.android.identity.IdRequest
import cz.guardian.android.identity.IdSearch
import cz.guardian.android.identity.IdType
import cz.guardian.android.identity.IdentityScore
import cz.guardian.android.identity.Queries
import cz.guardian.android.identity.Relevance
import cz.guardian.android.identity.RequestStatus
import cz.guardian.android.identity.RequestType
import cz.guardian.android.identity.Templates
import cz.guardian.android.identity.Variants
import cz.guardian.android.update.Updater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IdentityLogicTest {
    private val day = 24L * 3600 * 1000
    private val now = 1_800_000_000_000L

    // --- Varianty ---
    @Test fun phoneVariants_czech() {
        val v = Variants.phone("+420 777 123 456")
        assertTrue("+420 777 123 456" in v); assertTrue("777123456" in v); assertTrue("777 123 456" in v); assertTrue("00420777123456" in v)
        assertEquals(Variants.phone("777123456"), Variants.phone("00420 777-123-456"))
    }
    @Test fun phoneVariants_foreignKeptAsTyped() {
        assertEquals(listOf("+44 20 7946 0958", "442079460958"), Variants.phone("+44 20 7946 0958"))
    }
    @Test fun nameVariants_withoutDiacriticsAndReversed() {
        assertEquals(listOf("Jiří Novák", "Jiri Novak", "Novák Jiří"), Variants.name(" Jiří   Novák "))
    }
    @Test fun validation() {
        assertTrue(Variants.valid(IdType.EMAIL, "a.b@seznam.cz")); assertFalse(Variants.valid(IdType.EMAIL, "a.b@"))
        assertTrue(Variants.valid(IdType.PHONE, "777 123 456")); assertFalse(Variants.valid(IdType.PHONE, "12"))
        assertFalse(Variants.valid(IdType.NAME, "Jan"))
    }

    // --- Dotazy ---
    @Test fun queries_quotedAndEncoded() {
        val packs = Queries.packs(IdType.PHONE, "777123456")
        val web = packs.first { it.id == "web" }.query
        assertTrue(web.contains("\"777 123 456\"") && web.contains(" OR "))
        assertTrue(packs.first { it.id == "people" }.query.contains("site:claritycheck.com"))
        val url = Queries.url(Engine.SEZNAM, web)
        assertTrue(url.startsWith("https://search.seznam.cz/?q=")); assertFalse(url.contains(" ")); assertFalse(url.contains("\""))
        assertTrue(Queries.packs(IdType.EMAIL, "x@y.cz").any { it.id == "paste" })
    }

    // --- Katalog ---
    @Test fun catalog_uniqueIds_httpsOnly_claritycheckPresent_unverified() {
        assertEquals(Catalog.all.size, Catalog.all.map { it.id }.toSet().size)
        assertTrue(Catalog.byId("claritycheck") != null)
        Catalog.all.forEach { s ->
            listOfNotNull(s.web, s.privacyUrl, s.removalUrl).forEach { assertTrue(it, it.startsWith("https://")) }
            assertNull("Bez ověření nesmí mít datum", s.verifiedOn)
        }
    }

    // --- Šablony ---
    @Test fun templates_containArticleAndPlaceholders() {
        val t = Templates.build(RequestType.ERASURE, Templates.Input("ClarityCheck", "https://x.y/1", "telefon a jméno"))
        assertTrue(t.contains("článku 17")); assertTrue(t.contains("https://x.y/1")); assertTrue(t.contains("[jméno a příjmení]"))
        val d = Templates.build(RequestType.DELIST, Templates.Input("Google", "", ""))
        assertTrue(d.contains("nedojde k odstranění údajů z původní stránky"))
        assertTrue(Templates.build(RequestType.RECTIFICATION, Templates.Input("S", "", "", correction = "777 000 000")).contains("777 000 000"))
        assertTrue(Templates.build(RequestType.ERASURE, Templates.Input("S", "", ""), english = true).contains("Article 17"))
    }

    // --- Hodnocení ---
    private fun f(cat: FindingCategory, rel: Relevance, st: FindingStatus = FindingStatus.OPEN, ts: Long = now) =
        IdFinding(ts = ts, itemType = IdType.PHONE, category = cat, site = "s", url = "u", what = "w", relevance = rel, status = st)

    @Test fun score_notStartedWithoutItems() {
        assertEquals(IdLevel.NOT_STARTED, IdentityScore.compute(emptyList(), emptyList(), emptyList(), emptyList(), now).level)
    }
    @Test fun score_okWhenAllSearchedAndClean() {
        val items = listOf(IdItem(1, IdType.PHONE, "777123456"))
        val s = IdentityScore.compute(items, listOf(IdSearch(ts = now - day, itemType = IdType.PHONE, engine = "Google", pack = "web")),
            listOf(f(FindingCategory.PEOPLE_SEARCH, Relevance.IRRELEVANT)), emptyList(), now)
        assertEquals(IdLevel.OK, s.level)
    }
    @Test fun score_riskForRelevantPeopleSearch_andOverdue() {
        val items = listOf(IdItem(1, IdType.PHONE, "777123456"))
        val searched = listOf(IdSearch(ts = now - day, itemType = IdType.PHONE, engine = "Google", pack = "web"))
        assertEquals(IdLevel.RISK, IdentityScore.compute(items, searched, listOf(f(FindingCategory.PEOPLE_SEARCH, Relevance.RELEVANT)), emptyList(), now).level)
        val overdue = IdRequest(findingId = null, service = "X", type = RequestType.ERASURE, text = "", created = now - 40 * day,
            sentTs = now - 40 * day, followUpTs = now - 10 * day, status = RequestStatus.SENT)
        val s = IdentityScore.compute(items, searched, emptyList(), listOf(overdue), now)
        assertEquals(IdLevel.RISK, s.level); assertEquals(1, s.overdueRequests)
        // vyřešený nález riziko nezvyšuje
        assertEquals(IdLevel.OK, IdentityScore.compute(items, searched, listOf(f(FindingCategory.BREACH, Relevance.RELEVANT, FindingStatus.RESOLVED)), emptyList(), now).level)
    }
    @Test fun score_attentionWhenStaleOrUnreviewed() {
        val items = listOf(IdItem(1, IdType.PHONE, "1"), IdItem(2, IdType.EMAIL, "a@b.cz"))
        val s = IdentityScore.compute(items, listOf(IdSearch(ts = now - day, itemType = IdType.PHONE, engine = "G", pack = "web")),
            listOf(f(FindingCategory.OTHER, Relevance.UNKNOWN)), emptyList(), now)
        assertEquals(IdLevel.ATTENTION, s.level); assertEquals(1, s.searchedItems); assertEquals(1, s.unreviewed)
    }

    // --- Pomocné ---
    @Test fun siteAndUrlExtraction() {
        assertEquals("claritycheck.com", IdentityScore.siteOf("https://www.claritycheck.com/phone/777"))
        assertEquals("https://x.cz/a?b=1", IdentityScore.extractUrl("Podívej: https://x.cz/a?b=1."))
        assertNull(IdentityScore.extractUrl("bez odkazu"))
    }

    // --- Aktualizace ---
    @Test fun updater_parse() {
        val i = Updater.parse("""{"versionCode": 5, "versionName": "0.3.1", "notes": "Opravy\nchyb"}""")!!
        assertEquals(5, i.versionCode); assertEquals("0.3.1", i.versionName); assertEquals("Opravy\nchyb", i.notes)
        assertTrue(Updater.isNewer(i, 4)); assertFalse(Updater.isNewer(i, 5))
        assertNull(Updater.parse("<html>chyba</html>"))
    }
}
