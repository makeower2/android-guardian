package cz.guardian.android.identity

import java.text.Normalizer

/** Varianty zápisu údajů – lidé i weby zapisují čísla a jména různě. */
object Variants {
    fun digits(s: String) = s.filter { it.isDigit() }

    /** Národní 9místné české/slovenské číslo, pokud ho lze spolehlivě určit. */
    fun czNational(raw: String): String? {
        val d = digits(raw)
        return when {
            d.length == 9 -> d
            d.length == 12 && (d.startsWith("420") || d.startsWith("421")) -> d.substring(3)
            d.length == 14 && (d.startsWith("00420") || d.startsWith("00421")) -> d.substring(5)
            else -> null
        }
    }

    private fun prefix(raw: String): String {
        val d = digits(raw)
        return if (d.startsWith("421") || d.startsWith("00421")) "421" else "420"
    }

    fun phone(raw: String): List<String> {
        val n = czNational(raw) ?: return listOf(raw.trim(), digits(raw)).filter { it.isNotBlank() }.distinct()
        val p = prefix(raw)
        val spaced = "${n.substring(0, 3)} ${n.substring(3, 6)} ${n.substring(6)}"
        return listOf("+$p $spaced", spaced, n, "+$p$n", "00$p$n", spaced.replace(' ', '-')).distinct()
    }

    fun email(raw: String): List<String> {
        val e = raw.trim().lowercase()
        val local = e.substringBefore('@')
        return listOf(e, local).filter { it.length >= 3 }.distinct()
    }

    fun stripDiacritics(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    fun name(raw: String): List<String> {
        val n = raw.trim().replace(Regex("\\s+"), " ")
        val parts = n.split(' ')
        val reversed = if (parts.size == 2) "${parts[1]} ${parts[0]}" else null
        return listOfNotNull(n, stripDiacritics(n), reversed).distinct()
    }

    fun of(type: IdType, value: String): List<String> = when (type) {
        IdType.PHONE -> phone(value)
        IdType.EMAIL -> email(value)
        IdType.NAME -> name(value)
        IdType.OTHER -> listOf(value.trim())
    }

    /** Zda vstup vypadá jako platný údaj daného typu (jen základní kontrola). */
    fun valid(type: IdType, value: String): Boolean = when (type) {
        IdType.PHONE -> digits(value).length in 6..15
        IdType.EMAIL -> Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(value.trim())
        IdType.NAME -> value.trim().length >= 3 && value.trim().contains(' ')
        IdType.OTHER -> value.trim().length >= 3
    }
}
