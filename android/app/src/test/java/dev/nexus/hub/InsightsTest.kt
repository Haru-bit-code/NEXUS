package dev.nexus.hub

import org.junit.Assert.*
import org.junit.Test

class InsightsTest {
    private val now = 30 * 86_400_000L
    private fun point(back: Long, score: Int, source: String = "Chat") = Point(now - back, score, source, "work")
    @Test fun countsOnlyTheChosenPeriod() {
        val summary = Insights.summarize(listOf(point(0, 90), point(3_600_000, 30, "Mail"), point(2 * 86_400_000L, 90)), now, Span.Day)
        assertEquals(listOf(2, 1, 1, 50), listOf(summary.total, summary.important, summary.filtered, summary.filteredPercent))
        assertEquals(2, summary.buckets.sumOf { it.received })
        assertNull(summary.change)
    }
    @Test fun comparesOnlyWithEarlierData() {
        assertEquals(100, Insights.summarize(listOf(point(0, 30), point(1000, 30), point(86_400_000L + 10, 30)), now, Span.Day).change)
    }
    @Test fun smallGroupsCombine() {
        val top = Insights.top("abcdefg".map { it.toString() } + "a")
        assertEquals(5, top.size); assertEquals("a" to 2, top.first()); assertEquals("Others" to 3, top.last())
    }
}
