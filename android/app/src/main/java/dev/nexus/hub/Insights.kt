package dev.nexus.hub

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Point(val time: Long, val score: Int, val source: String, val category: String)
data class Bucket(val label: String, val received: Int, val important: Int)
enum class Span(val title: String, val bucket: Long, val count: Int, val format: String) {
    Day("24 hours", 3 * 3_600_000L, 8, "ha"), Week("7 days", 86_400_000L, 7, "EEE")
}
data class Summary(val total: Int, val important: Int, val platforms: List<Pair<String, Int>>, val categories: List<Pair<String, Int>>,
    val importantCategories: List<Pair<String, Int>>, val importantPlatforms: Int, val buckets: List<Bucket>, val change: Int?) {
    val filtered: Int get() = total - important
    val filteredPercent: Int get() = if (total == 0) 0 else Math.round(100f * filtered / total)
}

/** Every figure on screen comes from stored decisions. Nothing is estimated. */
object Insights {
    fun summarize(points: List<Point>, now: Long, span: Span): Summary {
        val length = span.bucket * span.count
        val current = points.filter { it.time > now - length && it.time <= now }
        val previous = points.count { it.time > now - 2 * length && it.time <= now - length }
        val important = current.filter { it.score >= 80 }
        val format = SimpleDateFormat(span.format, Locale.US)
        val buckets = (span.count - 1 downTo 0).map { back ->
            val end = now - back * span.bucket
            val inside = current.filter { it.time > end - span.bucket && it.time <= end }
            Bucket(format.format(Date(end)).lowercase(Locale.US).replaceFirstChar { it.uppercase() }, inside.size, inside.count { it.score >= 80 })
        }
        return Summary(current.size, important.size, top(current.map { it.source }), top(current.map { it.category }),
            top(important.map { it.category }), important.map { it.source }.distinct().size, buckets,
            // No earlier data means no comparison, rather than an invented one.
            if (previous == 0) null else Math.round(100f * (current.size - previous) / previous))
    }

    /** The four largest groups, with the remainder combined. */
    fun top(values: List<String>): List<Pair<String, Int>> {
        val ordered = values.groupingBy { it }.eachCount().toList().sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
        return if (ordered.size <= 5) ordered else ordered.take(4) + ("Others" to ordered.drop(4).sumOf { it.second })
    }

    fun ago(time: Long, now: Long): String {
        val minutes = maxOf(0, now - time) / 60_000
        return when { minutes < 1 -> "just now"; minutes < 60 -> "$minutes min ago"; minutes < 1440 -> "${minutes / 60} h ago"; else -> "${minutes / 1440} d ago" }
    }
}
