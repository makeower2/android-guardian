package cz.guardian.android.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectionLogicTest {
    // --- AlertMatcher ---
    @Test fun telegramLoginAlert_matches() {
        val m = AlertMatcher.match("org.telegram.messenger", "Telegram", "Nové přihlášení. Zdravíme, zaznamenali jsme přihlášení do vašeho účtu z nového zařízení", false)
        assertEquals(AlertService.TELEGRAM, m?.service)
    }
    @Test fun telegramMessageFromPerson_ignored() {
        assertNull(AlertMatcher.match("org.telegram.messenger", "Petr", "včera jsem se přihlásil do školy", false))
    }
    @Test fun whatsappLinkedDevice_matches() {
        assertNotNull(AlertMatcher.match("com.whatsapp", "WhatsApp", "A new device was linked to your account", false))
    }
    @Test fun googleSecurityAlert_matches() {
        val m = AlertMatcher.match("com.google.android.gms", "Upozornění zabezpečení", "Nové přihlášení na zařízení Windows", false)
        assertEquals(Severity.HIGH, m?.severity)
    }
    @Test fun gmailNonGoogleMail_ignored() {
        assertNull(AlertMatcher.match("com.google.android.gm", "E-shop", "Nové přihlášení do vašeho účtu e-shopu", false))
    }
    @Test fun smsCode_matchesOnlyWithServiceAndDigits() {
        assertEquals(AlertService.SMS_CODE, AlertMatcher.match("x.sms", "WhatsApp", "Váš kód pro WhatsApp: 123-456", true)?.service)
        assertNull(AlertMatcher.match("x.sms", "Mamka", "kód od branky je 1234", true))
        assertNull(AlertMatcher.match("x.sms", "Google", "Google kód přijde brzy", true))
    }
    @Test fun unwatchedPackage_ignored() {
        assertNull(AlertMatcher.match("com.example", "Telegram", "new login", false))
    }

    // --- FirewallPolicy ---
    private fun ref(pkg: String, sys: Boolean = false, level: RiskLevel = RiskLevel.NORMAL, remote: Boolean = false) = AppRef(pkg, sys, level, remote)
    private val own = "cz.guardian.android"

    @Test fun firewall_defaultsBlockSuspiciousAndRemote() {
        val r = FirewallPolicy.decide(FirewallSettings(enabled = true), listOf(
            ref("a.sus", level = RiskLevel.SUSPICIOUS), ref("b.remote", remote = true), ref("c.ok"), ref(own, level = RiskLevel.SUSPICIOUS)), own)
        assertEquals(BlockReason.SUSPICIOUS, r["a.sus"]); assertEquals(BlockReason.REMOTE, r["b.remote"])
        assertFalse("c.ok" in r); assertFalse(own in r)
    }
    @Test fun firewall_systemOnlyManual_allowedWins() {
        val s = FirewallSettings(enabled = true, lockdown = true, manualBlocked = setOf("sys.x"), allowed = setOf("u.y"))
        val r = FirewallPolicy.decide(s, listOf(ref("sys.x", sys = true), ref("sys.z", sys = true), ref("u.y", level = RiskLevel.SUSPICIOUS), ref("u.w")), own)
        assertEquals(BlockReason.MANUAL, r["sys.x"]); assertFalse("sys.z" in r); assertFalse("u.y" in r)
        assertEquals(BlockReason.LOCKDOWN, r["u.w"])
    }
    @Test fun firewall_quarantine() {
        val s = FirewallSettings(enabled = true, quarantineNew = true, quarantine = setOf("n.new"))
        assertEquals(BlockReason.QUARANTINE, FirewallPolicy.decide(s, listOf(ref("n.new")), own)["n.new"])
    }

    // --- Cleanup ---
    @Test fun cleanup_optionalStepsNeedApp() {
        val none = Cleanup.applicable(emptySet()).map { it.id }
        assertTrue("google_password" in none); assertFalse("whatsapp" in none)
        assertTrue("whatsapp" in Cleanup.applicable(setOf("com.whatsapp")).map { it.id })
        assertEquals(Cleanup.all.size, Cleanup.all.map { it.id }.toSet().size)
    }

    // --- RiskEngine: přeposílání SMS ---
    @Test fun sideloadedSmsForwarder_isSuspicious() {
        val a = AppInfo("x.fwd", "x.fwd", false, null, true, setOf(Perm.RECEIVE_SMS, Perm.SEND_SMS), setOf(Perm.RECEIVE_SMS, Perm.SEND_SMS), "1", 0L, 0L)
        assertEquals(RiskLevel.SUSPICIOUS, RiskEngine.assess(a, emptySet(), emptySet(), emptySet(), 34).level)
    }
}
