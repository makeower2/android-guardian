package cz.guardian.android.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallSourceAndGuidesTest {
    @Test fun storesAreNotSideloaded() {
        assertFalse(InstallSource.isOutsideStore("com.android.vending"))
        assertFalse(InstallSource.isOutsideStore("com.sec.android.app.samsungapps"))
    }

    @Test fun fileAndAdbAreOutsideStore() {
        assertTrue(InstallSource.isOutsideStore(null))
        assertTrue(InstallSource.isOutsideStore("com.google.android.packageinstaller"))
        assertTrue(InstallSource.isOutsideStore(InstallSource.ADB))
    }

    @Test fun messagingGuidesOnlyWhenInstalled() {
        val none = Guides.applicable(emptySet()).map { it.id }
        assertFalse("man_whatsapp" in none)
        assertTrue("man_google_devices" in none)
        assertTrue("man_call_forwarding" in none)
        val wa = Guides.applicable(setOf(Guides.WHATSAPP)).map { it.id }
        assertTrue("man_whatsapp" in wa)
    }

    @Test fun manualGuideWithoutMarkIsManualStatus() {
        val g = Guides.all.first { it.id == "man_maps_sharing" }
        assertEquals(CheckStatus.MANUAL, Guides.toResult(g, null, 0L, emptySet()).status)
        val bad = Guides.toResult(g, ManualMark(1L, ok = false), 0L, emptySet())
        assertEquals(CheckStatus.DONE, bad.status)
        assertEquals(Severity.HIGH, bad.maxSeverity)
    }

    @Test fun mmiCodesNeverAutoDialMarkedCorrectly() {
        val codes = Guides.all.first { it.id == "man_call_forwarding" }.codes
        assertTrue(codes.any { it.code == "*#21#" && !it.changesSettings })
        assertTrue(codes.any { it.code == "##002#" && it.changesSettings })
    }
}
