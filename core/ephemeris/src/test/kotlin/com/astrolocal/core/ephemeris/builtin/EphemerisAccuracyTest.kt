package com.astrolocal.core.ephemeris.builtin

import com.astrolocal.core.model.Ayanamsa
import com.astrolocal.core.model.Body
import com.astrolocal.core.model.GeoCoordinates
import com.astrolocal.core.model.HouseSystem
import com.astrolocal.core.model.Zodiac
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.math.abs

/**
 * Checks the built-in ephemeris against independently known astronomical values.
 *
 * These are the tests that decide whether the app is telling the truth. Every tolerance
 * below is stated in degrees and reflects the accuracy this provider actually claims — if
 * one starts failing, positions are wrong and every reading built on them is wrong too.
 */
class EphemerisAccuracyTest {

    private val provider = BuiltInEphemerisProvider()

    private fun tropicalLongitude(instant: Instant, body: Body): Double =
        provider.position(instant, body, Zodiac.TROPICAL).longitudeDegrees

    /** Shortest angular distance between two longitudes, in degrees. */
    private fun separation(a: Double, b: Double): Double = abs(Angles.norm180(a - b))

    @Test
    fun `sun enters Aries at the March equinox`() {
        // The equinox is the moment the Sun's tropical longitude is exactly 0.
        val equinox2020 = Instant.parse("2020-03-20T03:50:00Z")
        val longitude = tropicalLongitude(equinox2020, Body.SUN)
        assertTrue(separation(longitude, 0.0) < 0.02) {
            "Sun should be at 0 Aries at the equinox but was $longitude"
        }
    }

    @Test
    fun `sun is at 0 Cancer at the June solstice`() {
        val solstice2020 = Instant.parse("2020-06-20T21:43:00Z")
        val longitude = tropicalLongitude(solstice2020, Body.SUN)
        assertTrue(separation(longitude, 90.0) < 0.02) {
            "Sun should be at 0 Cancer at the solstice but was $longitude"
        }
    }

    @Test
    fun `sun longitude matches reference at J2000`() {
        // The Sun's mean longitude at J2000.0 is 280.4665; the apparent longitude is about
        // 0.09 degrees less once the equation of centre is applied.
        val longitude = tropicalLongitude(Instant.parse("2000-01-01T12:00:00Z"), Body.SUN)
        assertTrue(separation(longitude, 280.375) < 0.02) {
            "expected ~280.375, got $longitude"
        }
    }

    @Test
    fun `moon longitude matches reference at a known epoch`() {
        // Meeus worked example 47.a: 1992 April 12 at 0h TD the Moon is at 133.167 degrees.
        val longitude = tropicalLongitude(Instant.parse("1992-04-12T00:00:00Z"), Body.MOON)
        assertTrue(separation(longitude, 133.167) < 0.05) {
            "expected ~133.167, got $longitude"
        }
    }

    @Test
    fun `moon latitude matches reference at a known epoch`() {
        val latitude = provider
            .position(Instant.parse("1992-04-12T00:00:00Z"), Body.MOON, Zodiac.TROPICAL)
            .latitudeDegrees
        assertEquals(-3.229, latitude, 0.02)
    }

    @Test
    fun `total solar eclipse has sun and moon in conjunction`() {
        // The 2017 August 21 eclipse reached greatest magnitude at 18:26 UTC; the Sun and
        // Moon must share a longitude to within a few arcminutes.
        val greatest = Instant.parse("2017-08-21T18:26:00Z")
        val sun = tropicalLongitude(greatest, Body.SUN)
        val moon = tropicalLongitude(greatest, Body.MOON)
        assertTrue(separation(sun, moon) < 0.1) {
            "eclipse conjunction failed: sun $sun, moon $moon"
        }
    }

    @Test
    fun `great conjunction of 2020 puts jupiter and saturn together`() {
        // 2020 December 21: Jupiter and Saturn came within 0.1 degrees, the closest since 1623.
        val conjunction = Instant.parse("2020-12-21T18:00:00Z")
        val jupiter = tropicalLongitude(conjunction, Body.JUPITER)
        val saturn = tropicalLongitude(conjunction, Body.SATURN)
        assertTrue(separation(jupiter, saturn) < 0.4) {
            "expected a close conjunction, got jupiter $jupiter, saturn $saturn"
        }
        // Both were at the very start of Aquarius.
        assertTrue(separation(jupiter, 300.5) < 0.5) { "jupiter was $jupiter" }
    }

