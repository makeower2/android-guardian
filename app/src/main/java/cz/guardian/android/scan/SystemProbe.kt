package cz.guardian.android.scan

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.UserManager
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import android.telephony.euicc.EuiccManager
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat

data class SimInfo(
    val state: Int,
    val stateLabel: String,
    val operator: String?,
    val operatorName: String?,
    val country: String?,
    val slots: Int?,
    val esimEnabled: Boolean?,
) {
    /** Otisk pro porovnání mezi kontrolami – neobsahuje žádný identifikátor SIM. */
    val fingerprint: String get() = "$state|${operator.orEmpty()}|${country.orEmpty()}"
}

/** Systémový stav. `null` znamená „nelze zjistit“ – nikdy ne „v pořádku“. */
data class SystemState(
    val accessibility: Set<String>?,
    val deviceAdmins: Set<String>?,
    val notificationListeners: Set<String>?,
    val vpnActive: Boolean?,
    val alwaysOnVpnApp: String?,
    val vpnApps: Set<String>,
    val defaultSms: String?,
    val defaultDialer: String?,
    val devOptions: Boolean?,
    val adb: Boolean?,
    val adbWifi: Boolean?,
    val screenLock: Boolean?,
    val locationEnabled: Boolean?,
    val hasTelephony: Boolean,
    val sim: SimInfo?,
    val userProfiles: Int?,
)

object SystemProbe {

    private inline fun <T> safe(block: () -> T): T? = try {
        block()
    } catch (_: Throwable) {
        null
    }

    @Suppress("DEPRECATION")
    fun read(ctx: Context): SystemState {
        val cr = ctx.contentResolver
        val pm = ctx.packageManager

        val accessibility = safe {
            val am = ctx.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
            val fromApi = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .mapNotNull { it.resolveInfo?.serviceInfo?.packageName }
            val fromSettings = safe {
                Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                    ?.split(':')
                    ?.mapNotNull { it.substringBefore('/').trim().takeIf { s -> s.isNotEmpty() } }
            } ?: emptyList()
            (fromApi + fromSettings).toSet()
        }

        val admins = safe {
            val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            dpm.activeAdmins?.map { it.packageName }?.toSet() ?: emptySet()
        }

        val listeners = safe { NotificationManagerCompat.getEnabledListenerPackages(ctx).toSet() }

        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val vpnActive: Boolean? = if (cm == null) null else safe {
            cm.allNetworks.any { n ->
                cm.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }
        }
        // Skrytý klíč – na novějších Androidech bývá nečitelný; pak zůstane null.
        val alwaysOn = safe { Settings.Secure.getString(cr, "always_on_vpn_app") }?.takeIf { it.isNotBlank() }
        val vpnApps = safe {
            pm.queryIntentServices(Intent("android.net.VpnService"), 0)
                .mapNotNull { it.serviceInfo }
                .filter { it.permission == Manifest.permission.BIND_VPN_SERVICE }
                .map { it.packageName }
                .toSet()
        } ?: emptySet()

        val defaultSms = safe { Telephony.Sms.getDefaultSmsPackage(ctx) }
        val defaultDialer = safe { (ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).defaultDialerPackage }

        val devOptions = safe { Settings.Global.getInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1 }
        val adb = safe { Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED, 0) == 1 }
        // Bezdrátové ladění (Android 11+). Klíč není veřejný – při odepření zůstane null.
        val adbWifi = if (Build.VERSION.SDK_INT >= 30) {
            safe { Settings.Global.getInt(cr, "adb_wifi_enabled") == 1 }
        } else {
            false
        }

        val screenLock = safe { (ctx.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isDeviceSecure }

        val locationEnabled = safe {
            if (Build.VERSION.SDK_INT >= 28) {
                (ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager).isLocationEnabled
            } else {
                Settings.Secure.getInt(cr, Settings.Secure.LOCATION_MODE, 0) != Settings.Secure.LOCATION_MODE_OFF
            }
        }

        val hasTelephony = pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        val sim = if (!hasTelephony) null else safe {
            val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            SimInfo(
                state = tm.simState,
                stateLabel = simStateLabel(tm.simState),
                operator = tm.simOperator?.takeIf { it.isNotBlank() },
                operatorName = tm.simOperatorName?.takeIf { it.isNotBlank() },
                country = tm.simCountryIso?.takeIf { it.isNotBlank() },
                slots = safe { if (Build.VERSION.SDK_INT >= 30) tm.activeModemCount else tm.phoneCount },
                esimEnabled = if (Build.VERSION.SDK_INT >= 28) safe {
                    (ctx.getSystemService(Context.EUICC_SERVICE) as? EuiccManager)?.isEnabled
                } else null,
            )
        }

        val profiles = safe { (ctx.getSystemService(Context.USER_SERVICE) as UserManager).userProfiles.size }

        return SystemState(
            accessibility = accessibility,
            deviceAdmins = admins,
            notificationListeners = listeners,
            vpnActive = vpnActive,
            alwaysOnVpnApp = alwaysOn,
            vpnApps = vpnApps,
            defaultSms = defaultSms,
            defaultDialer = defaultDialer,
            devOptions = devOptions,
            adb = adb,
            adbWifi = adbWifi,
            screenLock = screenLock,
            locationEnabled = locationEnabled,
            hasTelephony = hasTelephony,
            sim = sim,
            userProfiles = profiles,
        )
    }

    private fun simStateLabel(s: Int) = when (s) {
        TelephonyManager.SIM_STATE_ABSENT -> "SIM karta není vložena"
        TelephonyManager.SIM_STATE_READY -> "SIM připravena"
        TelephonyManager.SIM_STATE_PIN_REQUIRED -> "SIM vyžaduje PIN"
        TelephonyManager.SIM_STATE_PUK_REQUIRED -> "SIM vyžaduje PUK"
        TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "SIM zamčena sítí"
        TelephonyManager.SIM_STATE_NOT_READY -> "SIM není připravena"
        TelephonyManager.SIM_STATE_PERM_DISABLED -> "SIM trvale zablokována"
        TelephonyManager.SIM_STATE_CARD_IO_ERROR -> "Chyba SIM karty"
        TelephonyManager.SIM_STATE_CARD_RESTRICTED -> "SIM omezena"
        else -> "Stav SIM neznámý"
    }
}
