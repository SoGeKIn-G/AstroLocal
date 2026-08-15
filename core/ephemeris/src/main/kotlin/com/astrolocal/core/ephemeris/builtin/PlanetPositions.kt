package com.astrolocal.core.ephemeris.builtin

import com.astrolocal.core.ephemeris.builtin.Angles.norm360
import com.astrolocal.core.ephemeris.builtin.Angles.rad
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Rectangular coordinates in AU. */
internal data class Vector3(val x: Double, val y: Double, val z: Double) {
    operator fun minus(other: Vector3) = Vector3(x - other.x, y - other.y, z - other.z)
    val length: Double get() = sqrt(x * x + y * y + z * z)
}

/**
 * Keplerian orbital elements with linear rates, referred to the J2000 ecliptic.
 *
 * Values are JPL's "Approximate Positions of the Major Planets" table, valid 1800–2050.
 * Accuracy over that span runs from ~15 arcsec (Mercury) to ~600 arcsec (Saturn) — about
 * a tenth of a degree at worst, which is far inside a zodiac sign or a nakshatra and
 * therefore astrologically indistinguishable from a full ephemeris.
 *
 * @param a semi-major axis, AU
 * @param e eccentricity
 * @param i inclination, degrees
 * @param meanLongitude mean longitude, degrees
 * @param longitudePeri longitude of perihelion, degrees
 * @param longitudeNode longitude of ascending node, degrees
 */
internal data class KeplerianElements(
    val a: Double, val aDot: Double,
    val e: Double, val eDot: Double,
    val i: Double, val iDot: Double,
    val meanLongitude: Double, val meanLongitudeDot: Double,
    val longitudePeri: Double, val longitudePeriDot: Double,
    val longitudeNode: Double, val longitudeNodeDot: Double,
)

internal object PlanetPositions {

    /** Mass ratio used to shift the Earth-Moon barycentre onto the Earth itself. */
    private const val MOON_EARTH_MASS_RATIO = 1.0 / 82.300306

    /** Speed of light in AU per day, for light-time correction. */
    private const val AU_PER_DAY_LIGHT = 173.144632674

    val MERCURY = KeplerianElements(
        0.38709927, 0.00000037,
        0.20563593, 0.00001906,
        7.00497902, -0.00594749,
        252.25032350, 149472.67411175,
        77.45779628, 0.16047689,
        48.33076593, -0.12534081,
    )

    val VENUS = KeplerianElements(
        0.72333566, 0.00000390,
        0.00677672, -0.00004107,
        3.39467605, -0.00078890,
        181.97909950, 58517.81538729,
        131.60246718, 0.00268329,
        76.67984255, -0.27769418,
    )

    /** Earth-Moon barycentre, not the Earth itself — see [earthPosition]. */
    val EARTH_MOON_BARYCENTRE = KeplerianElements(
        1.00000261, 0.00000562,
        0.01671123, -0.00004392,
        -0.00001531, -0.01294668,
        100.46457166, 35999.37244981,
        102.93768193, 0.32327364,
        0.0, 0.0,
    )

    val MARS = KeplerianElements(
        1.52371034, 0.00001847,
        0.09339410, 0.00007882,
        1.84969142, -0.00813131,
        -4.55343205, 19140.30268499,
        -23.94362959, 0.44441088,
        49.55953891, -0.29257343,
    )

    val JUPITER = KeplerianElements(
        5.20288700, -0.00011607,
        0.04838624, -0.00013253,
        1.30439695, -0.00183714,
        34.39644051, 3034.74612775,
        14.72847983, 0.21252668,
        100.47390909, 0.20469106,
    )

    val SATURN = KeplerianElements(
        9.53667594, -0.00125060,
        0.05386179, -0.00050991,
        2.48599187, 0.00193609,
        49.95424423, 1222.49362201,
        92.59887831, -0.41897216,
        113.66242448, -0.28867794,
    )

    val URANUS = KeplerianElements(
        19.18916464, -0.00196176,
        0.04725744, -0.00004397,
        0.77263783, -0.00242939,
        313.23810451, 428.48202785,
        170.95427630, 0.40805281,
        74.01692503, 0.04240589,
    )

    val NEPTUNE = KeplerianElements(
        30.06992276, 0.00026291,
        0.00859048, 0.00005105,
        1.77004347, 0.00035372,
        -55.12002969, 218.45945325,
        44.96476227, -0.32241464,
        131.78422574, -0.00508664,
    )

