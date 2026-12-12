package cz.guardian.android.robo

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import cz.guardian.android.data.GuardianDb
import cz.guardian.android.identity.FindingCategory
import cz.guardian.android.identity.IdFinding
import cz.guardian.android.identity.IdRequest
import cz.guardian.android.identity.IdType
import cz.guardian.android.identity.IdentityStore
import cz.guardian.android.identity.RequestType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@Config(sdk = [26, 33])
class IdentityDbTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    @Before fun before() { GuardianDb.resetForTests(); ctx.deleteDatabase("guardian.db") }
    @After fun after() = GuardianDb.resetForTests()

    /** Upgrade z verze 0.2.x (DB v1) nesmí ztratit historii. */
    @Test fun upgradeFromV1_keepsEvents_addsIdentityTables() {
        val path = ctx.getDatabasePath("guardian.db").apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
            db.execSQL("CREATE TABLE events(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER, type TEXT, source TEXT, result TEXT, severity TEXT, recommendation TEXT)")
            db.execSQL("CREATE TABLE scans(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER, trigger_name TEXT, score INTEGER, performed INTEGER, total INTEGER, risks INTEGER, serious INTEGER)")
            db.execSQL("CREATE TABLE app_snapshot(pkg TEXT PRIMARY KEY, label TEXT, sensitive TEXT, privileged TEXT)")
            db.execSQL("CREATE TABLE known_findings(k TEXT PRIMARY KEY)")
            db.execSQL("CREATE TABLE manual_checks(id TEXT PRIMARY KEY, ts INTEGER, ok INTEGER)")
            db.execSQL("INSERT INTO events(ts, type, source, result, severity, recommendation) VALUES (1, 'Stará událost', 'x', 'y', 'INFO', '')")
            db.version = 1
        }
        val g = GuardianDb.get(ctx)
        assertEquals(1, g.events().size)
        assertEquals("Stará událost", g.events().first().type)
        val store = IdentityStore(ctx)
        store.addItem(IdType.PHONE, "777123456")
        assertEquals(1, store.items().size)
    }

    @Test fun crud_andWipe() {
        val store = IdentityStore(ctx)
        store.addItem(IdType.EMAIL, "a@b.cz")
        val fid = store.saveFinding(IdFinding(ts = 5, itemType = IdType.EMAIL, category = FindingCategory.BREACH, site = "s", url = "https://s", what = "e-mail"))
        store.saveRequest(IdRequest(findingId = fid, service = "S", type = RequestType.ERASURE, text = "t", created = 6))
        store.setVerified("claritycheck", 7)
        assertEquals(FindingCategory.BREACH, store.findings().single().category)
        assertEquals(fid, store.requests().single().findingId)
        assertEquals(7L, store.verified()["claritycheck"])
        GuardianDb.get(ctx).addEvent(cz.guardian.android.data.EventRow(ts = 1, type = "t", source = "s", result = "r", severity = cz.guardian.android.scan.Severity.INFO, recommendation = ""))
        store.wipe()
        assertTrue(store.items().isEmpty() && store.findings().isEmpty() && store.requests().isEmpty() && store.verified().isEmpty())
        assertEquals("Smazání identity nesmí smazat historii telefonu", 1, GuardianDb.get(ctx).events().size)
    }
}
