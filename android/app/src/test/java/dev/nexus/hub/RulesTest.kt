package dev.nexus.hub

import org.junit.Assert.*
import org.junit.Test
class RulesTest {
    @Test fun thresholdAndGrouping() {
        assertEquals("priority",Decision("work",80).lane)
        assertEquals("grouped",Decision("work",79).lane)
        assertEquals("grouped",Decision("work",50).lane)
        assertEquals("quiet",Decision("work",49).lane)
    }
    @Test fun criticalAlwaysSurfaces() { assertEquals(100,Rules(emptyList()).decide("alarm",true).score) }
    @Test fun otpIsExcluded() {
        for(text in listOf("code 123456","One-time access","OTP for purchase","Verification code","Use 482 913 to continue","G-482-913")) assertTrue(Rules.sensitive(text))
        assertFalse(Rules.sensitive("Interview invitation"))
    }
    @Test fun matchesIgnoreCase() {
        val rules = Rules(listOf(Rule("jobs",92,listOf("interview"))))
        assertEquals(Decision("jobs",92),rules.decide("INTERVIEW",false))
    }
}
