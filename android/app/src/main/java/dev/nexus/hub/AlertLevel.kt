package dev.nexus.hub

/** Which captured notifications NEXUS repeats as its own alert. Calls, alarms and errors always qualify. */
enum class AlertLevel(val minimum: Int, val label: String) {
    Important(80, "Important"), Grouped(50, "Important + work"), Everything(0, "Everything");
    fun wants(score: Int, critical: Boolean) = critical || score >= minimum
    companion object {
        fun of(name: String?) = values().firstOrNull { it.name == name } ?: Important
    }
}
