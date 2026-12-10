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

    fun clear(c: Context) = p(c).edit().clear().apply()
}
