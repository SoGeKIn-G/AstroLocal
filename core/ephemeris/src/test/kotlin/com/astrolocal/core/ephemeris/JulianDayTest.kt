package com.astrolocal.core.ephemeris

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

class JulianDayTest {

    @Test
    fun `unix epoch maps to the known julian day`() {
        assertEquals(2440587.5, JulianDay.fromInstant(Instant.EPOCH), 1e-9)
    }

    @Test
    fun `J2000 epoch maps to the known julian day`() {
        // 2000-01-01T12:00:00Z is JD 2451545.0 by definition.
        val j2000 = Instant.parse("2000-01-01T12:00:00Z")
        assertEquals(2451545.0, JulianDay.fromInstant(j2000), 1e-9)
    }

    @Test
    fun `conversion round trips`() {
        val instant = Instant.parse("1987-06-15T04:32:10Z")
        val roundTripped = JulianDay.toInstant(JulianDay.fromInstant(instant))
        assertEquals(instant.toEpochMilli(), roundTripped.toEpochMilli())
    }

    @Test
    fun `delta T is within a sane band for the modern era`() {
        // Observed Delta T in 2000 was ~63.8s; the polynomial should land close to it.
        assertEquals(63.86, JulianDay.deltaTSeconds(2000.0), 0.5)
        // And it should stay positive and bounded across the app's supported range.
        assertTrue(JulianDay.deltaTSeconds(1950.0) in 20.0..40.0)
        assertTrue(JulianDay.deltaTSeconds(2025.0) in 60.0..90.0)
    }
}
