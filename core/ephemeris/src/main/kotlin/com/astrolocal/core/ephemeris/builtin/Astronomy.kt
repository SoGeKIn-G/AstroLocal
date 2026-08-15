package com.astrolocal.core.ephemeris.builtin

import com.astrolocal.core.ephemeris.builtin.Angles.norm360
import com.astrolocal.core.ephemeris.builtin.Angles.rad
import kotlin.math.cos
import kotlin.math.sin

/** Nutation in longitude and obliquity, both in degrees. */
internal data class Nutation(val longitude: Double, val obliquity: Double)

/**
 * Frame-level astronomy: obliquity, nutation, sidereal time, precession.
 *
 * These are what turn heliocentric orbital mechanics into the ecliptic-of-date longitudes
 * astrology actually uses. Skipping precession in particular would put every position about
 * a degree off per 72 years away from J2000.
 */
internal object Astronomy {

    /**
     * Mean obliquity of the ecliptic in degrees (IAU 1980 / Laskar polynomial).
     *
     * Accurate to about 0.01 arcsecond over ±2000 years from J2000.
     */
    fun meanObliquity(t: Double): Double {
        val u = t / 100.0
        return 23.43929111 +
            u * (-4680.93 +
                u * (-1.55 +
                    u * (1999.25 +
                        u * (-51.38 +
                            u * (-249.67 +
                                u * (-39.05 +
                                    u * (7.12 +
                                        u * (27.87 + u * (5.79 + u * 2.45))))))))) / 3600.0
    }

    /**
     * Nutation from the largest terms of the IAU 1980 series.
     *
     * The full series has 106 terms; these leading ones give better than 0.5 arcsecond,
     * which is well inside the error budget of the rest of this ephemeris.
     */
    fun nutation(t: Double): Nutation {
        // Mean elongation of the Moon from the Sun.
        val d = rad(norm360(297.85036 + 445267.111480 * t - 0.0019142 * t * t + t * t * t / 189474.0))
        // Sun's mean anomaly.
        val m = rad(norm360(357.52772 + 35999.050340 * t - 0.0001603 * t * t - t * t * t / 300000.0))
        // Moon's mean anomaly.
        val mp = rad(norm360(134.96298 + 477198.867398 * t + 0.0086972 * t * t + t * t * t / 56250.0))
        // Moon's argument of latitude.
        val f = rad(norm360(93.27191 + 483202.017538 * t - 0.0036825 * t * t + t * t * t / 327270.0))
        // Longitude of the ascending node of the Moon's mean orbit.
        val om = rad(norm360(125.04452 - 1934.136261 * t + 0.0020708 * t * t + t * t * t / 450000.0))

        // Coefficients in 0.0001 arcsecond.
        var dPsi = 0.0
        var dEps = 0.0

        fun term(arg: Double, psiSin: Double, psiT: Double, epsCos: Double, epsT: Double) {
            dPsi += (psiSin + psiT * t) * sin(arg)
            dEps += (epsCos + epsT * t) * cos(arg)
        }

        term(om, -171996.0, -174.2, 92025.0, 8.9)
        term(2 * (-d + f + om), -13187.0, -1.6, 5736.0, -3.1)
        term(2 * (f + om), -2274.0, -0.2, 977.0, -0.5)
        term(2 * om, 2062.0, 0.2, -895.0, 0.5)
        term(m, 1426.0, -3.4, 54.0, -0.1)
        term(mp, 712.0, 0.1, -7.0, 0.0)
        term(2 * (-d + f + om) + m, -517.0, 1.2, 224.0, -0.6)
        term(2 * (f + om) - m, -386.0, -0.4, 200.0, 0.0)
        term(2 * (-d + f + om) + mp, -301.0, 0.0, 129.0, -0.1)
        term(2 * (-d + f + om) - m, 217.0, -0.5, -95.0, 0.3)
        term(-2 * d + mp, -158.0, 0.0, 0.0, 0.0)
        term(2 * (f + om) + mp, 129.0, 0.1, -70.0, 0.0)
        term(2 * f + om - mp, 123.0, 0.0, -53.0, 0.0)
        term(2 * d, 63.0, 0.0, 0.0, 0.0)
        term(om + mp, 63.0, 0.1, -33.0, 0.0)
        term(2 * (f + om) - mp, -59.0, 0.0, 26.0, 0.0)
        term(om - mp, -58.0, -0.1, 32.0, 0.0)
        term(2 * d - mp, -51.0, 0.0, 27.0, 0.0)
        term(2 * (-d + f) + 2 * om - 2 * mp, 48.0, 0.0, 1.0, 0.0)
        term(2 * f + om - 2 * m, 46.0, 0.0, -24.0, 0.0)
        term(2 * (d + f + om), -38.0, 0.0, 16.0, 0.0)
        term(2 * (f + om) + 2 * mp, -31.0, 0.0, 13.0, 0.0)
        term(2 * (f + om) - 2 * d + 2 * mp, 29.0, 0.0, 0.0, 0.0)
        term(2 * (-d + f + om) + m + mp, 29.0, 0.0, -12.0, 0.0)
        term(2 * (-d + f + om) - 2 * m, 26.0, 0.0, 0.0, 0.0)

        return Nutation(
            longitude = dPsi * 0.0001 / 3600.0,
            obliquity = dEps * 0.0001 / 3600.0,
        )
    }

