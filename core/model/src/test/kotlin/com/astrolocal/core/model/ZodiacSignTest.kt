package com.astrolocal.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ZodiacSignTest {

    @Test
    fun `longitude maps to the expected sign`() {
        assertEquals(ZodiacSign.ARIES, ZodiacSign.fromLongitude(0.0))
        assertEquals(ZodiacSign.ARIES, ZodiacSign.fromLongitude(29.99))
        assertEquals(ZodiacSign.TAURUS, ZodiacSign.fromLongitude(30.0))
        assertEquals(ZodiacSign.PISCES, ZodiacSign.fromLongitude(359.99))
    }

    @Test
    fun `longitudes outside 0-360 are normalised`() {
        assertEquals(ZodiacSign.ARIES, ZodiacSign.fromLongitude(360.0))
        assertEquals(ZodiacSign.PISCES, ZodiacSign.fromLongitude(-1.0))
        assertEquals(ZodiacSign.TAURUS, ZodiacSign.fromLongitude(750.0))
    }

    @Test
    fun `nakshatra boundaries fall on 13 degrees 20 minutes`() {
        assertEquals(Nakshatra.ASHWINI, Nakshatra.fromSiderealLongitude(0.0))
        assertEquals(Nakshatra.ASHWINI, Nakshatra.fromSiderealLongitude(13.32))
        assertEquals(Nakshatra.BHARANI, Nakshatra.fromSiderealLongitude(13.34))
        assertEquals(Nakshatra.REVATI, Nakshatra.fromSiderealLongitude(359.99))
    }

    @Test
    fun `whole sign houses assign longitudes to the right house`() {
        // Ascendant at 15 Leo, whole-sign: 1st house starts at 0 Leo (120 degrees).
        val cusps = HouseCusps(
            system = HouseSystem.WHOLE_SIGN,
            cuspLongitudes = (0 until 12).map { (120.0 + it * 30.0) % 360.0 },
            ascendantDegrees = 135.0,
            midheavenDegrees = 45.0,
        )
        assertEquals(1, cusps.houseOf(125.0))
        assertEquals(2, cusps.houseOf(155.0))
        assertEquals(12, cusps.houseOf(115.0))
        // Wraps past 0 Aries correctly.
        assertEquals(9, cusps.houseOf(10.0))
    }
}
