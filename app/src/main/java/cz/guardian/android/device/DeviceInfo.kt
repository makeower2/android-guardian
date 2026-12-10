package cz.guardian.android.device

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import cz.guardian.android.scan.ActionKind
import cz.guardian.android.scan.SettingsAction
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class DeviceProfile(
    val manufacturer: String,
    val brand: String,
    val model: String,
    val androidRelease: String,
    val sdk: Int,
    val securityPatch: String?,
    val skin: String,
    val vendorNotes: List<String>,
    val hasTelephony: Boolean,
    val likelyEmulator: Boolean,
    val backgroundAction: SettingsAction,
) {
    val title: String get() = "${manufacturer.replaceFirstChar { it.uppercase() }} $model"
    val androidLabel: String get() = "Android $androidRelease (API $sdk)"
}

object DeviceInfo {

    fun detect(ctx: Context): DeviceProfile {
        val m = Build.MANUFACTURER.orEmpty().lowercase()
        val brand = Build.BRAND.orEmpty().lowercase()
        val key = "$m $brand"
        val notes = mutableListOf<String>()

        val skin = when {
            "samsung" in key -> "One UI (Samsung)".also {
                notes += "Samsung může „uspávat“ aplikace na pozadí. Pro plánované kontroly přidej Guardian mezi „Nikdy neuspávané aplikace“ (Péče o zařízení → Baterie)."
            }
            "xiaomi" in key || "redmi" in key || "poco" in key -> "MIUI / HyperOS (Xiaomi)".also {
                notes += "Xiaomi/Redmi/POCO běžně blokuje práci na pozadí. Povol „Automatické spouštění“ a nastav úsporu baterie na „Bez omezení“, jinak plánované kontroly nemusí proběhnout."
                notes += "MIUI/HyperOS mají vlastní správce oprávnění; některá systémová nastavení se mohou otevírat jinde než na čistém Androidu."
            }
            "huawei" in key -> "EMUI / HarmonyOS (Huawei)".also {
                notes += "Huawei agresivně ukončuje aplikace na pozadí. V nastavení „Spouštění aplikací“ povol Guardianu ruční správu."
                notes += "Bez služeb Google nebudou fungovat návody pro účet Google na tomto zařízení – použij počítač nebo jiný telefon."
            }
            "honor" in key -> "MagicOS (Honor)".also {
                notes += "Honor omezuje práci na pozadí. Povol ruční správu spouštění aplikací."
            }
            "oneplus" in key -> "OxygenOS (OnePlus)".also {
                notes += "OnePlus může omezovat aplikace na pozadí – nastav optimalizaci baterie na „Neoptimalizovat“."
            }
            "oppo" in key -> "ColorOS (OPPO)".also {
                notes += "ColorOS omezuje automatické spouštění. Povol ho Guardianu ve správě aplikací."
            }
            "realme" in key -> "realme UI".also {
                notes += "realme UI omezuje automatické spouštění. Povol ho Guardianu ve správě aplikací."
            }
            "vivo" in key || "iqoo" in key -> "Funtouch OS / OriginOS (vivo)".also {
                notes += "vivo omezuje práci na pozadí. Povol „Vysoká spotřeba energie na pozadí“ pro Guardian."
            }
            "google" in key -> "Pixel (téměř čistý Android)"
            "motorola" in key -> "My UX (téměř čistý Android)"
            "nokia" in key || "hmd" in key -> "Android One / téměř čistý Android"
            "sony" in key -> "Sony (téměř čistý Android)"
            "asus" in key -> "ZenUI / Asus"
            else -> "Neznámá nadstavba – kontroly používají jen veřejné rozhraní Androidu"
        }

        if (Build.VERSION.SDK_INT < 29) {
            notes += "Android ${Build.VERSION.RELEASE}: neexistuje samostatné oprávnění „poloha na pozadí“ – každá aplikace s polohou ji může používat i na pozadí."
        }
        if (Build.VERSION.SDK_INT < 31) {
            notes += "Systémový přehled ochrany soukromí (historie přístupů k mikrofonu, kameře a poloze) je dostupný až od Androidu 12."
        }

        val autostart = when {
            "xiaomi" in key || "redmi" in key || "poco" in key ->
                SettingsAction("Otevřít automatické spouštění", ActionKind.AUTOSTART,
                    "com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity")
            "huawei" in key || "honor" in key ->
                SettingsAction("Otevřít spouštění aplikací", ActionKind.AUTOSTART,
                    "com.huawei.systemmanager/com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")
            else -> SettingsAction("Otevřít optimalizaci baterie", ActionKind.BATTERY)
        }

        val fp = Build.FINGERPRINT.orEmpty()
        val emulator = fp.startsWith("generic") || fp.contains("emulator") || Build.MODEL.contains("sdk_gphone") ||
            Build.HARDWARE.contains("ranchu") || Build.HARDWARE.contains("goldfish")

        return DeviceProfile(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            brand = Build.BRAND.orEmpty(),
            model = Build.MODEL.orEmpty(),
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdk = Build.VERSION.SDK_INT,
            securityPatch = Build.VERSION.SECURITY_PATCH?.takeIf { it.isNotBlank() },
            skin = skin,
            vendorNotes = notes,
            hasTelephony = ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY),
            likelyEmulator = emulator,
            backgroundAction = autostart,
        )
    }

    /** Stáří bezpečnostní záplaty ve dnech, nebo null, pokud datum nelze přečíst. */
    fun patchAgeDays(patch: String?, today: LocalDate = LocalDate.now()): Long? = try {
        if (patch == null) null else ChronoUnit.DAYS.between(LocalDate.parse(patch), today)
    } catch (_: Exception) {
        null
    }
}
