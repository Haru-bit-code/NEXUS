package dev.nexus.hub

import org.junit.Assert.assertEquals
import org.junit.Test
import org.json.JSONObject

class PortableModelTest {
    @Test fun exportedPythonWeightsRunOffline() {
        val resource = checkNotNull(javaClass.classLoader?.getResourceAsStream("classifier-v1.json"))
        val model = PortableModel.parse(resource.bufferedReader().use { it.readText() })
        val classifier = Rules(listOf(Rule("jobs", 92, listOf("interview"))), model)
        assertEquals(Decision("jobs", 55), classifier.decide("candidate portfolio screening", false))
        assertEquals(Decision("ai-tech", 55), classifier.decide("transformer quantization benchmark", false))
        assertEquals(Decision("other", 30), classifier.decide("portfolio", false))
        assertEquals(Decision("jobs", 92), classifier.decide("interview candidate portfolio", false))
        assertEquals(100, classifier.decide("unknown alarm", true).score)
    }
}
