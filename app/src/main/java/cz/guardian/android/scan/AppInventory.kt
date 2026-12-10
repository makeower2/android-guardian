package cz.guardian.android.scan

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build

object AppInventory {

    @Suppress("DEPRECATION")
    fun load(ctx: Context): List<AppInfo> {
        val pm = ctx.packageManager
        val packages: List<PackageInfo> = if (Build.VERSION.SDK_INT >= 33) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        } else {
            pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
        }
        // Flag 0 = jen povolené spouštěcí aktivity. Aplikace, která si ikonu skryla
        // vypnutím komponenty, se zde neobjeví – to je záměr.
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launcherPkgs = pm.queryIntentActivities(launcherIntent, 0)
            .mapNotNull { it.activityInfo?.packageName }
            .toSet()

        return packages.mapNotNull { pi ->
            val ai: ApplicationInfo = pi.applicationInfo ?: return@mapNotNull null
            val names: Array<String> = pi.requestedPermissions ?: emptyArray()
            val flags: IntArray = pi.requestedPermissionsFlags ?: IntArray(0)
            val granted = HashSet<String>()
            names.forEachIndexed { i, p ->
                if (i < flags.size && (flags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0) granted.add(p)
            }
            AppInfo(
                packageName = pi.packageName,
                label = runCatching { ai.loadLabel(pm).toString() }.getOrDefault(pi.packageName),
                isSystem = (ai.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0,
                installer = installerOf(pm, pi.packageName),
                hasLauncher = pi.packageName in launcherPkgs,
                requested = names.toSet(),
                granted = granted,
                versionName = pi.versionName,
                firstInstall = pi.firstInstallTime,
                lastUpdate = pi.lastUpdateTime,
                enabled = ai.enabled,
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun installerOf(pm: PackageManager, pkg: String): String? = try {
        if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName
        else pm.getInstallerPackageName(pkg)
    } catch (_: Exception) {
        null
    }
}
