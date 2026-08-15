package com.astrolocal.core.ephemeris.builtin

import com.astrolocal.core.ephemeris.HouseCalculationException
import com.astrolocal.core.ephemeris.builtin.Angles.norm360
import com.astrolocal.core.ephemeris.builtin.Angles.rad
import com.astrolocal.core.model.HouseCusps
import com.astrolocal.core.model.HouseSystem
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * House cusps and the four angles.
 *
 * The ascendant advances roughly one degree every four minutes of clock time, so everything
 * here is far more sensitive to a wrong birth time or timezone than planetary positions are.
 */
internal object HouseCalculator {

    /** Cusps other than the angles, as offsets in right ascension from the meridian. */
    private val INTERMEDIATE = listOf(
        10 to 30.0, // 11th house
        11 to 60.0, // 12th house
        1 to 120.0, // 2nd house
        2 to 150.0, // 3rd house
    )

    fun compute(
        julianDay: Double,
        latitudeDeg: Double,
        longitudeDeg: Double,
        system: HouseSystem,
        ayanamsaDeg: Double,
    ): HouseCusps {
        val t = Angles.julianCenturies(julianDay)
        val obliquity = Astronomy.trueObliquity(t)

        // Local apparent sidereal time, as the right ascension of the meridian.
        val ramc = norm360(Astronomy.greenwichApparentSiderealTime(julianDay) + longitudeDeg)

        val mc = midheaven(ramc, obliquity)
        val ascendant = ascendant(ramc, latitudeDeg, obliquity)

        // Sidereal charts subtract the ayanamsa from the angles too, not just the planets.
        val siderealAscendant = norm360(ascendant - ayanamsaDeg)

        val cusps = when (system) {
            // Whole sign snaps cusps to 30-degree boundaries, so it has to be derived from
            // the ascendant *after* the ayanamsa is applied. Subtracting the offset from
            // tropical boundaries afterwards would leave cusps that are no longer multiples
            // of 30 and no longer aligned to sidereal signs.
            HouseSystem.WHOLE_SIGN -> wholeSign(siderealAscendant)

            HouseSystem.EQUAL -> equal(siderealAscendant)

            else -> {
                val tropical = when (system) {
                    HouseSystem.PORPHYRY -> porphyry(ascendant, mc)
                    HouseSystem.PLACIDUS -> placidus(ramc, latitudeDeg, obliquity, ascendant, mc)
                    HouseSystem.KOCH -> koch(ramc, latitudeDeg, obliquity, ascendant, mc)
                    HouseSystem.CAMPANUS ->
                        greatCircleSystem(ramc, latitudeDeg, obliquity, ascendant, mc, true)
                    HouseSystem.REGIOMONTANUS ->
                        greatCircleSystem(ramc, latitudeDeg, obliquity, ascendant, mc, false)
                    else -> error("handled above")
                }
                tropical.map { norm360(it - ayanamsaDeg) }
            }
        }

        return HouseCusps(
            system = system,
            cuspLongitudes = cusps,
            ascendantDegrees = siderealAscendant,
            midheavenDegrees = norm360(mc - ayanamsaDeg),
        )
    }

    /** Ecliptic longitude of the meridian. */
    private fun midheaven(ramcDeg: Double, obliquityDeg: Double): Double {
        val ramc = rad(ramcDeg)
        val obl = rad(obliquityDeg)
        return norm360(Angles.deg(atan2(sin(ramc), cos(ramc) * cos(obl))))
    }

    /**
     * Ecliptic longitude rising on the eastern horizon.
     *
     * The result is forced into the semicircle following the midheaven, because the
     * arctangent alone cannot tell the ascendant from the descendant.
     */
    private fun ascendant(ramcDeg: Double, latitudeDeg: Double, obliquityDeg: Double): Double {
        val ramc = rad(ramcDeg)
        val lat = rad(latitudeDeg.coerceIn(-89.9, 89.9))
        val obl = rad(obliquityDeg)

        val y = cos(ramc)
        val x = -(sin(ramc) * cos(obl) + tan(lat) * sin(obl))
        var asc = norm360(Angles.deg(atan2(y, x)))

        val mc = midheaven(ramcDeg, obliquityDeg)
        if (norm360(asc - mc) > 180.0) asc = norm360(asc + 180.0)
        return asc
    }

    private fun eclipticFromRightAscension(raDeg: Double, obliquityDeg: Double): Double {
        val ra = rad(raDeg)
        val obl = rad(obliquityDeg)
        return norm360(Angles.deg(atan2(sin(ra) / cos(obl), cos(ra))))
    }

