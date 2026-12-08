package dev.nexus.hub

import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import java.io.File
class RulesTest {
    @Test fun thresholdAndGrouping() {
        assertEquals("priority",Decision("work",80).lane)
        assertEquals("grouped",Decision("work",79).lane)
        assertEquals("grouped",Decision("work",50).lane)
        assertEquals("quiet",Decision("work",49).lane)
    }
    @Test fun criticalAlwaysSurfaces() { assertEquals(100,Rules(emptyList()).decide("alarm",true).score) }
    @Test fun otpIsExcluded() {
        for(text in listOf("code 123456","One-time access","OTP for purchase","Verification code","Use 482 913 to continue","G-482-913","आपका कोड 482913 है","123456 is your sign-in number","Your PIN is 4821","Login code: 90311")) assertTrue(Rules.sensitive(text))
        for(text in listOf("Interview invitation","Payment of 5000 received","Meeting moved to 2027","Order 48213 shipped","Code review requested")) assertFalse(text,Rules.sensitive(text))
    }
    @Test fun storedTextMasksLongNumbers() {
        assertEquals("Account •••• credited",Rules.mask("Account 123456789 credited"))
        assertEquals("Card •••• used",Rules.mask("Card 4111 1111 1111 1111 used"))
        assertEquals("Room 12",Rules.mask("Room 12"))
    }
    @Test fun paymentWordingIsPriorityFinance() {
        val rules = Rules(shared())
        for(text in listOf("Payment of 7500 received","Payment received from Asha","Rs 500 debited from your account","Your salary has been credited","Ravi paid you 200","Payment failed"))
            assertEquals(text,Decision("finance",85),rules.decide(text,false))
        assertNotEquals("finance",rules.decide("She is an accredited project mentor",false).category)
    }
    private fun shared(): List<Rule> {
        val rows = JSONArray(File("../../packages/contracts/assets/rules.json").readText())
        return (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i); val terms = row.getJSONArray("terms")
            Rule(row.getString("category"),row.getInt("score"),(0 until terms.length()).map(terms::getString))
        }
    }
    @Test fun skippedPostsAreListedOnce() {
        val first = Rules.addRecent("","a")!!
        assertNull(Rules.addRecent(first,"a"))
        assertEquals("a\nb",Rules.addRecent(first,"b"))
        assertEquals("b\nc",Rules.addRecent("a\nb","c",limit=2))
    }
    @Test fun matchesIgnoreCase() {
        val rules = Rules(listOf(Rule("jobs",92,listOf("interview"))))
        assertEquals(Decision("jobs",92),rules.decide("INTERVIEW",false))
    }
}