    /** True obliquity = mean obliquity + nutation in obliquity, in degrees. */
    fun trueObliquity(t: Double): Double = meanObliquity(t) + nutation(t).obliquity

    /** Greenwich mean sidereal time in degrees. */
    fun greenwichMeanSiderealTime(julianDay: Double): Double {
        val t = Angles.julianCenturies(julianDay)
        val theta = 280.46061837 +
            360.98564736629 * (julianDay - 2451545.0) +
            0.000387933 * t * t -
            t * t * t / 38710000.0
        return norm360(theta)
    }

    /** Greenwich apparent sidereal time in degrees, including the equation of the equinoxes. */
    fun greenwichApparentSiderealTime(julianDay: Double): Double {
        val t = Angles.julianCenturies(julianDay)
        val nut = nutation(t)
        val eqEquinox = nut.longitude * cos(rad(meanObliquity(t) + nut.obliquity))
        return norm360(greenwichMeanSiderealTime(julianDay) + eqEquinox)
    }

    /**
     * Precesses an ecliptic longitude/latitude from J2000 to the mean equinox of date.
     *
     * Uses the Newcomb/Lieske ecliptic precession angles. This matters more than it looks:
     * the planetary elements below are referred to J2000, but astrology works in the
     * ecliptic of the birth date, and the two drift apart by ~1.4° per century.
     */
    fun precessFromJ2000(longitudeDeg: Double, latitudeDeg: Double, t: Double): Pair<Double, Double> {
        val eta = rad((47.0029 * t - 0.03302 * t * t + 0.000060 * t * t * t) / 3600.0)
        val pi = rad(174.876384 - (869.8089 * t - 0.03536 * t * t) / 3600.0)
        val p = rad((5029.0966 * t + 1.11113 * t * t - 0.000006 * t * t * t) / 3600.0)

        val l = rad(longitudeDeg)
        val b = rad(latitudeDeg)

        val aPrime = cos(eta) * cos(b) * sin(pi - l) - sin(eta) * sin(b)
        val bPrime = cos(b) * cos(pi - l)
        val cPrime = cos(eta) * sin(b) + sin(eta) * cos(b) * sin(pi - l)

        val newLon = norm360(Angles.deg(p + pi - kotlin.math.atan2(aPrime, bPrime)))
        val newLat = Angles.deg(kotlin.math.asin(cPrime.coerceIn(-1.0, 1.0)))

        return newLon to newLat
    }
}
