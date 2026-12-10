package cz.guardian.android.scan

/** Čistá data o aplikaci – bez závislosti na Androidu, aby šla testovat. */
data class AppInfo(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val installer: String?,
    val hasLauncher: Boolean,
    val requested: Set<String>,
    val granted: Set<String>,
    val versionName: String?,
    val firstInstall: Long,
    val lastUpdate: Long,
    val enabled: Boolean = true,
) {
    fun has(permission: String) = permission in granted
    fun requests(permission: String) = permission in requested
}

object Perm {
    const val FINE = "android.permission.ACCESS_FINE_LOCATION"
    const val COARSE = "android.permission.ACCESS_COARSE_LOCATION"
    const val BACKGROUND = "android.permission.ACCESS_BACKGROUND_LOCATION"
    const val MIC = "android.permission.RECORD_AUDIO"
    const val CAMERA = "android.permission.CAMERA"
    const val READ_SMS = "android.permission.READ_SMS"
    const val RECEIVE_SMS = "android.permission.RECEIVE_SMS"
    const val RECEIVE_MMS = "android.permission.RECEIVE_MMS"
    const val SEND_SMS = "android.permission.SEND_SMS"
    const val CALL_LOG = "android.permission.READ_CALL_LOG"
    const val OUTGOING_CALLS = "android.permission.PROCESS_OUTGOING_CALLS"
    const val PHONE_STATE = "android.permission.READ_PHONE_STATE"
    const val CALL_PHONE = "android.permission.CALL_PHONE"
    const val ANSWER_CALLS = "android.permission.ANSWER_PHONE_CALLS"
    const val CONTACTS = "android.permission.READ_CONTACTS"
    const val USAGE_STATS = "android.permission.PACKAGE_USAGE_STATS"
    const val OVERLAY = "android.permission.SYSTEM_ALERT_WINDOW"
    const val INSTALL = "android.permission.REQUEST_INSTALL_PACKAGES"
}

object InstallSource {
    private val stores = mapOf(
        "com.android.vending" to "Google Play",
        "com.sec.android.app.samsungapps" to "Galaxy Store (Samsung)",
        "com.huawei.appmarket" to "Huawei AppGallery",
        "com.hihonor.appmarket" to "Honor App Market",
        "com.xiaomi.market" to "Xiaomi GetApps",
        "com.xiaomi.mipicks" to "Xiaomi GetApps",
        "com.heytap.market" to "OPPO / realme App Market",
        "com.oppo.market" to "OPPO App Market",
        "com.bbk.appstore" to "vivo App Store",
        "org.fdroid.fdroid" to "F-Droid",
        "com.aurora.store" to "Aurora Store",
        "com.amazon.venezia" to "Amazon Appstore",
    )
    private val fileInstallers = setOf(
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.miui.packageinstaller",
    )
    const val ADB = "com.android.shell"

    fun describe(installer: String?): String = when {
        installer == null -> "Zdroj nezjištěn (předinstalováno nebo ruční instalace)"
        installer == ADB -> "Instalováno z počítače přes ADB"
        installer in stores -> stores.getValue(installer)
        installer in fileInstallers -> "Ruční instalace ze souboru APK"
        else -> "Jiný zdroj ($installer)"
    }

    /** Instalace mimo obchod s aplikacemi (soubor APK nebo ADB). */
    fun isOutsideStore(installer: String?): Boolean =
        installer == null || installer == ADB || installer in fileInstallers
}
