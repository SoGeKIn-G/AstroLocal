package com.astrolocal.core.western

import com.astrolocal.core.model.AspectType
import com.astrolocal.core.model.Body
import com.astrolocal.core.model.BodyPosition
import com.astrolocal.core.model.EclipticPosition
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AspectsTest {

    private fun at(body: Body, longitude: Double, speed: Double = 1.0) = BodyPosition(
        body = body,
        position = EclipticPosition(longitudeDegrees = longitude, longitudeSpeedDegPerDay = speed),
    )

    @Test
    fun `separation takes the shortest arc across zero degrees`() {
        assertEquals(0.0, Aspects.separation(10.0, 10.0), 1e-9)
        assertEquals(90.0, Aspects.separation(10.0, 100.0), 1e-9)
        assertEquals(180.0, Aspects.separation(0.0, 180.0), 1e-9)
        // 350 -> 10 is 20 degrees the short way, not 340.
        assertEquals(20.0, Aspects.separation(350.0, 10.0), 1e-9)
    }

    @Test
    fun `exact aspects are detected with zero orb`() {
        val trine = Aspects.between(at(Body.SUN, 0.0), at(Body.MOON, 120.0))
        assertNotNull(trine)
        assertEquals(AspectType.TRINE, trine!!.type)
        assertEquals(0.0, trine.orbDegrees, 1e-9)
        assertEquals(1.0, trine.strength, 1e-9)
    }

    @Test
    fun `aspects outside orb are not reported`() {
        // Sextile has a 4 degree default orb; 66 degrees is 6 degrees off exact.
        assertNull(Aspects.between(at(Body.SUN, 0.0), at(Body.MOON, 66.0)))
    }

    @Test
    fun `aspect is detected across the zero aries wrap`() {
        val square = Aspects.between(at(Body.SUN, 350.0), at(Body.MARS, 80.0))
        assertNotNull(square)
        assertEquals(AspectType.SQUARE, square!!.type)
    }

    @Test
    fun `faster body closing on slower one is applying`() {
        // Moon at 115 moving 13 deg per day toward a trine with the Sun at 0.
        val aspect = Aspects.between(at(Body.MOON, 115.0, speed = 13.0), at(Body.SUN, 0.0, speed = 1.0))
        assertNotNull(aspect)
        assertTrue(aspect!!.isApplying)
    }

    @Test
    fun `body moving past exactness is separating`() {
        val aspect = Aspects.between(at(Body.MOON, 125.0, speed = 13.0), at(Body.SUN, 0.0, speed = 1.0))
        assertNotNull(aspect)
        assertFalse(aspect!!.isApplying)
    }

    @Test
    fun `strength falls off toward the edge of the orb`() {
        val tight = Aspects.between(at(Body.SUN, 0.0), at(Body.MOON, 121.0))!!
        val wide = Aspects.between(at(Body.SUN, 0.0), at(Body.MOON, 127.0))!!
        assertTrue(tight.strength > wide.strength)
    }
}
