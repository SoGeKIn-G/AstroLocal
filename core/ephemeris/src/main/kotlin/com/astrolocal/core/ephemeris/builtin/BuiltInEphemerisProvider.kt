package com.astrolocal.core.ephemeris.builtin

import com.astrolocal.core.ephemeris.EphemerisProvider
import com.astrolocal.core.ephemeris.JulianDay
import com.astrolocal.core.ephemeris.builtin.Angles.norm360
import com.astrolocal.core.model.Ayanamsa
import com.astrolocal.core.model.Body
import com.astrolocal.core.model.EclipticPosition
import com.astrolocal.core.model.GeoCoordinates
import com.astrolocal.core.model.HouseCusps
import com.astrolocal.core.model.HouseSystem
import com.astrolocal.core.model.NodeType
import com.astrolocal.core.model.Zodiac
import java.time.Instant

/**
 * A self-contained ephemeris with no third-party licence attached.
 *
 * Built from JPL's published Keplerian elements for the planets and the truncated
 * ELP2000-82B series for the Moon — both freely usable, which is what makes this the
 * default. Swiss Ephemeris would be more accurate but is AGPL-or-paid, and swapping it in
 * later means implementing this one interface again (see docs/ephemeris.md).
 *
 * ### Accuracy
 *
 * | Body | Typical error |
 * |---|---|
 * | Moon | ~10 arcsec |
 * | Sun, Mercury, Venus, Mars | ~20–40 arcsec |
 * | Uranus, Neptune, Pluto | ~10–100 arcsec |
 * | Jupiter, Saturn | up to ~0.15° |
 *
 * A zodiac sign is 30° and a nakshatra 13°20', so even the worst case here cannot move a
 * planet out of its sign, nakshatra, or house except within arcminutes of a boundary. It is
 * not good enough for arcsecond work such as precise KP sub-lord divisions.
 */
class BuiltInEphemerisProvider : EphemerisProvider {

    override val id: String = "builtin-jpl-elp2000"

    /**
     * The Keplerian element set is fitted to 1800–2050. Positions degrade outside it rather
     * than failing outright, so the range is stated generously but honestly.
     */
    override val supportedRange: ClosedRange<Instant> =
        Instant.parse("1800-01-01T00:00:00Z")..Instant.parse("2050-12-31T23:59:59Z")

    override fun position(
        instant: Instant,
        body: Body,
        zodiac: Zodiac,
        ayanamsa: Ayanamsa,
        nodeType: NodeType,
    ): EclipticPosition {
        val julianDay = JulianDay.fromInstant(instant)
        val offset = siderealOffset(julianDay, zodiac, ayanamsa)

        val now = geometricPosition(julianDay, body, nodeType)

        // Daily motion by finite difference — this is what tells the UI a planet is
        // retrograde, and it is far simpler than differentiating each series analytically.
        val step = 0.5
        val before = geometricPosition(julianDay - step, body, nodeType)
        val after = geometricPosition(julianDay + step, body, nodeType)
        val speed = Angles.norm180(after.longitude - before.longitude) / (2 * step)

        return EclipticPosition(
            longitudeDegrees = norm360(now.longitude - offset),
            latitudeDegrees = now.latitude,
            distanceAu = now.distance,
            longitudeSpeedDegPerDay = speed,
        )
    }

    override fun houses(
        instant: Instant,
        coordinates: GeoCoordinates,
        system: HouseSystem,
        zodiac: Zodiac,
        ayanamsa: Ayanamsa,
    ): HouseCusps {
        val julianDay = JulianDay.fromInstant(instant)
        return HouseCalculator.compute(
            julianDay = julianDay,
            latitudeDeg = coordinates.latitude,
            longitudeDeg = coordinates.longitude,
            system = system,
            ayanamsaDeg = siderealOffset(julianDay, zodiac, ayanamsa),
        )
    }

    override fun ayanamsaDegrees(instant: Instant, ayanamsa: Ayanamsa): Double =
        AyanamsaCalculator.degrees(JulianDay.fromInstant(instant), ayanamsa)

    private fun siderealOffset(julianDay: Double, zodiac: Zodiac, ayanamsa: Ayanamsa): Double =
        if (zodiac == Zodiac.SIDEREAL) AyanamsaCalculator.degrees(julianDay, ayanamsa) else 0.0

    private data class Geometric(val longitude: Double, val latitude: Double, val distance: Double)

    /** Tropical position of date, before any ayanamsa is applied. */
    private fun geometricPosition(julianDay: Double, body: Body, nodeType: NodeType): Geometric {
        val t = Angles.julianCenturies(julianDay)
        val nutationLongitude = Astronomy.nutation(t).longitude

        // The Moon is needed either way: for its own position and to shift the Earth-Moon
        // barycentre onto the Earth for everything else.
        val moon = MoonPosition.compute(t)

        return when (body) {
            Body.MOON -> Geometric(
                norm360(moon.longitude + nutationLongitude),
                moon.latitude,
                moon.distanceKm / 149_597_870.7,
            )

            Body.RAHU -> {
                val node = if (nodeType == NodeType.TRUE) {
                    MoonPosition.trueNode(t)
                } else {
                    MoonPosition.meanNode(t)
                }
                Geometric(norm360(node + nutationLongitude), 0.0, 0.0)
            }

            Body.KETU -> {
                val node = if (nodeType == NodeType.TRUE) {
                    MoonPosition.trueNode(t)
                } else {
                    MoonPosition.meanNode(t)
                }
                Geometric(norm360(node + 180.0 + nutationLongitude), 0.0, 0.0)
            }

            else -> {
                val earth = PlanetPositions.earthPosition(t, MoonPosition.geocentricVector(moon))

                val (lon, lat, dist) = when (body) {
                    Body.SUN -> PlanetPositions.sun(t, earth)
                    Body.MERCURY -> PlanetPositions.geocentric(PlanetPositions.MERCURY, t, earth)
                    Body.VENUS -> PlanetPositions.geocentric(PlanetPositions.VENUS, t, earth)
                    Body.MARS -> PlanetPositions.geocentric(PlanetPositions.MARS, t, earth)
                    Body.JUPITER -> PlanetPositions.geocentric(PlanetPositions.JUPITER, t, earth)
                    Body.SATURN -> PlanetPositions.geocentric(PlanetPositions.SATURN, t, earth)
                    Body.URANUS -> PlanetPositions.geocentric(PlanetPositions.URANUS, t, earth)
                    Body.NEPTUNE -> PlanetPositions.geocentric(PlanetPositions.NEPTUNE, t, earth)
                    Body.PLUTO -> PlanetPositions.geocentric(PlanetPositions.PLUTO, t, earth)

                    // Chiron and Lilith need their own theories; excluded rather than faked.
                    Body.CHIRON, Body.LILITH -> throw UnsupportedOperationException(
                        "${body.displayName} is not supported by $id",
                    )

                    else -> error("unreachable")
                }

                Geometric(norm360(lon + nutationLongitude), lat, dist)
            }
        }
    }
}
