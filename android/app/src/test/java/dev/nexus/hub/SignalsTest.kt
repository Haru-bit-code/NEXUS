package dev.nexus.hub

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class SignalsTest {
    private val assets = "../../packages/contracts/assets/"
    private fun rules(): Rules {
        val rows = JSONArray(File(assets + "rules.json").readText())
        return Rules((0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i); val terms = row.getJSONArray("terms")
            Rule(row.getString("category"), row.getInt("score"), (0 until terms.length()).map(terms::getString))
        }, PortableModel.parse(File(assets + "classifier-v1.json").readText()), Signals.parse(File(assets + "signals.json").readText()))
    }
    @Test fun advertsAreHeldDown() {
        for (text in listOf("You won a transaction bonus", "Buy our interview course at half price", "Watch our new crime drama about a fraud",
            "Instant loan, no transaction fee, apply today", "URGENT: flash sale"))
            assertTrue(text, rules().decide(text, false).score <= 40)
    }
    @Test fun urgentWordingReachesPriority() {
        for (text in listOf("Call me now, it is urgent", "I am at the hospital with dad", "Out for delivery today", "Red alert: flooding expected"))
            assertEquals(text, "priority", rules().decide(text, false).lane)
    }
    @Test fun transactionsSurviveAdvertWording() {
        assertEquals(85, rules().decide("Rs 500 debited, cashback to follow", false).score)
        assertEquals(98, rules().decide("Security alert: you won't recognise this device", false).score)
        assertEquals(100, rules().decide("flash sale", true).score)
        assertEquals(30, rules().decide("The wholesale order is ready", false).score)
    }
    /** Wording written before the lists. It is reported, not tuned to. */
    @Test fun reportUnseenWording() {
        val rows = JSONArray(javaClass.classLoader!!.getResource("holdout.json")!!.readText())
        val rules = rules()
        val results = (0 until rows.length()).map { rows.getJSONObject(it) }
        for (truth in listOf("spam", "important", "normal")) {
            val group = results.filter { it.getString("truth") == truth }
            println("HOLDOUT $truth: ${group.count { rules.decide(it.getString("text"), false).score >= 80 }} of ${group.size} priority")
            group.filter { (rules.decide(it.getString("text"), false).score >= 80) != (truth == "important") }
                .forEach { println("HOLDOUT   wrong: " + it.getString("text")) }
        }
    }
}
