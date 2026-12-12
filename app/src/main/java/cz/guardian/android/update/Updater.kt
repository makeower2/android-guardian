package cz.guardian.android.update

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import cz.guardian.android.BuildConfig
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val versionCode: Int, val versionName: String, val notes: String)

/**
 * Kontrola aktualizací – JEDINÉ místo, kde Guardian používá internet.
 * - Jen dotaz GET na pevnou adresu (soubor version.json v repozitáři projektu).
 * - Neodesílá žádná data o uživateli ani telefonu; GitHub uvidí jen IP adresu a čas dotazu.
 * - APK se stahuje v prohlížeči a instaluje systémovým instalátorem. Android aktualizaci
 *   přijme jen se stejným podpisovým klíčem – podvržené APK se nenainstaluje přes Guardian.
 */
object Updater {
    const val VERSION_URL = "https://raw.githubusercontent.com/makeower2/android-guardian/main/download/version.json"
    const val DOWNLOAD_URL = "https://github.com/makeower2/android-guardian/raw/main/download/AndroidGuardian.apk"
    const val PROJECT_URL = "https://github.com/makeower2/android-guardian"
    private const val MAX_BYTES = 8 * 1024

    val currentCode: Int get() = BuildConfig.VERSION_CODE

    /** Čistý parser – bez závislosti na org.json (testovatelný na JVM). */
    fun parse(json: String): UpdateInfo? {
        val code = Regex("\"versionCode\"\\s*:\\s*(\\d+)").find(json)?.groupValues?.get(1)?.toIntOrNull() ?: return null
        val name = Regex("\"versionName\"\\s*:\\s*\"([^\"]{1,20})\"").find(json)?.groupValues?.get(1) ?: return null
        val notes = Regex("\"notes\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.){0,600})\"").find(json)?.groupValues?.get(1)
            ?.replace("\\n", "\n")?.replace("\\\"", "\"") ?: ""
        return UpdateInfo(code, name, notes)
    }

    fun isNewer(info: UpdateInfo, current: Int = currentCode) = info.versionCode > current

    /** Blokující volání – volat mimo hlavní vlákno. */
    fun fetch(ctx: Context): Result<UpdateInfo> = runCatching {
        val url = URL(VERSION_URL)
        // Pokud běží firewall Guardianu, jeho vlastní provoz může vést do VPN;
        // dotaz proto jde přímo přes fyzickou síť (smí to jen vlastník VPN).
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        @Suppress("DEPRECATION")
        val physical = cm?.allNetworks?.firstOrNull { n ->
            cm.getNetworkCapabilities(n)?.let {
                it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && it.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            } == true
        }
        val conn = ((physical?.openConnection(url)) ?: url.openConnection()) as HttpURLConnection
        conn.connectTimeout = 10_000; conn.readTimeout = 10_000
        conn.instanceFollowRedirects = false
        conn.setRequestProperty("User-Agent", "AndroidGuardian")
        conn.setRequestProperty("Cache-Control", "no-cache")
        try {
            check(conn.responseCode == 200) { "HTTP ${conn.responseCode}" }
            val bytes = conn.inputStream.use { it.readNBytesCompat(MAX_BYTES) }
            parse(String(bytes, Charsets.UTF_8)) ?: error("Neplatný soubor verze")
        } finally { conn.disconnect() }
    }

    private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (out.size() < max) {
            val n = read(buf, 0, minOf(buf.size, max - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
