package cz.guardian.android.scan

data class ScoreItem(val checkTitle: String, val penalty: Int, val note: String)

data class Score(
    /** null = žádná kontrola neproběhla, skóre nelze spočítat. */
    val value: Int?,
    val items: List<ScoreItem>,
    val performed: Int,
    val automaticTotal: Int,
    val manualDone: Int,
    val manualTotal: Int,
    val unavailable: Int,
    val risks: Int,
    val serious: Int,
) {
    val coveragePercent: Int get() = if (automaticTotal == 0) 0 else performed * 100 / automaticTotal
}

/**
 * Skóre = 100 − srážky za nálezy v PROVEDENÝCH kontrolách.
 * Nedostupné a neprovedené kontroly se nezapočítávají jako úspěšné – snižují „pokrytí“,
 * které se zobrazuje vedle skóre.
 */
object ScoreCalc {
    const val MAX_PENALTY_PER_CHECK = 30

    fun compute(results: List<CheckResult>): Score {
        val automatic = results.filter { !it.manual }
        val manual = results.filter { it.manual }
        val done = results.filter { it.status == CheckStatus.DONE }
        val items = done.mapNotNull { r ->
            val raw = r.findings.sumOf { it.severity.weight }
            val p = raw.coerceAtMost(MAX_PENALTY_PER_CHECK)
            if (p == 0) null else ScoreItem(
                r.title, p,
                r.findings.filter { it.severity.weight > 0 }
                    .groupingBy { it.severity.label }.eachCount()
                    .entries.joinToString { "${it.value}× ${it.key.lowercase()}" } +
                    if (raw > p) " (srážka omezena na $MAX_PENALTY_PER_CHECK)" else "",
            )
        }.sortedByDescending { it.penalty }
        val all = done.flatMap { it.findings }
        return Score(
            value = if (done.isEmpty()) null else (100 - items.sumOf { it.penalty }).coerceIn(0, 100),
            items = items,
            performed = automatic.count { it.status == CheckStatus.DONE },
            automaticTotal = automatic.size,
            manualDone = manual.count { it.status == CheckStatus.DONE },
            manualTotal = manual.size,
            unavailable = automatic.count {
                it.status in setOf(CheckStatus.UNSUPPORTED, CheckStatus.RESTRICTED, CheckStatus.ERROR, CheckStatus.NEEDS_CONSENT)
            },
            risks = all.count { it.severity.weight > 0 },
            serious = all.count { it.severity == Severity.HIGH || it.severity == Severity.CRITICAL },
        )
    }
}
