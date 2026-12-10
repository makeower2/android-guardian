package cz.guardian.android.ui

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.telecom.TelecomManager
import cz.guardian.android.scan.ActionKind
import cz.guardian.android.scan.SettingsAction

/**
 * Otevírá systémová nastavení a jiné aplikace. Výrobci často přesouvají obrazovky,
 * proto se zkouší seznam záměrů od nejpřesnějšího po obecné nastavení.
 * Nikdy nic nepotvrzuje ani nemění – vše dělá uživatel sám.
 */
object Actions {

    /** Akce, po kterých se uživatel vrací z nastavení a má smysl kontrolu zopakovat. */
    fun isSettings(a: SettingsAction) = a.kind !in setOf(ActionKind.URL, ActionKind.DIAL, ActionKind.LAUNCH_APP)

    fun open(ctx: Context, a: SettingsAction): Boolean {
        val pkg = a.arg ?: ctx.packageName
        val pkgUri = Uri.fromParts("package", pkg, null)
        val settingsFallback = Intent(Settings.ACTION_SETTINGS)
        val candidates: List<Intent> = when (a.kind) {
            ActionKind.APP_DETAILS -> listOf(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri), Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS), settingsFallback)
            ActionKind.ACCESSIBILITY -> listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), settingsFallback)
            ActionKind.NOTIF_LISTENERS -> listOf(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), settingsFallback)
            ActionKind.USAGE_ACCESS -> listOf(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS), settingsFallback)
            ActionKind.OVERLAY -> listOf(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION), settingsFallback)
            ActionKind.LOCATION -> listOf(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS), settingsFallback)
            ActionKind.PRIVACY -> buildList {
                if (Build.VERSION.SDK_INT >= 31) add(Intent("android.intent.action.REVIEW_PERMISSION_HISTORY"))
                add(Intent("android.settings.PRIVACY_SETTINGS"))
                add(Intent(Settings.ACTION_SECURITY_SETTINGS))
                add(settingsFallback)
            }
            ActionKind.SECURITY -> listOf(Intent(Settings.ACTION_SECURITY_SETTINGS), settingsFallback)
            ActionKind.DEVICE_ADMIN -> listOf(
                Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.DeviceAdminSettings")),
                Intent(Settings.ACTION_SECURITY_SETTINGS), settingsFallback,
            )
            ActionKind.VPN -> listOf(Intent(Settings.ACTION_VPN_SETTINGS), Intent(Settings.ACTION_WIRELESS_SETTINGS), settingsFallback)
            ActionKind.DEV_OPTIONS -> listOf(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS), settingsFallback)
            ActionKind.DEFAULT_APPS -> listOf(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS), settingsFallback)
            ActionKind.APP_NOTIFICATIONS -> listOf(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri),
            )
            ActionKind.UNKNOWN_SOURCES -> listOf(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES), Intent(Settings.ACTION_SECURITY_SETTINGS), settingsFallback)
            ActionKind.BATTERY -> listOf(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), settingsFallback)
            ActionKind.AUTOSTART -> listOfNotNull(
                a.arg?.let { ComponentName.unflattenFromString(it) }?.let { Intent().setComponent(it) },
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), settingsFallback,
            )
            ActionKind.NETWORK -> listOf(Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS), Intent(Settings.ACTION_WIRELESS_SETTINGS), settingsFallback)
            ActionKind.CALL_SETTINGS -> listOf(Intent(TelecomManager.ACTION_SHOW_CALL_SETTINGS), settingsFallback)
            ActionKind.URL -> listOf(Intent(Intent.ACTION_VIEW, Uri.parse(a.arg.orEmpty())))
            // ACTION_DIAL jen otevře telefon s číslem – volání musí potvrdit uživatel.
            ActionKind.DIAL -> listOf(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(a.arg.orEmpty()))))
            ActionKind.LAUNCH_APP -> listOfNotNull(a.arg?.let { ctx.packageManager.getLaunchIntentForPackage(it) })
        }
        for (intent in candidates) {
            try {
                ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            } catch (_: IllegalArgumentException) {
            }
        }
        return false
    }
}
