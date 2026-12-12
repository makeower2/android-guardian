package cz.guardian.android.data

import android.content.Context
import cz.guardian.android.scan.Severity

object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("guardian", Context.MODE_PRIVATE)

    enum class Mode(val label: String, val hours: Long, val notifyFrom: Severity, val description: String) {
        NORMAL("Běžný dohled", 24, Severity.HIGH,
            "Základní kontrola přibližně jednou denně. Upozornění jen na závažné nálezy."),
        ELEVATED("Zvýšený dohled", 6, Severity.MEDIUM,
            "Kontrola přibližně každých 6 hodin, sledování změn konfigurace, upozornění na nová citlivá oprávnění."),
        STRICT("Přísný dohled", 2, Severity.LOW,
            "Kontrola přibližně každé 2 hodiny, upozornění na každou změnu citlivého nastavení. Guardian nikdy sám nezasahuje do jiných aplikací."),
    }

    fun mode(c: Context): Mode =
        runCatching { Mode.valueOf(p(c).getString("mode", null) ?: Mode.ELEVATED.name) }.getOrDefault(Mode.ELEVATED)
    fun setMode(c: Context, m: Mode) = p(c).edit().putString("mode", m.name).apply()

    fun monitoring(c: Context) = p(c).getBoolean("monitoring", true)
    fun setMonitoring(c: Context, v: Boolean) = p(c).edit().putBoolean("monitoring", v).apply()

    fun showSystem(c: Context) = p(c).getBoolean("show_system", false)
    fun setShowSystem(c: Context, v: Boolean) = p(c).edit().putBoolean("show_system", v).apply()

    fun onboarded(c: Context) = p(c).getBoolean("onboarded", false)
    fun setOnboarded(c: Context) = p(c).edit().putBoolean("onboarded", true).apply()

    fun simFingerprint(c: Context): String? = p(c).getString("sim_fp", null)
    fun setSimFingerprint(c: Context, v: String?) = p(c).edit().putString("sim_fp", v).apply()

    fun watch(c: Context) = p(c).getBoolean("watch", false)
    fun setWatch(c: Context, v: Boolean) = p(c).edit().putBoolean("watch", v).apply()

    fun alertsPaused(c: Context) = p(c).getBoolean("alerts_paused", false)
    fun setAlertsPaused(c: Context, v: Boolean) = p(c).edit().putBoolean("alerts_paused", v).apply()

    fun cleanupDone(c: Context): Map<String, Long> = p(c).all
        .filterKeys { it.startsWith("cldone_") }
        .mapNotNull { (k, v) -> (v as? Long)?.let { k.removePrefix("cldone_") to it } }.toMap()
    fun setCleanupDone(c: Context, id: String, done: Boolean) =
        p(c).edit().apply { if (done) putLong("cldone_$id", System.currentTimeMillis()) else remove("cldone_$id") }.apply()
    fun cleanupCompletedAt(c: Context): Long? = p(c).getLong("cleanup_completed_at", 0L).takeIf { it > 0 }
    fun setCleanupCompletedAt(c: Context, ts: Long?) =
        p(c).edit().apply { if (ts == null) remove("cleanup_completed_at") else putLong("cleanup_completed_at", ts) }.apply()
    fun cleanupReminderAt(c: Context): Long = p(c).getLong("cleanup_reminded", 0L)
    fun setCleanupReminderAt(c: Context, ts: Long) = p(c).edit().putLong("cleanup_reminded", ts).apply()

    /** Úklid začíná znovu – smaže odškrtnuté kroky. */
    fun resetCleanup(c: Context) = p(c).edit().apply {
        p(c).all.keys.filter { it.startsWith("cldone_") }.forEach { remove(it) }
        remove("cleanup_completed_at")
    }.apply()

    // ---- Aktualizace (jediné použití internetu) ----
    fun updateAuto(c: Context) = p(c).getBoolean("update_auto", false)
    fun setUpdateAuto(c: Context, v: Boolean) = p(c).edit().putBoolean("update_auto", v).apply()
    fun updateCheckedAt(c: Context) = p(c).getLong("update_checked", 0L)
    fun setUpdateCheckedAt(c: Context, ts: Long) = p(c).edit().putLong("update_checked", ts).apply()
    fun updateNotifiedCode(c: Context) = p(c).getInt("update_notified", 0)
    fun setUpdateNotifiedCode(c: Context, v: Int) = p(c).edit().putInt("update_notified", v).apply()
    fun updateLatest(c: Context): String? = p(c).getString("update_latest", null)
    fun setUpdateLatest(c: Context, v: String?) = p(c).edit().putString("update_latest", v).apply()

    // ---- Ochrana identity ----
    fun idConsent(c: Context) = p(c).getBoolean("id_consent", false)
    fun setIdConsent(c: Context, v: Boolean) = p(c).edit().putBoolean("id_consent", v).apply()
    fun idEngineNoticeSeen(c: Context) = p(c).getBoolean("id_engine_notice", false)
    fun setIdEngineNoticeSeen(c: Context) = p(c).edit().putBoolean("id_engine_notice", true).apply()
    fun idEngine(c: Context): String = p(c).getString("id_engine", "GOOGLE") ?: "GOOGLE"
    fun setIdEngine(c: Context, v: String) = p(c).edit().putString("id_engine", v).apply()
    fun idReminderDays(c: Context) = p(c).getInt("id_reminder_days", 90)
    fun setIdReminderDays(c: Context, v: Int) = p(c).edit().putInt("id_reminder_days", v).apply()
    fun idRemindedAt(c: Context) = p(c).getLong("id_reminded", 0L)
    fun setIdRemindedAt(c: Context, ts: Long) = p(c).edit().putLong("id_reminded", ts).apply()
    fun idOwnerName(c: Context) = p(c).getString("id_owner_name", "") ?: ""
    fun idOwnerContact(c: Context) = p(c).getString("id_owner_contact", "") ?: ""
    fun setIdOwner(c: Context, name: String, contact: String) = p(c).edit().putString("id_owner_name", name).putString("id_owner_contact", contact).apply()
    fun clearIdentity(c: Context) = p(c).edit().apply {
        listOf("id_consent", "id_engine_notice", "id_engine", "id_reminder_days", "id_reminded", "id_owner_name", "id_owner_contact").forEach { remove(it) }
    }.apply()

    fun clear(c: Context) = p(c).edit().clear().apply()
}
