package dev.nexus.hub

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileTest {
    private val work = Decision("work", 80)
    @Test fun differentPeopleRankTheSameAlertDifferently() {
        val eager = Profile(categories = mapOf("other" to Level.High))
        val calm = Profile(categories = mapOf("work" to Level.Low))
        assertEquals("priority", eager.apply(Decision("other", 30), "hello", "Chat", false).lane)
        assertEquals("quiet", calm.apply(work, "deadline", "Mail", false).lane)
        assertEquals(work, Profile().apply(work, "deadline", "Mail", false))
    }
    @Test fun precedence() {
        val p = Profile(categories = mapOf("work" to Level.Low), apps = mapOf("Chat" to Level.High),
            important = listOf("Asha"), quiet = listOf("promo"))
        assertEquals(85, p.apply(work, "deadline", "Chat", false).score)
        assertEquals(95, p.apply(work, "ASHA sent a promo", "Mail", false).score)
        assertEquals(20, p.apply(work, "promo", "Chat", false).score)
        assertEquals(100, p.apply(work, "promo", "Chat", true).score)
    }
    @Test fun savedChoicesRoundTripAndBadDataFallsBack() {
        val p = Profile(mapOf("jobs" to Level.High), mapOf("Chat" to Level.Low), listOf("Asha"), listOf("sale"))
        assertEquals(p, Profile.parse(p.toJson()))
        assertEquals(Profile(), Profile.parse("broken"))
        assertEquals(listOf("Asha", "team lead"), Profile.words(" Asha, team lead ,,a, Asha"))
    }
    @Test fun senderChoiceBeatsAppAndOldProfilesStillLoad() {
        val profile = Profile(apps = mapOf("Chat" to Level.Low), people = mapOf("asha" to Level.High))
        assertEquals(85, profile.apply(Decision("other", 30), "hi", "Chat", false, "asha").score)
        assertEquals(profile, Profile.parse(profile.toJson()))
        val old = Profile.parse("""{"categories":{},"apps":{"Chat":"Low"},"important":[],"quiet":[]}""")
        assertEquals(Level.Low, old.apps["Chat"])
    }
}
