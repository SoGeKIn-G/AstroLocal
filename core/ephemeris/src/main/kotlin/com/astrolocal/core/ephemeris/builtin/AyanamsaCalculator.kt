package com.astrolocal.core.ephemeris.builtin

import com.astrolocal.core.model.Ayanamsa

/**
 * The tropical-to-sidereal offset.
 *
 * Each school is defined by pinning the offset to a measured value at a reference epoch and
 * then carrying it forward with general precession. The schools disagree by up to about two
 * degrees, which is enough to move a planet into a different nakshatra — so this is a
 * user-visible setting, never a silent default.
 */
internal object AyanamsaCalculator {

    /** Reference epoch and the ayanamsa's measured value there, following Swiss Ephemeris. */
    private data class Anchor(val julianDay: Double, val degrees: Double)

    private val ANCHORS: Map<Ayanamsa, Anchor> = mapOf(
        // 1900 Jan 0.5 — the epoch used by the Indian Calendar Reform Committee.
        Ayanamsa.LAHIRI to Anchor(2415020.0, 22.460148),
        Ayanamsa.RAMAN to Anchor(2415020.0, 21.010),
        Ayanamsa.KRISHNAMURTI to Anchor(2415020.0, 22.3595),
        // 1950 Jan 0.923 — Fagan/Bradley's own reference.
        Ayanamsa.FAGAN_BRADLEY to Anchor(2433282.42346, 24.042044444),
        // Chitrapaksha fixed on Spica at exactly 180 degrees sidereal.
        Ayanamsa.TRUE_CITRA to Anchor(2415020.0, 22.457567),
    )

    /**
     * General precession in longitude accumulated since J2000, in degrees.
     *
     * Same polynomial as the ecliptic precession used for planetary positions, so the
     * ayanamsa and the tropical longitudes it is subtracted from stay mutually consistent.
     */
    private fun precessionSinceJ2000(t: Double): Double =
        (5029.0966 * t + 1.11113 * t * t - 0.000006 * t * t * t) / 3600.0

    fun degrees(julianDay: Double, ayanamsa: Ayanamsa): Double {
        val anchor = ANCHORS.getValue(ayanamsa)
        val t = Angles.julianCenturies(julianDay)
        val tAnchor = Angles.julianCenturies(anchor.julianDay)
        return anchor.degrees + precessionSinceJ2000(t) - precessionSinceJ2000(tAnchor)
    }
}
