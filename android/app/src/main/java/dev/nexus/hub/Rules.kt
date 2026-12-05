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

class Rules(private val rules: List<Rule>, private val model: PortableModel? = null) {
    fun decide(text: String, critical: Boolean): Decision {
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
            }, model)
        }
        private val protected = Regex("""(?i)\b(otp|one[ -]?time|passcode|verification code|authentication code|security code)\b|(?<!\d)\d{4,8}(?!\d)|(?<!\d)\d{3}[ -]\d{3}(?!\d)""")
        fun sensitive(text: String) = protected.containsMatchIn(text)
    }
}
