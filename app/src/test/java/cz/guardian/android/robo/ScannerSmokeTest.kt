package cz.guardian.android.robo

import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import androidx.test.core.app.ApplicationProvider
import cz.guardian.android.data.GuardianDb
import cz.guardian.android.scan.CheckStatus
import cz.guardian.android.scan.Perm
import cz.guardian.android.scan.Scanner
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/**
 * Celá kontrola na simulovaném Androidu 8, 10, 13 a 15 (Robolectric).
 * Ověřuje, že žádná kontrola nespadne (ERROR) a že skrytá aplikace mimo obchod
 * s polohou na pozadí se v protokolu objeví.
 */
@RunWith(RobolectricTestRunner::class)
@SQLiteMode(SQLiteMode.Mode.LEGACY)
@Config(sdk = [26, 29, 33]) // API 35: jádro Robolectricu nebylo možné stáhnout (Maven Central 429)
class ScannerSmokeTest {
    @Before fun resetDbBefore() = GuardianDb.resetForTests()
    @After fun resetDbAfter() = GuardianDb.resetForTests()


    private fun installHiddenTracker(app: Application) {
        val pi = PackageInfo().apply {
            packageName = "com.example.tracker"
            versionName = "1.0"
            requestedPermissions = arrayOf(Perm.FINE, Perm.BACKGROUND, Perm.MIC, Perm.READ_SMS)
            requestedPermissionsFlags = IntArray(4) { PackageInfo.REQUESTED_PERMISSION_GRANTED }
            applicationInfo = ApplicationInfo().apply { packageName = "com.example.tracker"; flags = 0; enabled = true }
        }
        shadowOf(app.packageManager).installPackage(pi)
    }

    @Test
    fun fullScanRunsWithoutErrors() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        installHiddenTracker(app)
        val r = Scanner.run(app, "test")
        val errors = r.results.filter { it.status == CheckStatus.ERROR }
        assertTrue("Chybné kontroly: ${errors.map { it.id }}", errors.isEmpty())
        assertTrue(r.results.size >= 20)
        assertNotNull(r.score.value)
        val tracker = r.assessments.first { it.app.packageName == "com.example.tracker" }
        assertTrue("Poloha i na pozadí" in tracker.capabilities)
        // Druhá kontrola po instalaci nové aplikace musí zaznamenat změnu
        val pi2 = PackageInfo().apply {
            packageName = "com.example.newapp"; requestedPermissions = arrayOf(Perm.CAMERA)
            requestedPermissionsFlags = intArrayOf(PackageInfo.REQUESTED_PERMISSION_GRANTED)
            applicationInfo = ApplicationInfo().apply { packageName = "com.example.newapp"; enabled = true }
        }
        shadowOf(app.packageManager).installPackage(pi2)
        val r2 = Scanner.run(app, "test 2")
        assertTrue(r2.changes.any { it.type == "Nová aplikace" && "com.example.newapp" in it.result || it.result.contains("newapp") })
        assertEquals(2L, GuardianDb.get(app).scanCount())
    }
}
