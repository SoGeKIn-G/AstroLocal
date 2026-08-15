package com.astrolocal.core.ephemeris.builtin

import com.astrolocal.core.ephemeris.builtin.Angles.norm360
import com.astrolocal.core.ephemeris.builtin.Angles.rad
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** Geocentric lunar position: longitude and latitude in degrees, distance in km. */
internal data class MoonState(
    val longitude: Double,
    val latitude: Double,
    val distanceKm: Double,
)

/**
 * The Moon, from the truncated ELP2000-82B series.
 *
 * The Moon gets a far more accurate treatment than the planets — about 10 arcseconds versus
 * their arcminutes — because Vedic timing depends on it directly. The Moon's nakshatra at
 * birth sets the entire Vimshottari dasha timeline, and a nakshatra spans only 13°20', so a
 * longitude error translates straight into an error in the balance of the first dasha: being
 * off by a tenth of a degree can shift period boundaries by months.
 *
 * Coordinates come out referred to the mean equinox of date, so unlike the planets they need
 * no precession step.
 */
internal object MoonPosition {

    /** Periodic terms for longitude and distance: D, M, M', F, coefficient(sin), coefficient(cos). */
    private val LR_TERMS = arrayOf(
        intArrayOf(0, 0, 1, 0, 6288774, -20905355),
        intArrayOf(2, 0, -1, 0, 1274027, -3699111),
        intArrayOf(2, 0, 0, 0, 658314, -2955968),
        intArrayOf(0, 0, 2, 0, 213618, -569925),
        intArrayOf(0, 1, 0, 0, -185116, 48888),
        intArrayOf(0, 0, 0, 2, -114332, -3149),
        intArrayOf(2, 0, -2, 0, 58793, 246158),
        intArrayOf(2, -1, -1, 0, 57066, -152138),
        intArrayOf(2, 0, 1, 0, 53322, -170733),
        intArrayOf(2, -1, 0, 0, 45758, -204586),
        intArrayOf(0, 1, -1, 0, -40923, -129620),
        intArrayOf(1, 0, 0, 0, -34720, 108743),
        intArrayOf(0, 1, 1, 0, -30383, 104755),
        intArrayOf(2, 0, 0, -2, 15327, 10321),
        intArrayOf(0, 0, 1, 2, -12528, 0),
        intArrayOf(0, 0, 1, -2, 10980, 79661),
        intArrayOf(4, 0, -1, 0, 10675, -34782),
        intArrayOf(0, 0, 3, 0, 10034, -23210),
        intArrayOf(4, 0, -2, 0, 8548, -21636),
        intArrayOf(2, 1, -1, 0, -7888, 24208),
        intArrayOf(2, 1, 0, 0, -6766, 30824),
        intArrayOf(1, 0, -1, 0, -5163, -8379),
        intArrayOf(1, 1, 0, 0, 4987, -16675),
        intArrayOf(2, -1, 1, 0, 4036, -12831),
        intArrayOf(2, 0, 2, 0, 3994, -10445),
        intArrayOf(4, 0, 0, 0, 3861, -11650),
        intArrayOf(2, 0, -3, 0, 3665, 14403),
        intArrayOf(0, 1, -2, 0, -2689, -7003),
        intArrayOf(2, 0, -1, 2, -2602, 0),
        intArrayOf(2, -1, -2, 0, 2390, 10056),
        intArrayOf(1, 0, 1, 0, -2348, 6322),
        intArrayOf(2, -2, 0, 0, 2236, -9884),
        intArrayOf(0, 1, 2, 0, -2120, 5751),
        intArrayOf(0, 2, 0, 0, -2069, 0),
        intArrayOf(2, -2, -1, 0, 2048, -4950),
        intArrayOf(2, 0, 1, -2, -1773, 4130),
        intArrayOf(2, 0, 0, 2, -1595, 0),
        intArrayOf(4, -1, -1, 0, 1215, -3958),
        intArrayOf(0, 0, 2, 2, -1110, 0),
        intArrayOf(3, 0, -1, 0, -892, 3258),
        intArrayOf(2, 1, 1, 0, -810, 2616),
        intArrayOf(4, -1, -2, 0, 759, -1897),
        intArrayOf(0, 2, -1, 0, -713, -2117),
        intArrayOf(2, 2, -1, 0, -700, 2354),
        intArrayOf(2, 1, -2, 0, 691, 0),
        intArrayOf(2, -1, 0, -2, 596, 0),
        intArrayOf(4, 0, 1, 0, 549, -1423),
        intArrayOf(0, 0, 4, 0, 537, -1117),
        intArrayOf(4, -1, 0, 0, 520, -1571),
        intArrayOf(1, 0, -2, 0, -487, -1739),
        intArrayOf(2, 1, 0, -2, -399, 0),
        intArrayOf(0, 0, 2, -2, -381, -4421),
        intArrayOf(1, 1, 1, 0, 351, 0),
        intArrayOf(3, 0, -2, 0, -340, 0),
        intArrayOf(4, 0, -3, 0, 330, 0),
        intArrayOf(2, -1, 2, 0, 327, 0),
        intArrayOf(0, 2, 1, 0, -323, 1165),
        intArrayOf(1, 1, -1, 0, 299, 0),
        intArrayOf(2, 0, 3, 0, 294, 0),
        intArrayOf(2, 0, -1, -2, 0, 8752),
    )

