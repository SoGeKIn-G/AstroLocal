package com.astrolocal.core.ephemeris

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
 * The single seam between the app and whatever astronomical library computes positions.
 *
 * Everything above this interface is licence-neutral. That matters: Swiss Ephemeris is
 * AGPL-or-paid-commercial, so if that licence turns out to be unacceptable, only the
 * implementing class needs replacing (with a VSOP87/Moshier-based provider), not the
 * vedic, western, LLM, or UI layers.
 *
 * Implementations must be thread-safe or documented as not being so — chart calculation
 * runs off the main thread.
 */
interface EphemerisProvider {

    /** Stable identifier recorded alongside generated readings, e.g. `swisseph-2.10.03`. */
    val id: String

    /** Earliest and latest instants this provider has data for. */
    val supportedRange: ClosedRange<Instant>

    /**
     * Ecliptic position of [body] at [instant].
     *
     * When [zodiac] is [Zodiac.SIDEREAL] the returned longitude already has [ayanamsa]
     * subtracted — callers never apply the offset themselves, so there is exactly one
     * place that can get it wrong.
     */
    fun position(
        instant: Instant,
        body: Body,
        zodiac: Zodiac,
        ayanamsa: Ayanamsa = Ayanamsa.DEFAULT,
        nodeType: NodeType = NodeType.MEAN,
    ): EclipticPosition

    /**
     * House cusps and angles for a time and place.
     *
     * @throws HouseCalculationException when the system cannot be computed at this latitude
     *   (Placidus and Koch break down inside the polar circles).
     */
    fun houses(
        instant: Instant,
        coordinates: GeoCoordinates,
        system: HouseSystem,
        zodiac: Zodiac,
        ayanamsa: Ayanamsa = Ayanamsa.DEFAULT,
    ): HouseCusps

    /** The tropical/sidereal offset in degrees at [instant]. */
    fun ayanamsaDegrees(instant: Instant, ayanamsa: Ayanamsa = Ayanamsa.DEFAULT): Double
}

class HouseCalculationException(message: String, cause: Throwable? = null) :
    Exception(message, cause)

class EphemerisRangeException(message: String) : Exception(message)

/**
 * Placeholder provider so the module graph compiles and the UI can be built before the
 * ephemeris licence decision is made. Every call fails loudly rather than returning
 * plausible-but-wrong numbers — a silently incorrect chart is worse than no chart.
 */
object UnimplementedEphemerisProvider : EphemerisProvider {

    override val id: String = "unimplemented"

    override val supportedRange: ClosedRange<Instant> = Instant.MIN..Instant.MAX

    override fun position(
        instant: Instant,
        body: Body,
        zodiac: Zodiac,
        ayanamsa: Ayanamsa,
        nodeType: NodeType,
    ): EclipticPosition = fail()

    override fun houses(
        instant: Instant,
        coordinates: GeoCoordinates,
        system: HouseSystem,
        zodiac: Zodiac,
        ayanamsa: Ayanamsa,
    ): HouseCusps = fail()

    override fun ayanamsaDegrees(instant: Instant, ayanamsa: Ayanamsa): Double = fail()

    private fun fail(): Nothing = throw NotImplementedError(
        "No ephemeris provider is wired up yet. See docs/ephemeris.md for how to add one.",
    )
}