    private fun declinationOfEclipticPoint(longitudeDeg: Double, obliquityDeg: Double): Double =
        Angles.deg(asin(sin(rad(obliquityDeg)) * sin(rad(longitudeDeg))))

    private fun wholeSign(ascendant: Double): List<Double> {
        val start = kotlin.math.floor(ascendant / 30.0) * 30.0
        return (0 until 12).map { norm360(start + it * 30.0) }
    }

    private fun equal(ascendant: Double): List<Double> =
        (0 until 12).map { norm360(ascendant + it * 30.0) }

    /**
     * Porphyry trisects each quadrant between the angles. Always computable, which makes it
     * the natural fallback when a quadrant system breaks down near the poles.
     */
    private fun porphyry(ascendant: Double, mc: Double): List<Double> {
        val ic = norm360(mc + 180.0)
        val ascToIc = norm360(ic - ascendant)
        val mcToAsc = norm360(ascendant - mc)

        val cusps = DoubleArray(12)
        cusps[0] = ascendant
        cusps[9] = mc
        cusps[10] = norm360(mc + mcToAsc / 3.0)
        cusps[11] = norm360(mc + mcToAsc * 2.0 / 3.0)
        cusps[1] = norm360(ascendant + ascToIc / 3.0)
        cusps[2] = norm360(ascendant + ascToIc * 2.0 / 3.0)

        cusps[3] = norm360(cusps[9] + 180.0)
        cusps[4] = norm360(cusps[10] + 180.0)
        cusps[5] = norm360(cusps[11] + 180.0)
        cusps[6] = norm360(cusps[0] + 180.0)
        cusps[7] = norm360(cusps[1] + 180.0)
        cusps[8] = norm360(cusps[2] + 180.0)
        return cusps.toList()
    }

    /**
     * Placidus divides each point's own diurnal semi-arc into thirds.
     *
     * Because the division is in time rather than space, it has no solution for points that
     * never rise or set — inside the polar circles it throws and the caller falls back.
     */
    private fun placidus(
        ramcDeg: Double,
        latitudeDeg: Double,
        obliquityDeg: Double,
        ascendant: Double,
        mc: Double,
    ): List<Double> {
        if (abs(latitudeDeg) > 66.0) {
            throw HouseCalculationException(
                "Placidus is undefined at latitude $latitudeDeg (inside the polar circle)",
            )
        }
        val lat = rad(latitudeDeg)

        fun solve(offset: Double, adShare: Double): Double {
            var ra = ramcDeg + offset
            repeat(40) {
                val lambda = eclipticFromRightAscension(ra, obliquityDeg)
                val decl = rad(declinationOfEclipticPoint(lambda, obliquityDeg))
                val x = tan(lat) * tan(decl)
                if (abs(x) > 1.0) {
                    throw HouseCalculationException(
                        "Placidus cusp is circumpolar at latitude $latitudeDeg",
                    )
                }
                val next = ramcDeg + offset + adShare * Angles.deg(asin(x))
                if (abs(next - ra) < 1e-9) {
                    ra = next
                    return@repeat
                }
                ra = next
            }
            return eclipticFromRightAscension(ra, obliquityDeg)
        }

        return assemble(ascendant, mc, solve(30.0, 1.0 / 3.0), solve(60.0, 2.0 / 3.0), solve(120.0, 2.0 / 3.0), solve(150.0, 1.0 / 3.0))
    }

    /**
     * Koch divides the ascendant's own semi-diurnal arc, so every cusp shares the
     * ascendant's ascensional difference instead of computing its own.
     */
    private fun koch(
        ramcDeg: Double,
        latitudeDeg: Double,
        obliquityDeg: Double,
        ascendant: Double,
        mc: Double,
    ): List<Double> {
        if (abs(latitudeDeg) > 66.0) {
            throw HouseCalculationException(
                "Koch is undefined at latitude $latitudeDeg (inside the polar circle)",
            )
        }
        val x = tan(rad(latitudeDeg)) * tan(rad(declinationOfEclipticPoint(ascendant, obliquityDeg)))
        if (abs(x) > 1.0) {
            throw HouseCalculationException("Koch cusp is circumpolar at latitude $latitudeDeg")
        }
        val ad = Angles.deg(asin(x))

        fun cusp(offset: Double, share: Double) =
            eclipticFromRightAscension(ramcDeg + offset + share * ad, obliquityDeg)

        return assemble(
            ascendant, mc,
            cusp(30.0, 1.0 / 3.0), cusp(60.0, 2.0 / 3.0),
            cusp(120.0, 4.0 / 3.0), cusp(150.0, 5.0 / 3.0),
        )
    }

