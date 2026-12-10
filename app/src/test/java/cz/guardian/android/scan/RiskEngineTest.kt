package cz.guardian.android.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskEngineTest {
    private fun app(
        pkg: String = "com.example.app", system: Boolean = false, installer: String? = "com.android.vending",
        launcher: Boolean = true, granted: Set<String> = emptySet(), requested: Set<String> = granted,
    ) = AppInfo(pkg, pkg, system, installer, launcher, requested, granted, "1.0", 0L, 0L)

    @Test fun noSensitivePermissions_isNone() {
        assertEquals(RiskLevel.NONE, RiskEngine.assess(app(), emptySet(), emptySet(), emptySet(), 34).level)
    }

    @Test fun cameraOnly_isNormal() {
        assertEquals(RiskLevel.NORMAL, RiskEngine.assess(app(granted = setOf(Perm.CAMERA)), emptySet(), emptySet(), emptySet(), 34).level)
    }

    @Test fun hiddenSideloadedWithAccessibility_isSuspicious() {
        val a = app(installer = null, launcher = false, granted = setOf(Perm.FINE, Perm.BACKGROUND))
        val r = RiskEngine.assess(a, setOf(a.packageName), emptySet(), emptySet(), 34)
        assertEquals(RiskLevel.SUSPICIOUS, r.level)
        assertTrue(r.reasons.isNotEmpty())
    }

    @Test fun systemAppNeverAboveNormal() {
        val a = app(system = true, launcher = false, granted = setOf(Perm.MIC, Perm.CAMERA, Perm.READ_SMS, Perm.FINE, Perm.BACKGROUND, Perm.CONTACTS))
        assertEquals(RiskLevel.NORMAL, RiskEngine.assess(a, setOf(a.packageName), setOf(a.packageName), emptySet(), 34).level)
    }

    @Test fun remoteToolWithAccessibility_isSuspicious() {
        val a = app(pkg = "com.anydesk.anydeskandroid")
        assertEquals(RiskLevel.SUSPICIOUS, RiskEngine.assess(a, setOf(a.packageName), emptySet(), emptySet(), 34).level)
    }

    @Test fun manySurveillanceCapabilities_isUnusual() {
        val a = app(granted = setOf(Perm.FINE, Perm.BACKGROUND, Perm.MIC, Perm.CAMERA, Perm.READ_SMS, Perm.CONTACTS))
        assertEquals(RiskLevel.UNUSUAL, RiskEngine.assess(a, emptySet(), emptySet(), emptySet(), 34).level)
    }

    @Test fun oldAndroid_locationCountsAsBackground() {
        val r = RiskEngine.assess(app(granted = setOf(Perm.FINE)), emptySet(), emptySet(), emptySet(), 28)
        assertTrue("Poloha i na pozadí" in r.capabilities)
    }

    @Test fun nameAloneDoesNotMakeSuspicious() {
        val a = app(pkg = "com.spy.tracker.hidden")
        assertEquals(RiskLevel.NONE, RiskEngine.assess(a, emptySet(), emptySet(), emptySet(), 34).level)
    }
}
