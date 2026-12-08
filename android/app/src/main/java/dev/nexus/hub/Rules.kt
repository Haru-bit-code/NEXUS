package dev.nexus.hub

import android.content.Context
import org.json.JSONArray

data class Decision(val category: String, val score: Int) {
    val lane: String get() = when {
        score >= 80 -> "priority"
        score >= 50 -> "grouped"
        else -> "quiet"
    }
}
data class Rule(val category: String, val score: Int, val terms: List<String>)

class Rules(private val rules: List<Rule>, private val model: PortableModel? = null, private val signals: Signals = Signals()) {
    fun decide(text: String, critical: Boolean): Decision =
        if (critical) match(text, true) else signals.apply(match(text, false), text)
    fun protects(text: String) = signals.protects(text)
    private fun match(text: String, critical: Boolean): Decision {
        val rule = rules.firstOrNull { row -> row.terms.any { text.contains(it, ignoreCase = true) } }
        if (rule != null) return Decision(rule.category, if (critical) 100 else rule.score)
        val category = model?.predict(text) ?: "other"
        return Decision(category, if (critical) 100 else if (category == "other") 30 else 55)
    }
    companion object {
        fun load(context: Context): Rules {
            val array = JSONArray(context.assets.open("rules.json").bufferedReader().use { it.readText() })
            val model = runCatching {
                context.assets.open("classifier-v1.json").bufferedReader().use { PortableModel.parse(it.readText()) }
            }.getOrNull()
            return Rules((0 until array.length()).map {
                val row = array.getJSONObject(it)
                val terms = row.getJSONArray("terms")
                Rule(row.getString("category"), row.getInt("score"), (0 until terms.length()).map(terms::getString))
            }, model, Signals.parse(context.assets.open("signals.json").bufferedReader().use { it.readText() }))
        }
        // Always excluded: wording or a split-digit shape that marks a one-time code.
        private val protected = Regex("""(?i)\b(otp|one[ -]?time|passcode|verification code|authentication code|security code)\b|(?<!\d)\d{3}[ -]\d{3}(?!\d)|(कोड|ओटीपी|पिन)\D{0,20}\d{3,}""")
        // Excluded only next to digits, so amounts, years and order numbers still arrive.
        private val credential = Regex("""(?i)\b(code|pin|password|verify|verification|log[ -]?in|sign[ -]?in|2fa|cvv)\b""")
        private val shortNumber = Regex("""\d{3,}""")
        private val longNumber = Regex("""\d(?:[ -]?\d){3,}""")
        fun sensitive(text: String) = protected.containsMatchIn(text) ||
            (credential.containsMatchIn(text) && shortNumber.containsMatchIn(text))
        /** Appends to a newline-separated list of recent identifiers, or returns null if already listed. */
        fun addRecent(seen: String, id: String, limit: Int = 200): String? {
            val ids = seen.split('\n').filter(String::isNotEmpty)
            return if (id in ids) null else (ids + id).takeLast(limit).joinToString("\n")
        }
        /** Applied to anything stored for display. */
        fun mask(text: String) = longNumber.replace(text, "••••")
    }
}