    val PLUTO = KeplerianElements(
        39.48211675, -0.00031596,
        0.24882730, 0.00005170,
        17.14001206, 0.00004818,
        238.92903833, 145.20780515,
        224.06891629, -0.04062942,
        110.30393684, -0.01183482,
    )

    /**
     * Heliocentric rectangular position in the J2000 ecliptic frame.
     */
    fun heliocentric(elements: KeplerianElements, t: Double): Vector3 {
        val a = elements.a + elements.aDot * t
        val e = elements.e + elements.eDot * t
        val i = rad(elements.i + elements.iDot * t)
        val l = elements.meanLongitude + elements.meanLongitudeDot * t
        val peri = elements.longitudePeri + elements.longitudePeriDot * t
        val node = rad(elements.longitudeNode + elements.longitudeNodeDot * t)

        // Argument of perihelion measured from the ascending node.
        val argPeri = rad(peri) - node
        val meanAnomaly = rad(Angles.norm180(l - peri))

        val eccentricAnomaly = Angles.solveKepler(meanAnomaly, e)

        // Position in the orbital plane, perihelion along +x.
        val xOrb = a * (cos(eccentricAnomaly) - e)
        val yOrb = a * sqrt(1.0 - e * e) * sin(eccentricAnomaly)

        val cosArg = cos(argPeri)
        val sinArg = sin(argPeri)
        val cosNode = cos(node)
        val sinNode = sin(node)
        val cosI = cos(i)
        val sinI = sin(i)

        return Vector3(
            x = (cosArg * cosNode - sinArg * sinNode * cosI) * xOrb +
                (-sinArg * cosNode - cosArg * sinNode * cosI) * yOrb,
            y = (cosArg * sinNode + sinArg * cosNode * cosI) * xOrb +
                (-sinArg * sinNode + cosArg * cosNode * cosI) * yOrb,
            z = (sinArg * sinI) * xOrb + (cosArg * sinI) * yOrb,
        )
    }

    /**
     * Heliocentric position of the Earth's centre.
     *
     * The Keplerian table gives the Earth-Moon barycentre. Ignoring the difference would
     * displace the Sun by up to about 6 arcseconds — small, but free to correct given the
     * Moon's geocentric position is computed anyway.
     */
    fun earthPosition(t: Double, moonGeocentric: Vector3): Vector3 {
        val barycentre = heliocentric(EARTH_MOON_BARYCENTRE, t)
        return Vector3(
            barycentre.x - MOON_EARTH_MASS_RATIO * moonGeocentric.x,
            barycentre.y - MOON_EARTH_MASS_RATIO * moonGeocentric.y,
            barycentre.z - MOON_EARTH_MASS_RATIO * moonGeocentric.z,
        )
    }

    /**
     * Apparent geocentric ecliptic longitude/latitude/distance of a planet, in the
     * ecliptic of date.
     *
     * Light travel time is iterated twice: a planet is seen where it was when the light
     * left it, which for Jupiter is around 40 minutes of orbital motion.
     */
    fun geocentric(
        elements: KeplerianElements,
        t: Double,
        earth: Vector3,
    ): Triple<Double, Double, Double> {
        var planet = heliocentric(elements, t)
        var relative = planet - earth

        repeat(2) {
            val lightDays = relative.length / AU_PER_DAY_LIGHT
            val tRetarded = t - lightDays / 36525.0
            planet = heliocentric(elements, tRetarded)
            relative = planet - earth
        }

        val distance = relative.length
        val lonJ2000 = norm360(Angles.deg(atan2(relative.y, relative.x)))
        val latJ2000 = Angles.deg(kotlin.math.asin((relative.z / distance).coerceIn(-1.0, 1.0)))

        val (lon, lat) = Astronomy.precessFromJ2000(lonJ2000, latJ2000, t)
        return Triple(lon, lat, distance)
    }

    /** Apparent geocentric position of the Sun, which is the Earth's position reversed. */
    fun sun(t: Double, earth: Vector3): Triple<Double, Double, Double> {
        val relative = Vector3(-earth.x, -earth.y, -earth.z)
        val distance = relative.length
        val lonJ2000 = norm360(Angles.deg(atan2(relative.y, relative.x)))
        val latJ2000 = Angles.deg(kotlin.math.asin((relative.z / distance).coerceIn(-1.0, 1.0)))
        val (lon, lat) = Astronomy.precessFromJ2000(lonJ2000, latJ2000, t)
        return Triple(lon, lat, distance)
    }
}
