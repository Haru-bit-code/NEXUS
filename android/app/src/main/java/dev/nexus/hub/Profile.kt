package dev.nexus.hub

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class Level { High, Normal, Low }

/** One person's priorities. Stored on this phone only and never synced. */
data class Profile(
    val categories: Map<String, Level> = emptyMap(),
    val apps: Map<String, Level> = emptyMap(),
    val important: List<String> = emptyList(),
    val quiet: List<String> = emptyList(),
    val people: Map<String, Level> = emptyMap()
) {
    /** Critical events win, then priority words, quiet words, then the sender, app and category choices. */
    fun apply(base: Decision, text: String, app: String, critical: Boolean, who: String? = null): Decision {
        if (critical) return base.copy(score = 100)
        if (mentions(important, text)) return base.copy(score = maxOf(base.score, 95))
        if (mentions(quiet, text)) return base.copy(score = minOf(base.score, 20))
        val level = people[who]?.takeIf { it != Level.Normal } ?: apps[app]?.takeIf { it != Level.Normal } ?: categories[base.category] ?: Level.Normal
        return when (level) {
            Level.High -> base.copy(score = maxOf(base.score, 85))
            Level.Low -> base.copy(score = minOf(base.score, 40))
            Level.Normal -> base
        }
    }
    fun toJson(): String = JSONObject()
        .put("categories", JSONObject(categories.mapValues { it.value.name }))
        .put("apps", JSONObject(apps.mapValues { it.value.name }))
        .put("people", JSONObject(people.mapValues { it.value.name }))
        .put("important", JSONArray(important))
        .put("quiet", JSONArray(quiet))
        .toString()
    fun save(context: Context) { context.prefs().edit().putString("profile", toJson()).apply() }

    companion object {
        private fun mentions(words: List<String>, text: String) = words.any { text.contains(it, ignoreCase = true) }
        fun words(input: String) = input.split(',', '\n').map(String::trim).filter { it.length >= 2 }.distinct().take(50)
        fun parse(raw: String?): Profile = runCatching {
            val doc = JSONObject(raw!!)
            fun levels(name: String) = doc.getJSONObject(name).let { o -> o.keys().asSequence().associateWith { Level.valueOf(o.getString(it)) } }
            fun list(name: String) = doc.getJSONArray(name).let { a -> (0 until a.length()).map(a::getString) }
            // Profiles saved before 0.3 have no sender choices.
            Profile(levels("categories"), levels("apps"), list("important"), list("quiet"), if (doc.has("people")) levels("people") else emptyMap())
        }.getOrDefault(Profile())
        fun load(context: Context) = parse(context.prefs().getString("profile", null))
    }
}
