package dev.nexus.hub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertLevelTest {
    @Test fun levelsAndCriticalAlerts() {
        assertTrue(AlertLevel.Important.wants(80, false))
        assertFalse(AlertLevel.Important.wants(55, false))
        assertTrue(AlertLevel.Grouped.wants(55, false))
        assertFalse(AlertLevel.Grouped.wants(30, false))
        assertTrue(AlertLevel.Everything.wants(0, false))
        assertTrue(AlertLevel.Important.wants(0, true))
        assertEquals(AlertLevel.Important, AlertLevel.of(null))
        assertEquals(AlertLevel.Everything, AlertLevel.of("Everything"))
    }
}
