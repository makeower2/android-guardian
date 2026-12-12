package cz.guardian.android.identity

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import cz.guardian.android.data.GuardianDb

/** Lokální úložiště modulu identity (SQLite Guardianu). Nic se neodesílá. */
class IdentityStore(private val ctx: Context) {
    private val helper get() = GuardianDb.get(ctx)
    private val w get() = helper.writableDatabase
    private val r get() = helper.readableDatabase

    private inline fun <reified E : Enum<E>> Cursor.enum(i: Int, def: E): E =
        runCatching { enumValueOf<E>(getString(i)) }.getOrDefault(def)
    private fun Cursor.longOrNull(i: Int): Long? = if (isNull(i)) null else getLong(i)

    // ---- Údaje ----
    fun items(): List<IdItem> = r.rawQuery("SELECT id, type, value FROM id_items ORDER BY id", null).use { c ->
        buildList { while (c.moveToNext()) add(IdItem(c.getLong(0), c.enum(1, IdType.OTHER), c.getString(2))) }
    }
    fun addItem(type: IdType, value: String): Long = w.insert("id_items", null, ContentValues().apply { put("type", type.name); put("value", value.trim()) })
    fun deleteItem(id: Long) { w.delete("id_items", "id = ?", arrayOf(id.toString())) }

    // ---- Vyhledávání ----
    fun searches(limit: Int = 300): List<IdSearch> = r.rawQuery("SELECT id, ts, type, engine, pack FROM id_searches ORDER BY ts DESC LIMIT $limit", null).use { c ->
        buildList { while (c.moveToNext()) add(IdSearch(c.getLong(0), c.getLong(1), c.enum(2, IdType.OTHER), c.getString(3), c.getString(4))) }
    }
    fun addSearch(s: IdSearch) {
        w.insert("id_searches", null, ContentValues().apply { put("ts", s.ts); put("type", s.itemType.name); put("engine", s.engine); put("pack", s.pack) })
    }

    // ---- Nálezy ----
    fun findings(): List<IdFinding> = r.rawQuery(
        "SELECT id, ts, item_type, category, site, url, what, note, relevance, status, checked_ts FROM id_findings ORDER BY ts DESC", null).use { c ->
        buildList {
            while (c.moveToNext()) add(IdFinding(
                id = c.getLong(0), ts = c.getLong(1),
                itemType = c.getString(2)?.let { v -> runCatching { IdType.valueOf(v) }.getOrNull() },
                category = c.enum(3, FindingCategory.OTHER), site = c.getString(4) ?: "", url = c.getString(5) ?: "",
                what = c.getString(6) ?: "", note = c.getString(7) ?: "",
                relevance = c.enum(8, Relevance.UNKNOWN), status = c.enum(9, FindingStatus.OPEN), checkedTs = c.getLong(10),
            ))
        }
    }

    private fun values(f: IdFinding) = ContentValues().apply {
        put("ts", f.ts); put("item_type", f.itemType?.name); put("category", f.category.name); put("site", f.site); put("url", f.url)
        put("what", f.what); put("note", f.note); put("relevance", f.relevance.name); put("status", f.status.name); put("checked_ts", f.checkedTs)
    }
    fun saveFinding(f: IdFinding): Long =
        if (f.id == 0L) w.insert("id_findings", null, values(f))
        else { w.update("id_findings", values(f), "id = ?", arrayOf(f.id.toString())); f.id }
    fun deleteFinding(id: Long) { w.delete("id_findings", "id = ?", arrayOf(id.toString())) }

    // ---- Žádosti ----
    fun requests(): List<IdRequest> = r.rawQuery(
        "SELECT id, finding_id, service, type, text, created, sent_ts, follow_up_ts, status FROM id_requests ORDER BY created DESC", null).use { c ->
        buildList {
            while (c.moveToNext()) add(IdRequest(
                id = c.getLong(0), findingId = c.longOrNull(1), service = c.getString(2) ?: "", type = c.enum(3, RequestType.ERASURE),
                text = c.getString(4) ?: "", created = c.getLong(5), sentTs = c.longOrNull(6), followUpTs = c.longOrNull(7),
                status = c.enum(8, RequestStatus.DRAFT),
            ))
        }
    }
    fun saveRequest(q: IdRequest): Long {
        val v = ContentValues().apply {
            if (q.findingId != null) put("finding_id", q.findingId) else putNull("finding_id")
            put("service", q.service); put("type", q.type.name); put("text", q.text); put("created", q.created)
            if (q.sentTs != null) put("sent_ts", q.sentTs) else putNull("sent_ts")
            if (q.followUpTs != null) put("follow_up_ts", q.followUpTs) else putNull("follow_up_ts")
            put("status", q.status.name)
        }
        return if (q.id == 0L) w.insert("id_requests", null, v) else { w.update("id_requests", v, "id = ?", arrayOf(q.id.toString())); q.id }
    }
    fun deleteRequest(id: Long) { w.delete("id_requests", "id = ?", arrayOf(id.toString())) }

    // ---- Ověření katalogu uživatelem ----
    fun verified(): Map<String, Long> = r.rawQuery("SELECT service_id, ts FROM id_verified", null).use { c ->
        buildMap { while (c.moveToNext()) put(c.getString(0), c.getLong(1)) }
    }
    fun setVerified(id: String, ts: Long?) {
        if (ts == null) w.delete("id_verified", "service_id = ?", arrayOf(id))
        else w.insertWithOnConflict("id_verified", null, ContentValues().apply { put("service_id", id); put("ts", ts) }, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Smaže všechny údaje a záznamy modulu identity. */
    fun wipe() {
        val db = w
        db.beginTransaction()
        try { GuardianDb.IDENTITY_TABLES.forEach { db.delete(it, null, null) }; db.setTransactionSuccessful() } finally { db.endTransaction() }
    }
}