    /**
     * Campanus and Regiomontanus both build house circles through the north and south points
     * of the horizon; they differ only in which circle they pick.
     *
     * Regiomontanus divides the celestial equator into twelve equal parts, Campanus the prime
     * vertical. Rather than trusting a remembered closed-form cusp formula, each cusp is found
     * geometrically: intersect the house great circle with the ecliptic plane and take the
     * solution on the correct side. That keeps both systems correct at any latitude short of
     * the pole itself.
     */
    private fun greatCircleSystem(
        ramcDeg: Double,
        latitudeDeg: Double,
        obliquityDeg: Double,
        ascendant: Double,
        mc: Double,
        campanus: Boolean,
    ): List<Double> {
        val lat = rad(latitudeDeg.coerceIn(-89.9, 89.9))
        val obl = rad(obliquityDeg)

        // Work in a frame whose x axis points at the meridian: x = RA of RAMC, z = celestial pole.
        val northHorizon = doubleArrayOf(-sin(lat), 0.0, cos(lat))

        // Ecliptic pole sits at RA 270, declination 90 - obliquity.
        val poleRa = rad(270.0 - ramcDeg)
        val eclipticPole = doubleArrayOf(sin(obl) * cos(poleRa), sin(obl) * sin(poleRa), cos(obl))

        // Porphyry gives a good enough starting guess to pick between the two intersections.
        val approx = porphyry(ascendant, mc)

        fun cusp(offsetDeg: Double, approxLongitude: Double): Double {
            val third = if (campanus) {
                // Point on the prime vertical, altitude measured up from the east point.
                val alt = rad(90.0 - offsetDeg)
                doubleArrayOf(sin(alt) * cos(lat), cos(alt), sin(alt) * sin(lat))
            } else {
                // Point on the celestial equator at this right ascension offset.
                val ra = rad(offsetDeg)
                doubleArrayOf(cos(ra), sin(ra), 0.0)
            }

            val normal = cross(northHorizon, third)
            val direction = cross(normal, eclipticPole)
            if (norm(direction) < 1e-12) return approxLongitude

            val candidate = eclipticLongitude(direction, ramcDeg, obliquityDeg)
            val opposite = norm360(candidate + 180.0)

            return if (abs(Angles.norm180(candidate - approxLongitude)) <=
                abs(Angles.norm180(opposite - approxLongitude))
            ) {
                candidate
            } else {
                opposite
            }
        }

        val computed = INTERMEDIATE.associate { (index, offset) ->
            index to cusp(offset, approx[index])
        }

        return assemble(
            ascendant, mc,
            computed.getValue(10), computed.getValue(11),
            computed.getValue(1), computed.getValue(2),
        )
    }

    /** Converts a meridian-frame direction to an ecliptic longitude in degrees. */
    private fun eclipticLongitude(v: DoubleArray, ramcDeg: Double, obliquityDeg: Double): Double {
        val ra = norm360(Angles.deg(atan2(v[1], v[0])) + ramcDeg)
        val decl = asin((v[2] / norm(v)).coerceIn(-1.0, 1.0))
        val obl = rad(obliquityDeg)
        return norm360(
            Angles.deg(
                atan2(
                    sin(rad(ra)) * cos(obl) + tan(decl) * sin(obl),
                    cos(rad(ra)),
                ),
            ),
        )
    }

    private fun cross(a: DoubleArray, b: DoubleArray) = doubleArrayOf(
        a[1] * b[2] - a[2] * b[1],
        a[2] * b[0] - a[0] * b[2],
        a[0] * b[1] - a[1] * b[0],
    )

    private fun norm(v: DoubleArray) = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])

    /** Fills in the six derived cusps from the four computed ones plus the angles. */
    private fun assemble(
        ascendant: Double,
        mc: Double,
        cusp11: Double,
        cusp12: Double,
        cusp2: Double,
        cusp3: Double,
    ): List<Double> {
        val cusps = DoubleArray(12)
        cusps[0] = ascendant
        cusps[9] = mc
        cusps[10] = cusp11
        cusps[11] = cusp12
        cusps[1] = cusp2
        cusps[2] = cusp3
        cusps[3] = norm360(mc + 180.0)
        cusps[4] = norm360(cusp11 + 180.0)
        cusps[5] = norm360(cusp12 + 180.0)
        cusps[6] = norm360(ascendant + 180.0)
        cusps[7] = norm360(cusp2 + 180.0)
        cusps[8] = norm360(cusp3 + 180.0)
        return cusps.toList()
    }
}
