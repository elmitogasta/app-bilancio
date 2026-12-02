package it.marco.bilancio.logic

import it.marco.bilancio.data.Category
import java.text.Normalizer
import java.time.LocalDate
import java.util.Locale

/** Dati ricavati da una frase detta a voce, da confermare prima del salvataggio. */
data class Prefill(
    val amountCents: Long?,
    val categoryId: Long?,
    val date: LocalDate,
    val description: String,
    val heard: String
)

object VoiceParser {

    /** Parole chiave per le categorie predefinite (chiave = nome normalizzato). */
    private val KEYWORDS: Map<String, List<String>> = mapOf(
        "alimentari e casa" to listOf(
            "spesa", "supermercato", "alimentari", "esselunga", "coop", "conad", "carrefour", "lidl", "eurospin",
            "penny", "aldi", "md", "despar", "famila", "bennet", "ipercoop", "mercato", "pane", "panetteria",
            "frutta", "verdura", "macelleria", "salumeria", "latte", "detersivi", "detersivo"
        ),
        "carburante" to listOf(
            "benzina", "gasolio", "diesel", "carburante", "gpl", "metano", "distributore", "pieno", "rifornimento"
        ),
        "utenze" to listOf(
            "luce", "gas", "acqua", "bolletta", "bollette", "enel", "telefono", "internet", "fibra", "cellulare",
            "ricarica telefonica", "rifiuti", "tari", "tim", "vodafone", "wind", "iliad", "fastweb", "elettricita"
        ),
        "manutenzione auto" to listOf(
            "meccanico", "tagliando", "gomme", "pneumatici", "revisione", "carrozziere", "carrozzeria", "officina",
            "olio", "autolavaggio", "lavaggio auto", "freni"
        ),
        "spese personali" to listOf(
            "personale", "personali", "parrucchiere", "barbiere", "bar", "caffe", "colazione", "pizza", "pizzeria",
            "ristorante", "cena", "pranzo", "aperitivo", "cinema", "hobby", "libro", "tabacchi"
        ),
        "spese extra figli" to listOf(
            "figli", "figlio", "figlia", "scuola", "scolastici", "scolastico", "gita", "calcio", "piscina",
            "quaderni", "cartoleria", "zaino", "mensa", "libri"
        ),
        "salute e farmacia" to listOf(
            "farmacia", "medicine", "medicina", "farmaco", "farmaci", "medico", "visita", "dentista", "ticket",
            "ottico", "occhiali", "analisi", "fisioterapista"
        ),
        "animali" to listOf(
            "cane", "gatto", "veterinario", "crocchette", "animali", "toelettatura", "antiparassitario"
        ),
        "abbigliamento e calzature" to listOf(
            "vestiti", "scarpe", "abbigliamento", "calzature", "maglia", "maglione", "pantaloni", "giacca",
            "giubbotto", "camicia", "zalando", "intimo"
        ),
        "abbonamenti" to listOf(
            "abbonamento", "netflix", "spotify", "palestra", "prime", "disney", "dazn", "sky", "software", "icloud"
        ),
        "assicurazioni e tasse" to listOf(
            "assicurazione", "bollo", "tasse", "tassa", "imu", "f24", "polizza", "rc auto"
        ),
        "casa - manutenzione" to listOf(
            "idraulico", "elettricista", "ferramenta", "leroy", "ikea", "bricolage", "brico", "mobili",
            "riparazione", "pittore", "imbianchino", "caldaia"
        ),
        "trasporti" to listOf(
            "pedaggio", "autostrada", "parcheggio", "treno", "bus", "autobus", "pullman", "taxi", "metro",
            "biglietto", "telepass"
        ),
        "regali e ricorrenze" to listOf(
            "regalo", "regali", "compleanno", "natale", "matrimonio", "battesimo", "comunione", "anniversario"
        )
    )

    private val STOP_WORDS = setOf("spese", "spesa", "extra", "altro", "casa", "e", "di")

    private val NUMBER = Regex("""(\d{1,3}(?:\.\d{3})+|\d+)(?:[,.](\d{1,2}))?""")
    private val CENTS_AFTER = Regex("""^\s*(?:€|euro)?\s*e\s+(\d{1,2})(?:\s*centesimi)?""", RegexOption.IGNORE_CASE)

    fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(Locale.ITALY), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace('–', '-')

    private fun containsWord(text: String, word: String): Boolean =
        Regex("(^|[^a-z0-9])" + Regex.escape(word) + "($|[^a-z0-9])").containsMatchIn(text)

    fun parse(text: String, categories: List<Category>, today: LocalDate): Prefill {
        // Importo
        var amount: Long? = null
        var amountRange: IntRange? = null
        val m = NUMBER.find(text)
        if (m != null) {
            val intPart = m.groupValues[1].replace(".", "").toLongOrNull()
            val dec = m.groupValues[2]
            var cents = when (dec.length) {
                0 -> 0L
                1 -> dec.toLong() * 10
                else -> dec.toLong()
            }
            var end = m.range.last
            if (dec.isEmpty()) {
                val rest = text.substring(m.range.last + 1)
                val c = CENTS_AFTER.find(rest)
                if (c != null) {
                    cents = c.groupValues[1].toLong()
                    end = m.range.last + 1 + c.range.last
                }
            }
            if (intPart != null) {
                amount = intPart * 100 + cents
                amountRange = m.range.first..end
            }
        }

        val norm = normalize(text)

        // Data
        val date = when {
            norm.contains("altro ieri") -> today.minusDays(2)
            containsWord(norm, "ieri") -> today.minusDays(1)
            else -> today
        }

        // Categoria: punteggio sulle parole chiave trovate
        var bestId: Long? = null
        var bestScore = 0
        for (cat in categories) {
            val name = normalize(cat.name)
            val words = (KEYWORDS[name] ?: emptyList()) +
                name.split(Regex("[^a-z0-9]+")).filter { it.length >= 3 && it !in STOP_WORDS }
            var score = 0
            for (w in words.distinct()) if (containsWord(norm, w)) score += w.length
            if (score > bestScore) {
                bestScore = score
                bestId = cat.id
            }
        }

        // Descrizione: la frase senza importo e parole di servizio
        var desc = text
        if (amountRange != null) desc = desc.removeRange(amountRange)
        desc = desc.replace(Regex("(?i)\\b(euro|eur)\\b"), " ").replace("€", " ")
        desc = desc.replace(Regex("(?i)\\b(ho speso|ho pagato|spesi|speso|pagato)\\b"), " ")
        desc = desc.replace(Regex("(?i)(l'altro ieri|\\baltro ieri\\b|\\bieri\\b|\\boggi\\b)"), " ")
        desc = desc.replace(Regex("\\s+"), " ").trim().trim(',', '.', '-', ' ')
        desc = desc.replaceFirstChar { it.titlecase(Locale.ITALY) }

        return Prefill(amount, bestId, date, desc, text)
    }
}
