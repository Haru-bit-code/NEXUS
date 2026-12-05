package dev.nexus.hub

import org.json.JSONObject
import kotlin.math.exp

/** Portable log probabilities produced by the Python training tool. All inference stays on-device. */
class PortableModel(
    private val priors: Map<String, Double>,
    private val weights: Map<String, Map<String, Double>>,
    private val minimumTerms: Int,
    private val confidence: Double
) {
    fun predict(text: String): String {
        val terms = tokens.findAll(text.lowercase(java.util.Locale.ROOT))
            .map { it.value }.filter { it in weights }.toSortedSet()
        if (terms.size < minimumTerms) return "other"
        val scores = priors.toMutableMap()
        for (term in terms) {
            for ((label, weight) in weights.getValue(term)) {
                scores[label] = scores.getValue(label) + weight
            }
        }
        val best = scores.maxBy { it.value }
        val probability = 1.0 / scores.values.sumOf { exp(it - best.value) }
        return if (probability >= confidence) best.key else "other"
    }

    companion object {
        private val tokens = Regex("[a-z]+")
        private fun values(obj: JSONObject) = obj.keys().asSequence().associateWith(obj::getDouble)
        fun parse(raw: String): PortableModel {
            val doc = JSONObject(raw)
            require(doc.getInt("version") == 1)
            val terms = doc.getJSONObject("weights")
            return PortableModel(values(doc.getJSONObject("priors")),
                terms.keys().asSequence().associateWith { values(terms.getJSONObject(it)) },
                doc.getInt("minimumTerms"), doc.getDouble("confidence"))
        }
    }
}
