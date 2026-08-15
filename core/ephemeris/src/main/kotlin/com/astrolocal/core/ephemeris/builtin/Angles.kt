package com.astrolocal.core.ephemeris.builtin

import kotlin.math.PI
import kotlin.math.floor

/** Angle helpers shared by the whole ephemeris. */
internal object Angles {

    const val DEG_TO_RAD: Double = PI / 180.0
    const val RAD_TO_DEG: Double = 180.0 / PI
    const val ARCSEC_TO_DEG: Double = 1.0 / 3600.0

    /** Wraps degrees into 0..360. */
    fun norm360(degrees: Double): Double {
        val r = degrees % 360.0
        return if (r < 0) r + 360.0 else r
    }

    /** Wraps degrees into -180..180, for signed separations. */
    fun norm180(degrees: Double): Double {
        val r = norm360(degrees)
        return if (r > 180.0) r - 360.0 else r
    }

    fun rad(degrees: Double): Double = degrees * DEG_TO_RAD

    fun deg(radians: Double): Double = radians * RAD_TO_DEG

    /**
     * Julian centuries from J2000.0 (JD 2451545.0).
     *
     * Every polynomial in this package is expressed in these units, so this is the single
     * conversion the rest of the code depends on.
     */
    fun julianCenturies(julianDay: Double): Double = (julianDay - 2451545.0) / 36525.0

    /**
     * Solves Kepler's equation `M = E - e·sin E` for the eccentric anomaly.
     *
     * Newton-Raphson converges in a handful of iterations for the near-circular orbits of
     * the major planets; the cap only matters for Pluto's eccentricity of 0.25.
     */
    fun solveKepler(meanAnomalyRad: Double, eccentricity: Double): Double {
        var e = meanAnomalyRad + eccentricity * kotlin.math.sin(meanAnomalyRad)
        repeat(30) {
            val dM = meanAnomalyRad - (e - eccentricity * kotlin.math.sin(e))
            val dE = dM / (1.0 - eccentricity * kotlin.math.cos(e))
            e += dE
            if (kotlin.math.abs(dE) < 1e-12) return e
        }
        return e
    }

    /** Reduces a large angle before trig, keeping precision on multi-century arguments. */
    fun reduce(degrees: Double): Double = degrees - 360.0 * floor(degrees / 360.0)
}
