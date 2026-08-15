package com.astrolocal.core.vedic

import com.astrolocal.core.model.Body
import com.astrolocal.core.model.DashaLevel
import com.astrolocal.core.model.Nakshatra
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class VimshottariTest {

    private val birth: Instant = Instant.parse("1990-05-15T10:30:00Z")

    @Test
    fun `the nine dasha lords sum to 120 years`() {
        val total = listOf(
            Body.KETU, Body.VENUS, Body.SUN, Body.MOON, Body.MARS,
            Body.RAHU, Body.JUPITER, Body.SATURN, Body.MERCURY,
        ).sumOf { Vimshottari.yearsFor(it) }
        assertEquals(Vimshottari.TOTAL_YEARS, total, 1e-9)
    }

    @Test
    fun `first mahadasha lord comes from the moon nakshatra`() {
        // 5 degrees sidereal is inside Ashwini, ruled by Ketu.
        val timeline = Vimshottari.timeline(moonSiderealLongitude = 5.0, birthInstant = birth)
        assertEquals(Body.KETU, timeline.first().lord)
        assertEquals(Nakshatra.ASHWINI, Nakshatras.positionOf(5.0).nakshatra)
    }

    @Test
    fun `birth falls inside the first mahadasha`() {
        val timeline = Vimshottari.timeline(moonSiderealLongitude = 5.0, birthInstant = birth)
        assertTrue(timeline.first().contains(birth)) {
            "birth instant must lie within the first generated period"
        }
    }

    @Test
    fun `mahadasha at the very start of a nakshatra runs its full length`() {
        // At exactly 0 degrees the Moon is at the start of Ashwini, so no part of Ketu's
        // 7-year period has elapsed and it should start precisely at birth.
        val timeline = Vimshottari.timeline(moonSiderealLongitude = 0.0, birthInstant = birth)
        val first = timeline.first()
        assertEquals(birth.epochSecond, first.start.epochSecond)

        val expectedDays = 7.0 * Vimshottari.SOLAR_YEAR_DAYS
        val actualDays = Duration.between(first.start, first.end).toSeconds() / 86_400.0
        assertEquals(expectedDays, actualDays, 0.01)
    }

    @Test
    fun `periods are contiguous with no gaps or overlaps`() {
        val timeline = Vimshottari.timeline(moonSiderealLongitude = 123.45, birthInstant = birth)
        timeline.zipWithNext { current, next ->
            assertEquals(current.end, next.start) { "gap between ${current.lord} and ${next.lord}" }
        }
    }

    @Test
    fun `antardashas fill their parent mahadasha exactly`() {
        val timeline = Vimshottari.timeline(moonSiderealLongitude = 200.0, birthInstant = birth)
        val maha = timeline.first()
        assertEquals(9, maha.subPeriods.size)
        assertEquals(maha.start, maha.subPeriods.first().start)
        // Allow a second of slack for integer-second rounding across nine sub-periods.
        assertTrue(Duration.between(maha.subPeriods.last().end, maha.end).abs().seconds <= 9)
    }

    @Test
    fun `antardasha sequence starts with the mahadasha lord`() {
        val timeline = Vimshottari.timeline(moonSiderealLongitude = 200.0, birthInstant = birth)
        val maha = timeline.first()
        assertEquals(maha.lord, maha.subPeriods.first().lord)
    }

    @Test
    fun `active chain reports both levels at a given moment`() {
        val timeline = Vimshottari.timeline(
            moonSiderealLongitude = 200.0,
            birthInstant = birth,
            depth = DashaLevel.ANTAR,
        )
        val chain = Vimshottari.activeAt(timeline, birth)
        assertEquals(2, chain.size)
        assertEquals(DashaLevel.MAHA, chain[0].level)
        assertEquals(DashaLevel.ANTAR, chain[1].level)
    }

    @Test
    fun `nakshatra pada is reported in the 1 to 4 range`() {
        val atStart = Nakshatras.positionOf(0.0)
        assertEquals(1, atStart.pada)
        // 10 degrees is three quarters of the way through Ashwini (span 13 deg 20 min).
        assertEquals(4, Nakshatras.positionOf(10.5).pada)
    }
}
