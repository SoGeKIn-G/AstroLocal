package com.astrolocal.core.llm

import com.astrolocal.core.model.AstroSignal
import com.astrolocal.core.model.LifeDomain
import com.astrolocal.core.model.PredictionKind
import com.astrolocal.core.model.ReadingRequest
import com.astrolocal.core.model.TimeWindow
import com.astrolocal.core.model.Zodiac
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class PromptBuilderTest {

    private val window = TimeWindow(
        start = Instant.parse("2026-03-01T00:00:00Z"),
        end = Instant.parse("2026-03-31T00:00:00Z"),
    )

    private fun signal(code: String, description: String, weight: Double) = AstroSignal(
        code = code,
        description = description,
        weight = weight,
    )

    private fun request(signals: List<AstroSignal>) = ReadingRequest(
        kind = PredictionKind.MONTHLY,
        zodiac = Zodiac.TROPICAL,
        domain = LifeDomain.CAREER,
        window = window,
        signals = signals,
    )

    @Test
    fun `prompt contains every supplied signal description`() {
        val prompt = PromptBuilder().build(
            request(
                listOf(
                    signal("a", "Saturn squares natal Sun", 0.9),
                    signal("b", "Jupiter trines natal Venus", 0.7),
                ),
            ),
        )
        assertTrue(prompt.contains("Saturn squares natal Sun"))
        assertTrue(prompt.contains("Jupiter trines natal Venus"))
    }

    @Test
    fun `prompt is capped so small models stay coherent`() {
        val many = (1..20).map { signal("s$it", "Signal number $it", 0.5) }
        val prompt = PromptBuilder(maxSignals = 3).build(request(many))

        val included = (1..20).count { prompt.contains("Signal number $it") }
        assertEquals(3, included)
    }

    @Test
    fun `highest weighted signals survive the cap`() {
        val signals = listOf(
            signal("low", "Weak influence", 0.1),
            signal("high", "Strong influence", 0.9),
        )
        val prompt = PromptBuilder(maxSignals = 1).build(request(signals))

        assertTrue(prompt.contains("Strong influence"))
        assertFalse(prompt.contains("Weak influence"))
    }

    @Test
    fun `prompt forbids inventing placements`() {
        val prompt = PromptBuilder().build(request(listOf(signal("a", "Something", 0.5))))
        assertTrue(
            "grounding instruction must be present or the model will hallucinate placements",
            prompt.contains("Never mention a planet, sign,"),
        )
    }

    @Test
    fun `retrieved rules are included when supplied`() {
        val prompt = PromptBuilder().build(
            request(listOf(signal("a", "Saturn squares natal Sun", 0.9))),
            retrievedRules = listOf("Saturn to the Sun marks a period of tested responsibility."),
        )
        assertTrue(prompt.contains("tested responsibility"))
    }
}
