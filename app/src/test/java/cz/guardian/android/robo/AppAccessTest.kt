package cz.guardian.android.robo

import android.content.pm.PackageInfo
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import cz.guardian.android.firewall.AppAccess
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.SQLiteMode(org.robolectric.annotation.SQLiteMode.Mode.LEGACY)
@Config(sdk = [26, 33])
class AppAccessTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    private fun install(pkg: String, perms: Array<String>, granted: BooleanArray) {
        val pi = PackageInfo().apply {
            packageName = pkg
            requestedPermissions = perms
            requestedPermissionsFlags = IntArray(perms.size) { if (granted[it]) PackageInfo.REQUESTED_PERMISSION_GRANTED else 0 }
            applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = pkg }
        }
        shadowOf(ctx.packageManager).installPackage(pi)
    }

    @Test fun notInstalled_isClean() {
        assertFalse(AppAccess.isInstalled(ctx, "x.gone"))
        assertTrue(AppAccess.residual(ctx, "x.gone").isEmpty())
    }

    @Test fun onlyGrantedSensitivePermissionsReported() {
        install("x.spy", arrayOf("android.permission.RECORD_AUDIO", "android.permission.CAMERA", "android.permission.INTERNET"), booleanArrayOf(true, false, true))
        assertEquals(listOf("Mikrofon"), AppAccess.residual(ctx, "x.spy"))
    }
}