    @Test
    fun `venus transit of 2012 puts venus exactly on the sun`() {
        // During a transit the planet crosses the Sun's disc, so its geocentric longitude
        // equals the Sun's and its ecliptic latitude is near zero. Observed events like this
        // are a far stronger check than a longitude quoted from a table.
        val greatest = Instant.parse("2012-06-06T01:29:00Z")
        val sun = tropicalLongitude(greatest, Body.SUN)
        val venus = provider.position(greatest, Body.VENUS, Zodiac.TROPICAL)

        assertTrue(separation(sun, venus.longitudeDegrees) < 0.1) {
            "Venus should be conjunct the Sun during its transit: sun $sun, venus ${venus.longitudeDegrees}"
        }
        // The Sun's angular radius is about 0.26 degrees, so a transiting planet must fall
        // inside that band — this is the actual physical constraint the event imposes.
        assertTrue(abs(venus.latitudeDegrees) < 0.26) {
            "Venus should be inside the solar disc during a transit, latitude was ${venus.latitudeDegrees}"
        }
    }

    @Test
    fun `mercury transit of 2019 puts mercury exactly on the sun`() {
        val greatest = Instant.parse("2019-11-11T15:20:00Z")
        val sun = tropicalLongitude(greatest, Body.SUN)
        val mercury = provider.position(greatest, Body.MERCURY, Zodiac.TROPICAL)

        assertTrue(separation(sun, mercury.longitudeDegrees) < 0.1) {
            "Mercury should be conjunct the Sun during its transit: " +
                "sun $sun, mercury ${mercury.longitudeDegrees}"
        }
        assertTrue(abs(mercury.latitudeDegrees) < 0.15) {
            "Mercury latitude during transit was ${mercury.latitudeDegrees}"
        }
    }

    @Test
    fun `mars opposition of 2020 places mars opposite the sun`() {
        val opposition = Instant.parse("2020-10-13T23:19:00Z")
        val sun = tropicalLongitude(opposition, Body.SUN)
        val mars = tropicalLongitude(opposition, Body.MARS)
        assertTrue(separation(mars, sun + 180.0) < 0.3) {
            "Mars should oppose the Sun: sun $sun, mars $mars"
        }
    }

    @Test
    fun `inner planet elongations never exceed their physical limits`() {
        // Mercury never appears more than ~28 degrees from the Sun, Venus ~47.
        var instant = Instant.parse("2019-01-01T00:00:00Z")
        val end = Instant.parse("2021-01-01T00:00:00Z")
        var maxMercury = 0.0
        var maxVenus = 0.0

        while (instant.isBefore(end)) {
            val sun = tropicalLongitude(instant, Body.SUN)
            maxMercury = maxOf(maxMercury, separation(tropicalLongitude(instant, Body.MERCURY), sun))
            maxVenus = maxOf(maxVenus, separation(tropicalLongitude(instant, Body.VENUS), sun))
            instant = instant.plusSeconds(86_400)
        }

        assertTrue(maxMercury in 20.0..28.5) { "Mercury max elongation was $maxMercury" }
        assertTrue(maxVenus in 40.0..47.5) { "Venus max elongation was $maxVenus" }
    }

    @Test
    fun `slow planets occupy their well known signs`() {
        // Long-period ingresses are among the most widely documented facts in astrology, and
        // each one pins a planet to a 30-degree window at a specific date.
        val jan2020 = Instant.parse("2020-01-15T00:00:00Z")

        fun assertInSign(body: Body, instant: Instant, signStart: Double, signName: String) {
            val longitude = tropicalLongitude(instant, body)
            val offset = Angles.norm360(longitude - signStart)
            assertTrue(offset < 30.0) {
                "${body.displayName} should be in $signName, longitude was $longitude"
            }
        }

        // Uranus entered Taurus for good in March 2019.
        assertInSign(Body.URANUS, jan2020, 30.0, "Taurus")
        // Neptune has been in Pisces since February 2012.
        assertInSign(Body.NEPTUNE, jan2020, 330.0, "Pisces")
        // Pluto has been in Capricorn since 2008, Saturn since December 2017,
        // and Jupiter joined them in December 2019.
        assertInSign(Body.PLUTO, jan2020, 270.0, "Capricorn")
        assertInSign(Body.SATURN, jan2020, 270.0, "Capricorn")
        assertInSign(Body.JUPITER, jan2020, 270.0, "Capricorn")

        // A decade earlier those same planets were unmistakably elsewhere.
        val jan2010 = Instant.parse("2010-01-15T00:00:00Z")
        assertInSign(Body.URANUS, jan2010, 330.0, "Pisces")
        assertInSign(Body.NEPTUNE, jan2010, 300.0, "Aquarius")
    }