    /** Periodic terms for latitude: D, M, M', F, coefficient(sin). */
    private val B_TERMS = arrayOf(
        intArrayOf(0, 0, 0, 1, 5128122),
        intArrayOf(0, 0, 1, 1, 280602),
        intArrayOf(0, 0, 1, -1, 277693),
        intArrayOf(2, 0, 0, -1, 173237),
        intArrayOf(2, 0, -1, 1, 55413),
        intArrayOf(2, 0, -1, -1, 46271),
        intArrayOf(2, 0, 0, 1, 32573),
        intArrayOf(0, 0, 2, 1, 17198),
        intArrayOf(2, 0, 1, -1, 9266),
        intArrayOf(0, 0, 2, -1, 8822),
        intArrayOf(2, -1, 0, -1, 8216),
        intArrayOf(2, 0, -2, -1, 4324),
        intArrayOf(2, 0, 1, 1, 4200),
        intArrayOf(2, 1, 0, -1, -3359),
        intArrayOf(2, -1, -1, 1, 2463),
        intArrayOf(2, -1, 0, 1, 2211),
        intArrayOf(2, -1, -1, -1, 2065),
        intArrayOf(0, 1, -1, -1, -1870),
        intArrayOf(4, 0, -1, -1, 1828),
        intArrayOf(0, 1, 0, 1, -1794),
        intArrayOf(0, 0, 0, 3, -1749),
        intArrayOf(0, 1, -1, 1, -1565),
        intArrayOf(1, 0, 0, 1, -1491),
        intArrayOf(0, 1, 1, 1, -1475),
        intArrayOf(0, 1, 1, -1, -1410),
        intArrayOf(0, 1, 0, -1, -1344),
        intArrayOf(1, 0, 0, -1, -1335),
        intArrayOf(0, 0, 3, 1, 1107),
        intArrayOf(4, 0, 0, -1, 1021),
        intArrayOf(4, 0, -1, 1, 833),
        intArrayOf(0, 0, 1, -3, 777),
        intArrayOf(4, 0, -2, 1, 671),
        intArrayOf(2, 0, 0, -3, 607),
        intArrayOf(2, 0, 2, -1, 596),
        intArrayOf(2, -1, 1, -1, 491),
        intArrayOf(2, 0, -2, 1, -451),
        intArrayOf(0, 0, 3, -1, 439),
        intArrayOf(2, 0, 2, 1, 422),
        intArrayOf(2, 0, -3, -1, 421),
        intArrayOf(2, 1, -1, 1, -366),
        intArrayOf(2, 1, 0, 1, -351),
        intArrayOf(4, 0, 0, 1, 331),
        intArrayOf(2, -1, 1, 1, 315),
        intArrayOf(2, -2, 0, -1, 302),
        intArrayOf(0, 0, 1, 3, -283),
        intArrayOf(2, 1, 1, -1, -229),
        intArrayOf(1, 1, 0, -1, 223),
        intArrayOf(1, 1, 0, 1, 223),
        intArrayOf(0, 1, -2, -1, -220),
        intArrayOf(2, 1, -1, -1, -220),
        intArrayOf(1, 0, 1, 1, -185),
        intArrayOf(2, -1, -2, -1, 181),
        intArrayOf(0, 1, 2, 1, -177),
        intArrayOf(4, 0, -2, -1, 176),
        intArrayOf(4, -1, -1, -1, 166),
        intArrayOf(1, 0, 1, -1, -164),
        intArrayOf(4, 0, 1, -1, 132),
        intArrayOf(1, 0, -1, -1, -119),
        intArrayOf(4, -1, 0, -1, 115),
        intArrayOf(2, -2, 0, 1, 107),
    )

