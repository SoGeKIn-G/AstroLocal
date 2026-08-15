package com.astrolocal.core.vedic

import com.astrolocal.core.model.Nakshatra
import com.astrolocal.core.model.NakshatraPosition
import kotlin.math.floor

/** Placement of a sidereal longitude within the 27 lunar mansions. */
object Nakshatras {

    /**
     * @param siderealLongitudeDegrees must already have the ayanamsa applied — passing a
     *   tropical longitude here silently yields the wrong nakshatra, which then corrupts
     *   the entire dasha timeline.
     */
    fun positionOf(siderealLongitudeDegrees: Double): NakshatraPosition {
        val normalised = ((siderealLongitudeDegrees % 360.0) + 360.0) % 360.0
        val nakshatra = Nakshatra.fromSiderealLongitude(normalised)

        val offsetIntoNakshatra = normalised - nakshatra.startDegrees
        val fractionElapsed = offsetIntoNakshatra / Nakshatra.SPAN_DEGREES
        val pada = floor(offsetIntoNakshatra / Nakshatra.PADA_SPAN_DEGREES).toInt() + 1

        return NakshatraPosition(
            nakshatra = nakshatra,
            pada = pada.coerceIn(1, 4),
            fractionElapsed = fractionElapsed.coerceIn(0.0, 1.0),
        )
    }
}
