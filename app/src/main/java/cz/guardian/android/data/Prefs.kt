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

    fun clear(c: Context) = p(c).edit().clear().apply()
}
