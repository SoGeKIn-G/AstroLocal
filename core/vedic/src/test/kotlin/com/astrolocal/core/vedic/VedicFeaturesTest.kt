package com.astrolocal.core.vedic

import com.astrolocal.core.ephemeris.ChartCalculator
import com.astrolocal.core.ephemeris.builtin.BuiltInEphemerisProvider
import com.astrolocal.core.model.BirthData
import com.astrolocal.core.model.Body
import com.astrolocal.core.model.ChartSettings
import com.astrolocal.core.model.GeoCoordinates
import com.astrolocal.core.model.Nakshatra
import com.astrolocal.core.model.ZodiacSign
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDateTime
import java.time.ZoneId

class VedicFeaturesTest {

    private val calculator = ChartCalculator(BuiltInEphemerisProvider())

    private val chart = calculator.calculate(
        BirthData(
            localDateTime = LocalDateTime.of(1990, 5, 15, 16, 0),
            zoneId = ZoneId.of("Asia/Kolkata"),
            coordinates = GeoCoordinates(19.0760, 72.8777),
            placeName = "Mumbai",
        ),
        ChartSettings.VEDIC,
    )

    @Test
    fun `a real vedic chart computes end to end`() {
        assertEquals(9, chart.positions.size)
        assertNotNull(chart.houses)
        assertNotNull(chart.ayanamsaDegrees)
        assertTrue(chart.ayanamsaDegrees!! in 23.0..25.0) {
            "Lahiri ayanamsa in 1990 should be about 23.7 degrees, got ${chart.ayanamsaDegrees}"
        }
    }

    @Test
    fun `every graha lands in a house`() {
        chart.positions.forEach { position ->
            assertNotNull(position.house) { "${position.body} has no house" }
            assertTrue(position.house!! in 1..12)
        }
    }

    @Test
    fun `dignity identifies exaltation and debilitation correctly`() {
        // Sun is exalted in Aries and debilitated in Libra, by definition.
        assertEquals(DignityState.EXALTED, Dignity.of(Body.SUN, 10.0))
        assertEquals(DignityState.DEBILITATED, Dignity.of(Body.SUN, 190.0))
        // Jupiter exalted in Cancer, debilitated in Capricorn.
        assertEquals(DignityState.EXALTED, Dignity.of(Body.JUPITER, 95.0))
        assertEquals(DignityState.DEBILITATED, Dignity.of(Body.JUPITER, 275.0))
        // Saturn in Aquarius within the moolatrikona range.
        assertEquals(DignityState.MOOLATRIKONA, Dignity.of(Body.SATURN, 305.0))
    }

    @Test
    fun `navamsa maps the element start correctly`() {
        // The first navamsa of Aries is Aries; the last is Sagittarius.
        assertEquals(ZodiacSign.ARIES, DivisionalCharts.signIn(0.5, Varga.D9))
        assertEquals(ZodiacSign.SAGITTARIUS, DivisionalCharts.signIn(29.5, Varga.D9))
        // Taurus is an earth sign, so its navamsas begin at Capricorn.
        assertEquals(ZodiacSign.CAPRICORN, DivisionalCharts.signIn(30.5, Varga.D9))
    }

    @Test
    fun `divisional charts cover every graha`() {
        val navamsa = DivisionalCharts.compute(chart, Varga.D9)
        assertEquals(chart.positions.size, navamsa.positions.size)
        assertNotNull(navamsa.ascendantSign)
    }

    @Test
    fun `panchang derives all five limbs`() {
        val panchang = PanchangCalculator.compute(
            sunSiderealLongitude = 30.0,
            moonSiderealLongitude = 42.0,
            dayOfWeek = java.time.DayOfWeek.TUESDAY,
        )
        // Moon is 12 degrees ahead of the Sun, which is exactly one tithi.
        assertEquals(Tithi.DWITIYA, panchang.tithi)
        assertEquals(Paksha.SHUKLA, panchang.paksha)
        assertEquals(Nakshatra.fromSiderealLongitude(42.0), panchang.nakshatra)
    }

    @Test
    fun `full moon is krishna paksha boundary`() {
        // 180 degrees of elongation is the full moon, the start of the waning fortnight.
        val panchang = PanchangCalculator.compute(0.0, 180.0, java.time.DayOfWeek.MONDAY)
        assertEquals(Paksha.KRISHNA, panchang.paksha)
        assertEquals(1.0, PanchangCalculator.moonIllumination(180.0), 1e-9)
        assertEquals(0.0, PanchangCalculator.moonIllumination(0.0), 1e-9)
    }

    @Test
    fun `ashtakoot scores out of thirty six`() {
        val result = Ashtakoot.match(
            groomMoonLongitude = 45.0,
            brideMoonLongitude = 200.0,
        )
        assertEquals(8, result.koots.size)
        assertEquals(36.0, result.koots.sumOf { it.maximum }, 1e-9)
        assertTrue(result.totalEarned in 0.0..36.0)
        assertTrue(result.verdict.isNotBlank())
    }

    @Test
    fun `identical charts share nadi and lose those eight points`() {
        val result = Ashtakoot.match(100.0, 100.0)
        val nadi = result.koots.first { it.name == "Nadi" }
        assertEquals(0.0, nadi.earned)
        // Same nakshatra also means the same yoni, which scores full marks.
        assertEquals(4.0, result.koots.first { it.name == "Yoni" }.earned)
    }

    @Test
    fun `bhakoot penalises the six eight axis`() {
        // Aries and Virgo are 6 and 8 apart, the classical objection.
        val result = Ashtakoot.match(groomMoonLongitude = 5.0, brideMoonLongitude = 155.0)
        assertEquals(0.0, result.koots.first { it.name == "Bhakoot" }.earned)
    }

    @Test
    fun `sade sati detects all three phases`() {
        // Moon in Aries: Saturn in Pisces, Aries and Taurus are the three phases.
        assertEquals(
            SadeSatiStatus.Phase.RISING,
            Doshas.sadeSati(ZodiacSign.ARIES, ZodiacSign.PISCES).phase,
        )
        assertEquals(
            SadeSatiStatus.Phase.PEAK,
            Doshas.sadeSati(ZodiacSign.ARIES, ZodiacSign.ARIES).phase,
        )
        assertEquals(
            SadeSatiStatus.Phase.SETTING,
            Doshas.sadeSati(ZodiacSign.ARIES, ZodiacSign.TAURUS).phase,
        )
        // And reports inactive everywhere else.
        assertTrue(!Doshas.sadeSati(ZodiacSign.ARIES, ZodiacSign.LEO).active)
    }

    @Test
    fun `full analysis produces usable output`() {
        val analysis = KundliAnalyzer.analyze(chart)

        assertEquals(9, analysis.grahas.size)
        assertNotNull(analysis.birthNakshatra)
        assertNotNull(analysis.ascendantSign)
        assertTrue(analysis.divisionals.containsKey(Varga.D9))
        assertTrue(analysis.dashaTimeline.isNotEmpty())
        assertTrue(analysis.currentDasha.isNotEmpty()) {
            "a chart from 1990 should have a running dasha today"
        }
        assertEquals(3, analysis.doshas.size)
    }

    @Test
    fun `signals are generated and ranked for the narrator`() {
        val signals = VedicSignals.fromAnalysis(KundliAnalyzer.analyze(chart))

        assertTrue(signals.isNotEmpty())
        assertTrue(signals.all { it.weight in 0.0..1.0 })
        // The running mahadasha must outrank everything else.
        assertTrue(signals.maxByOrNull { it.weight }!!.code.startsWith("dasha.maha"))
    }
}
