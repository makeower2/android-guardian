package cz.guardian.android.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import cz.guardian.android.scan.ManualMark
import cz.guardian.android.scan.Severity

data class EventRow(
    val id: Long = 0,
    val ts: Long,
    val type: String,
    val source: String,
    val result: String,
    val severity: Severity,
    val recommendation: String,
)

data class AppSnap(val pkg: String, val label: String, val sensitive: Set<String>, val privileged: Set<String>)

/**
 * Lokální databáze v soukromém úložišti aplikace (jiné aplikace k ní bez rootu nemají přístup).
 * Záměrně čisté SQLite bez Room: méně závislostí, žádné generování kódu, rychlejší sestavení
 * na slabém počítači. Neukládá obsah zpráv, hesla ani identifikátory SIM.
 */
class GuardianDb private constructor(ctx: Context) : SQLiteOpenHelper(ctx, "guardian.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE events(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER, type TEXT, source TEXT, result TEXT, severity TEXT, recommendation TEXT)")
        db.execSQL("CREATE TABLE scans(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER, trigger_name TEXT, score INTEGER, performed INTEGER, total INTEGER, risks INTEGER, serious INTEGER)")
        db.execSQL("CREATE TABLE app_snapshot(pkg TEXT PRIMARY KEY, label TEXT, sensitive TEXT, privileged TEXT)")
        db.execSQL("CREATE TABLE known_findings(k TEXT PRIMARY KEY)")
        db.execSQL("CREATE TABLE manual_checks(id TEXT PRIMARY KEY, ts INTEGER, ok INTEGER)")
        createIdentityTables(db)
    }

    /** Verze 2: modul Ochrana identity – pouze NOVÉ tabulky, stávající data se nemění. */
    private fun createIdentityTables(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS id_items(id INTEGER PRIMARY KEY AUTOINCREMENT, type TEXT, value TEXT)")
        db.execSQL("CREATE TABLE IF NOT EXISTS id_searches(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER, type TEXT, engine TEXT, pack TEXT)")
        db.execSQL("CREATE TABLE IF NOT EXISTS id_findings(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER, item_type TEXT, category TEXT, site TEXT, url TEXT, what TEXT, note TEXT, relevance TEXT, status TEXT, checked_ts INTEGER)")
        db.execSQL("CREATE TABLE IF NOT EXISTS id_requests(id INTEGER PRIMARY KEY AUTOINCREMENT, finding_id INTEGER, service TEXT, type TEXT, text TEXT, created INTEGER, sent_ts INTEGER, follow_up_ts INTEGER, status TEXT)")
        db.execSQL("CREATE TABLE IF NOT EXISTS id_verified(service_id TEXT PRIMARY KEY, ts INTEGER)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Migrace NESMÍ mazat historii. 1 → 2: jen přidání tabulek identity.
        if (oldVersion < 2) createIdentityTables(db)
    }

    fun addEvent(e: EventRow) {
        writableDatabase.insert("events", null, ContentValues().apply {
            put("ts", e.ts); put("type", e.type); put("source", e.source); put("result", e.result)
            put("severity", e.severity.name); put("recommendation", e.recommendation)
        })
    }

    fun events(limit: Int = 500): List<EventRow> =
        readableDatabase.rawQuery("SELECT id, ts, type, source, result, severity, recommendation FROM events ORDER BY ts DESC, id DESC LIMIT $limit", null).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    EventRow(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getString(4),
                        runCatching { Severity.valueOf(c.getString(5)) }.getOrDefault(Severity.INFO), c.getString(6) ?: "")
                )
            }
        }

    fun clearEvents() { writableDatabase.delete("events", null, null) }

    fun addScan(ts: Long, trigger: String, score: Int?, performed: Int, total: Int, risks: Int, serious: Int) {
        writableDatabase.insert("scans", null, ContentValues().apply {
            put("ts", ts); put("trigger_name", trigger); if (score != null) put("score", score) else putNull("score")
            put("performed", performed); put("total", total); put("risks", risks); put("serious", serious)
        })
    }

    fun scanCount(): Long = readableDatabase.rawQuery("SELECT COUNT(*) FROM scans", null).use { if (it.moveToFirst()) it.getLong(0) else 0 }

    fun knownFindingKeys(): Set<String> =
        readableDatabase.rawQuery("SELECT k FROM known_findings", null).use { c -> buildSet { while (c.moveToNext()) add(c.getString(0)) } }

    fun replaceKnownFindings(keys: Collection<String>) = tx {
        it.delete("known_findings", null, null)
        keys.forEach { k -> it.insertWithOnConflict("known_findings", null, ContentValues().apply { put("k", k) }, SQLiteDatabase.CONFLICT_IGNORE) }
    }

    fun snapshot(): Map<String, AppSnap> =
        readableDatabase.rawQuery("SELECT pkg, label, sensitive, privileged FROM app_snapshot", null).use { c ->
            buildMap {
                while (c.moveToNext()) {
                    val s = AppSnap(c.getString(0), c.getString(1), split(c.getString(2)), split(c.getString(3)))
                    put(s.pkg, s)
                }
            }
        }

    fun replaceSnapshot(list: Collection<AppSnap>) = tx { db ->
        db.delete("app_snapshot", null, null)
        list.forEach { s ->
            db.insert("app_snapshot", null, ContentValues().apply {
                put("pkg", s.pkg); put("label", s.label)
                put("sensitive", s.sensitive.joinToString(SEP)); put("privileged", s.privileged.joinToString(SEP))
            })
        }
    }

    fun manual(): Map<String, ManualMark> =
        readableDatabase.rawQuery("SELECT id, ts, ok FROM manual_checks", null).use { c ->
            buildMap { while (c.moveToNext()) put(c.getString(0), ManualMark(c.getLong(1), c.getInt(2) == 1)) }
        }

    fun setManual(id: String, ok: Boolean?, ts: Long) {
        if (ok == null) writableDatabase.delete("manual_checks", "id = ?", arrayOf(id))
        else writableDatabase.insertWithOnConflict("manual_checks", null, ContentValues().apply {
            put("id", id); put("ts", ts); put("ok", if (ok) 1 else 0)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Smaže VŠECHNA lokální data Guardianu. */
    fun wipe() = tx { db -> (listOf("events", "scans", "app_snapshot", "known_findings", "manual_checks") + IDENTITY_TABLES).forEach { db.delete(it, null, null) } }

    private fun tx(block: (SQLiteDatabase) -> Unit) {
        val db = writableDatabase
        db.beginTransaction()
        try { block(db); db.setTransactionSuccessful() } finally { db.endTransaction() }
    }

    private fun split(s: String?): Set<String> = s?.split(SEP)?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()

    companion object {
        private const val SEP = "\u001F"
        val IDENTITY_TABLES = listOf("id_items", "id_searches", "id_findings", "id_requests", "id_verified")
        @Volatile private var instance: GuardianDb? = null
        fun get(ctx: Context): GuardianDb = instance ?: synchronized(this) {
            instance ?: GuardianDb(ctx.applicationContext).also { instance = it }
        }

        /** Jen pro testy: zapomene instanci mezi testy (nezavírá ji – doběhlé úlohy předchozího testu by spadly). */
        fun resetForTests() = synchronized(this) { instance = null }
    }
}
