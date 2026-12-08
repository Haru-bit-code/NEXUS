package dev.nexus.hub

import org.json.JSONObject

/** Wording that changes a rule score. The lists are shared with the backend. */
class Signals(keep: List<String> = emptyList(), urgent: List<String> = emptyList(), promotion: List<String> = emptyList()) {
    private val keep = keep.map(::phrase)
    private val urgent = urgent.map(::phrase)
    private val promotion = promotion.map(::phrase)

    /** Transactions, security and urgent wording: neither advert wording nor habits may lower these. */
    fun protects(text: String) = any(keep, text) || (any(urgent, text) && !any(promotion, text))

    /** Adverts are held below grouped review; urgent wording enters priority. */
    fun apply(base: Decision, text: String): Decision {
        val kept = any(keep, text)
        return when {
            !kept && any(promotion, text) -> base.copy(score = minOf(base.score, 40))
            any(urgent, text) -> base.copy(score = maxOf(base.score, 90))
            else -> base
        }
    }

    private fun any(list: List<Regex>, text: String) = list.any { it.containsMatchIn(text) }

    companion object {
        /** Whole words only, so "sale" does not match "wholesale". */
        private fun phrase(words: String) = Regex(
            (if (words.first().isLetterOrDigit()) "(?<![a-z0-9])" else "") + Regex.escape(words) +
                (if (words.last().isLetterOrDigit()) "(?![a-z0-9])" else ""), RegexOption.IGNORE_CASE)

        fun parse(raw: String): Signals {
            val doc = JSONObject(raw)
            fun list(name: String) = doc.getJSONArray(name).let { a -> (0 until a.length()).map(a::getString) }
            return Signals(list("keep"), list("urgent"), list("promotion"))
        }
    }
}
