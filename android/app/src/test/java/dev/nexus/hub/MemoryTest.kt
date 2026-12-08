package dev.nexus.hub

import org.junit.Assert.*
import org.junit.Test

class MemoryTest {
    @Test fun senderIdentity() {
        assertEquals("asha rao" to "Asha Rao", Memory.identity("Asha Rao (3 messages)"))
        assertEquals("number ending 3210" to "Number ending 3210", Memory.identity("+91 98765 43210"))
        assertNull(Memory.identity("  "))
    }
    @Test fun levelNeedsRepeatedEvidence() {
        assertEquals(Level.Normal, Memory.level(2, 0))
        assertEquals(Level.High, Memory.level(3, 1))
        assertEquals(Level.Normal, Memory.level(0, 4))
        assertEquals(Level.Low, Memory.level(1, 4))
        assertEquals(Level.Normal, Memory.level(0, 0))
    }
    @Test fun habitsNeverLowerProtectedAlerts() {
        assertEquals(98, Memory.adjust(Decision("security", 98), Level.Low, false, true).score)
        assertEquals(100, Memory.adjust(Decision("other", 100), Level.Low, true).score)
        assertEquals(40, Memory.adjust(Decision("jobs", 92), Level.Low, false).score)
        assertEquals(85, Memory.adjust(Decision("other", 30), Level.High, false).score)
    }
    @Test fun oneStrongAlertDoesNotCarryASender() {
        val news = Memory.people(listOf(Fact("news", "News", "News", 40, 0, 0, 39 * 30 + 98, "other", 1))).single()
        assertEquals(32, news.rank)
    }
    @Test fun sourcesMergeAndRank() {
        val people = Memory.people(listOf(
            Fact("asha", "WhatsApp", "Asha", 2, 2, 0, 60, "other", 2),
            Fact("asha", MailMemory.SOURCE, "Asha", 1, 1, 0, 30, "other", 1),
            Fact("shop", "Shop", "Shop", 50, 0, 9, 2750, "work", 3)))
        assertEquals(listOf("asha", "shop"), people.map { it.who })
        assertEquals(85, people[0].rank)
        assertEquals(2, people[0].sources.size)
        assertEquals(40, people[1].rank)
    }
    @Test fun mailBecomesFactsWithoutSubjects() {
        val now = 10 * 86400000L
        val facts = MailMemory.facts(listOf(
            Mail("\"Asha Rao\" <asha@example.test>", "Lunch", setOf("INBOX", "STARRED"), now),
            Mail("Asha Rao <asha@example.test>", "Interview invitation", setOf("INBOX"), now - 1),
            Mail("deals@example.test", "Big sale", setOf("INBOX", "UNREAD", "CATEGORY_PROMOTIONS"), now),
            Mail("Bank <no-reply@example.test>", "Your OTP", setOf("INBOX"), now),
            Mail("Junk <x@example.test>", "Win", setOf("SPAM"), now)), Rules(listOf(Rule("jobs", 92, listOf("interview")))), now)
        assertEquals(setOf("asha rao", "deals"), facts.map { it.who }.toSet())
        val asha = facts.first { it.who == "asha rao" }
        assertEquals(listOf(2, 4, 0, 122), listOf(asha.seen, asha.opened, asha.dismissed, asha.total))
        assertFalse(facts.toString().contains("Lunch"))
    }

    @Test fun mailRowsAreFoldedMaskedAndHideCodes() {
        val rows = MailMemory.rows(listOf(
            Mail("Asha <asha@example.test>", "Account 123456789 updated", setOf("INBOX", "UNREAD"), 1),
            Mail("shop@example.test", "Weekend offer", setOf("CATEGORY_PROMOTIONS"), 2),
            Mail("Bank <b@example.test>", "Your OTP is 482913", setOf("CATEGORY_UPDATES"), 3),
            Mail("x@example.test", "junk", setOf("SPAM"), 4)), Rules(emptyList()))
        assertEquals(listOf("Primary", "Promotions", "Updates"), rows.map { it.folder })
        assertFalse(rows[0].subject.contains("123456789"))
        assertTrue(rows[0].unread)
        assertFalse(rows[2].subject.contains("482913"))
    }
}