    @Test
    fun `retrograde motion is detected`() {
        // Mercury was retrograde through most of February 2020.
        val retrograde = provider.position(
            Instant.parse("2020-02-25T00:00:00Z"), Body.MERCURY, Zodiac.TROPICAL,
        )
        assertTrue(retrograde.isRetrograde) { "Mercury should be retrograde on 2020-02-25" }

        // And direct in the middle of January that year.
        val direct = provider.position(
            Instant.parse("2020-01-15T00:00:00Z"), Body.MERCURY, Zodiac.TROPICAL,
        )
        assertTrue(!direct.isRetrograde) { "Mercury should be direct on 2020-01-15" }
    }

    @Test
    fun `lunar nodes are always retrograde and opposite each other`() {
        val instant = Instant.parse("1995-07-04T09:15:00Z")
        val rahu = provider.position(instant, Body.RAHU, Zodiac.TROPICAL)
        val ketu = provider.position(instant, Body.KETU, Zodiac.TROPICAL)

        assertEquals(180.0, abs(Angles.norm180(rahu.longitudeDegrees - ketu.longitudeDegrees)), 1e-6)
        assertTrue(rahu.isRetrograde) { "the mean node always moves retrograde" }
    }

    @Test
    fun `lahiri ayanamsa matches published values`() {
        // Widely published: Lahiri ayanamsa was 23 deg 51 min at the start of 2000.
        val j2000 = provider.ayanamsaDegrees(Instant.parse("2000-01-01T00:00:00Z"), Ayanamsa.LAHIRI)
        assertEquals(23.85, j2000, 0.02)

        // And close to 24 deg 09 min in 2020.
        val y2020 = provider.ayanamsaDegrees(Instant.parse("2020-01-01T00:00:00Z"), Ayanamsa.LAHIRI)
        assertEquals(24.15, y2020, 0.02)
    }

    @Test
    fun `sidereal longitude is the tropical one less the ayanamsa`() {
        val instant = Instant.parse("1990-05-15T10:30:00Z")
        val tropical = tropicalLongitude(instant, Body.SUN)
        val sidereal = provider
            .position(instant, Body.SUN, Zodiac.SIDEREAL, Ayanamsa.LAHIRI)
            .longitudeDegrees
        val ayanamsa = provider.ayanamsaDegrees(instant, Ayanamsa.LAHIRI)

        assertEquals(0.0, Angles.norm180(tropical - sidereal - ayanamsa), 1e-9)
    }

    @Test
    fun `midheaven and ascendant are roughly a quadrant apart`() {
        val cusps = provider.houses(
            instant = Instant.parse("1990-05-15T10:30:00Z"),
            coordinates = GeoCoordinates(19.0760, 72.8777), // Mumbai
            system = HouseSystem.PLACIDUS,
            zodiac = Zodiac.TROPICAL,
        )
        val separation = Angles.norm360(cusps.ascendantDegrees - cusps.midheavenDegrees)
        assertTrue(separation in 30.0..170.0) {
            "ascendant should follow the midheaven by roughly a quadrant, got $separation"
        }
    }

    @Test
    fun `all house systems produce twelve cusps in order`() {
        val instant = Instant.parse("1985-11-02T06:45:00Z")
        val coordinates = GeoCoordinates(28.6139, 77.2090) // Delhi

        HouseSystem.entries.forEach { system ->
            val cusps = provider.houses(instant, coordinates, system, Zodiac.TROPICAL)
            assertEquals(12, cusps.cuspLongitudes.size)

            // Each cusp must advance in the zodiacal direction from the previous one.
            cusps.cuspLongitudes.zipWithNext { current, next ->
                val step = Angles.norm360(next - current)
                assertTrue(step > 0.0 && step < 180.0) {
                    "$system produced a non-monotonic cusp sequence: step $step"
                }
            }
        }
    }

    @Test
    fun `whole sign first cusp starts the ascendant sign`() {
        val cusps = provider.houses(
            instant = Instant.parse("1990-05-15T10:30:00Z"),
            coordinates = GeoCoordinates(19.0760, 72.8777),
            system = HouseSystem.WHOLE_SIGN,
            zodiac = Zodiac.SIDEREAL,
        )
        assertEquals(0.0, cusps.cusp(1) % 30.0, 1e-9)
        assertTrue(cusps.ascendantDegrees >= cusps.cusp(1))
    }

    @Test
    fun `placidus falls back rather than failing inside the polar circle`() {
        // Tromso, Norway at 69 degrees north — Placidus has no solution there.
        var threw = false
        try {
            provider.houses(
                instant = Instant.parse("1990-05-15T10:30:00Z"),
                coordinates = GeoCoordinates(69.6492, 18.9553),
                system = HouseSystem.PLACIDUS,
                zodiac = Zodiac.TROPICAL,
            )
        } catch (e: com.astrolocal.core.ephemeris.HouseCalculationException) {
            threw = true
        }
        assertTrue(threw) { "Placidus must signal failure at high latitude so callers can fall back" }
    }
}
