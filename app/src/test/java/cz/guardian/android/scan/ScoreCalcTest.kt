package cz.guardian.android.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScoreCalcTest {
    private fun r(id: String, status: CheckStatus, vararg sev: Severity, manual: Boolean = false) = CheckResult(
        id = id, title = id, category = Category.SYSTEM, what = "", status = status, summary = "",
        source = Source.AUTO, timestamp = 0L, manual = manual,
        findings = sev.mapIndexed { i, s -> Finding("$id:$i", "f", "", s, Source.AUTO, "") },
    )

    @Test fun nothingPerformed_noScore() {
        val s = ScoreCalc.compute(listOf(r("a", CheckStatus.UNSUPPORTED), r("b", CheckStatus.RESTRICTED)))
        assertNull(s.value)
        assertEquals(0, s.performed)
        assertEquals(2, s.unavailable)
    }

    @Test fun unavailableIsNotCountedAsSuccess() {
        val s = ScoreCalc.compute(listOf(r("a", CheckStatus.DONE), r("b", CheckStatus.RESTRICTED)))
        assertEquals(100, s.value)
        assertEquals(50, s.coveragePercent)
    }

    @Test fun penaltiesAndCap() {
        val s = ScoreCalc.compute(listOf(
            r("a", CheckStatus.DONE, Severity.HIGH, Severity.HIGH, Severity.HIGH), // 45 -> 30
            r("b", CheckStatus.DONE, Severity.MEDIUM, Severity.INFO),
        ))
        assertEquals(100 - 30 - 7, s.value)
        assertEquals(3, s.serious)
        assertEquals(4, s.risks)
    }

    @Test fun undoneManualChecksNotCounted() {
        val s = ScoreCalc.compute(listOf(r("a", CheckStatus.DONE), r("m", CheckStatus.MANUAL, manual = true)))
        assertEquals(100, s.value)
        assertEquals(0, s.manualDone)
        assertEquals(1, s.manualTotal)
    }

    @Test fun neverBelowZero() {
        val list = (1..10).map { r("c$it", CheckStatus.DONE, Severity.CRITICAL, Severity.CRITICAL) }
        assertEquals(0, ScoreCalc.compute(list).value)
    }
}
