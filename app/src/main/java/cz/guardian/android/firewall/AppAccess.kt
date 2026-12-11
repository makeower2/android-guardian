package cz.guardian.android.firewall

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import cz.guardian.android.scan.Perm

/**
 * Zjistí, jaké citlivé přístupy má aplikace v tuto chvíli povolené.
 * Používá se před odblokováním ve firewallu: Guardian sám oprávnění
 * odebrat ani data vymazat nesmí (vyžaduje to systémová oprávnění),
 * umí ale ověřit, že to uživatel udělal.
 */
object AppAccess {
    private val SENSITIVE = linkedMapOf(
        Perm.MIC to "Mikrofon",
        Perm.CAMERA to "Fotoaparát",
        Perm.FINE to "Přesná poloha",
        Perm.COARSE to "Přibližná poloha",
        Perm.BACKGROUND to "Poloha na pozadí",
        Perm.READ_SMS to "Čtení SMS",
        Perm.RECEIVE_SMS to "Příjem SMS",
        Perm.SEND_SMS to "Odesílání SMS",
        Perm.CALL_LOG to "Seznam hovorů",
        Perm.PHONE_STATE to "Stav telefonu",
        Perm.CONTACTS to "Kontakty",
        "android.permission.READ_MEDIA_IMAGES" to "Fotky",
        "android.permission.READ_MEDIA_VIDEO" to "Videa",
        "android.permission.READ_EXTERNAL_STORAGE" to "Soubory",
        "android.permission.BODY_SENSORS" to "Senzory těla",
    )

    /** Seznam citlivých přístupů, které aplikace stále má (prázdný = vyčištěno). */
    fun residual(ctx: Context, pkg: String): List<String> {
        val pm = ctx.packageManager
        val info: PackageInfo = try {
            if (Build.VERSION.SDK_INT >= 33) pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
            else @Suppress("DEPRECATION") pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
        } catch (_: Exception) {
            return emptyList() // aplikace už není nainstalovaná
        }
        val out = mutableListOf<String>()
        val req = info.requestedPermissions.orEmpty()
        val flags = info.requestedPermissionsFlags
        req.forEachIndexed { i, p ->
            val granted = flags != null && i < flags.size && (flags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
            if (granted) SENSITIVE[p]?.let { out += it }
        }
        val cr = ctx.contentResolver
        fun secure(key: String) = runCatching { Settings.Secure.getString(cr, key) }.getOrNull().orEmpty()
        if (secure(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).split(':').any { it.startsWith("$pkg/") }) out += "Služba usnadnění"
        if (secure("enabled_notification_listeners").split(':').any { it.startsWith("$pkg/") }) out += "Přístup k oznámením"
        val dpm = ctx.getSystemService(DevicePolicyManager::class.java)
        if (dpm?.activeAdmins.orEmpty().any { it.packageName == pkg }) out += "Správce zařízení"
        return out.distinct()
    }

    fun isInstalled(ctx: Context, pkg: String): Boolean =
        runCatching { ctx.packageManager.getApplicationInfo(pkg, 0) }.isSuccess
}
