package cz.guardian.android.scan

import cz.guardian.android.data.EventRow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Textový report. Nikdy neobsahuje obsah zpráv, hesla, tokeny ani identifikátory SIM. */
object Report {
    private val fmt = SimpleDateFormat("d. M. yyyy HH:mm", Locale.forLanguageTag("cs-CZ"))
    fun time(ts: Long): String = fmt.format(Date(ts))

    fun build(r: ScanReport?, events: List<EventRow>): String = buildString {
        appendLine("ANDROID GUARDIAN – bezpečnostní report")
        appendLine("Vytvořeno: ${time(System.currentTimeMillis())}")
        appendLine("Report vznikl lokálně v telefonu. Neobsahuje obsah zpráv, hesla ani přístupové údaje.")
        appendLine()
        if (r == null) {
            appendLine("Zatím neproběhla žádná kontrola.")
        } else {
            appendLine("Zařízení: ${r.device.title}, ${r.device.androidLabel}, ${r.device.skin}")
            appendLine("Bezpečnostní záplata: ${r.device.securityPatch ?: "nezjištěna"}")
            appendLine("Kontrola: ${time(r.ts)} (${r.trigger})")
            appendLine("Skóre: ${r.score.value ?: "nelze spočítat"}/100 · provedeno ${r.score.performed} z ${r.score.automaticTotal} automatických kontrol · ručně ověřeno ${r.score.manualDone} z ${r.score.manualTotal}")
            appendLine("Skóre vychází jen z provedených kontrol a neznamená úplnou ochranu.")
            appendLine()
            r.results.groupBy { it.category }.forEach { (cat, list) ->
                appendLine("== ${cat.label} ==")
                list.forEach { c ->
                    appendLine("- ${c.title}: ${c.status.label} [${c.source.label}]")
                    appendLine("  ${c.summary}")
                    c.findings.filter { it.severity.weight > 0 }.forEach { f ->
                        appendLine("  * [${f.severity.label}] ${f.title}${f.packageName?.let { " ($it)" } ?: ""}")
                        appendLine("    Doporučení: ${f.recommendation}")
                    }
                }
                appendLine()
            }
        }
        appendLine("== Historie (posledních ${events.size} událostí) ==")
        events.forEach { e ->
            appendLine("${time(e.ts)} | ${e.severity.label} | ${e.type} | ${e.result} | zdroj: ${e.source}")
        }
    }
}