    fun compute(t: Double): MoonState {
        // Moon's mean longitude.
        val lPrime = norm360(
            218.3164477 + 481267.88123421 * t - 0.0015786 * t * t +
                t.pow(3) / 538841.0 - t.pow(4) / 65194000.0,
        )
        // Mean elongation of the Moon.
        val d = norm360(
            297.8501921 + 445267.1114034 * t - 0.0018819 * t * t +
                t.pow(3) / 545868.0 - t.pow(4) / 113065000.0,
        )
        // Sun's mean anomaly.
        val m = norm360(
            357.5291092 + 35999.0502909 * t - 0.0001536 * t * t + t.pow(3) / 24490000.0,
        )
        // Moon's mean anomaly.
        val mPrime = norm360(
            134.9633964 + 477198.8675055 * t + 0.0087414 * t * t +
                t.pow(3) / 69699.0 - t.pow(4) / 14712000.0,
        )
        // Moon's argument of latitude.
        val f = norm360(
            93.2720950 + 483202.0175233 * t - 0.0036539 * t * t -
                t.pow(3) / 3526000.0 + t.pow(4) / 863310000.0,
        )

        // Additive arguments from Venus and Jupiter perturbations.
        val a1 = norm360(119.75 + 131.849 * t)
        val a2 = norm360(53.09 + 479264.290 * t)
        val a3 = norm360(313.45 + 481266.484 * t)

        // Eccentricity correction for terms involving the Sun's anomaly.
        val e = 1.0 - 0.002516 * t - 0.0000074 * t * t

        var sumL = 0.0
        var sumR = 0.0
        for (term in LR_TERMS) {
            val arg = rad(d * term[0] + m * term[1] + mPrime * term[2] + f * term[3])
            val eFactor = when (kotlin.math.abs(term[1])) {
                1 -> e
                2 -> e * e
                else -> 1.0
            }
            sumL += term[4] * sin(arg) * eFactor
            sumR += term[5] * cos(arg) * eFactor
        }

        var sumB = 0.0
        for (term in B_TERMS) {
            val arg = rad(d * term[0] + m * term[1] + mPrime * term[2] + f * term[3])
            val eFactor = when (kotlin.math.abs(term[1])) {
                1 -> e
                2 -> e * e
                else -> 1.0
            }
            sumB += term[4] * sin(arg) * eFactor
        }

        sumL += 3958.0 * sin(rad(a1)) +
            1962.0 * sin(rad(lPrime - f)) +
            318.0 * sin(rad(a2))

        sumB += -2235.0 * sin(rad(lPrime)) +
            382.0 * sin(rad(a3)) +
            175.0 * sin(rad(a1 - f)) +
            175.0 * sin(rad(a1 + f)) +
            127.0 * sin(rad(lPrime - mPrime)) -
            115.0 * sin(rad(lPrime + mPrime))

        return MoonState(
            longitude = norm360(lPrime + sumL / 1_000_000.0),
            latitude = sumB / 1_000_000.0,
            distanceKm = 385000.56 + sumR / 1000.0,
        )
    }

    /**
     * Mean longitude of the ascending lunar node — Rahu.
     *
     * Vedic practice normally uses the mean node rather than the osculating "true" node,
     * so this is the default. The node moves retrograde, hence the negative rate.
     */
    fun meanNode(t: Double): Double = norm360(
        125.0445479 - 1934.1362891 * t + 0.0020754 * t * t +
            t.pow(3) / 467441.0 - t.pow(4) / 60616000.0,
    )

    /**
     * True (osculating) node, obtained by adding the leading periodic corrections to the
     * mean node. Differs from the mean node by up to about 1.6 degrees.
     */
    fun trueNode(t: Double): Double {
        val d = rad(norm360(297.8501921 + 445267.1114034 * t))
        val m = rad(norm360(357.5291092 + 35999.0502909 * t))
        val mPrime = rad(norm360(134.9633964 + 477198.8675055 * t))
        val f = rad(norm360(93.2720950 + 483202.0175233 * t))

        val correction = -1.4979 * sin(2 * (d - f)) -
            0.1500 * sin(m) -
            0.1226 * sin(2 * d) +
            0.1176 * sin(2 * f) -
            0.0801 * sin(2 * (mPrime - f))

        return norm360(meanNode(t) + correction)
    }

    /** Geocentric rectangular position of the Moon in AU, for the barycentre correction. */
    fun geocentricVector(state: MoonState): Vector3 {
        val auKm = 149_597_870.7
        val r = state.distanceKm / auKm
        val lon = rad(state.longitude)
        val lat = rad(state.latitude)
        return Vector3(
            x = r * cos(lat) * cos(lon),
            y = r * cos(lat) * sin(lon),
            z = r * sin(lat),
        )
    }
}
