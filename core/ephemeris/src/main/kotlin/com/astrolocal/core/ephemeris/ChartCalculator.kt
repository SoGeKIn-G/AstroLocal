package com.astrolocal.core.ephemeris

import com.astrolocal.core.model.BirthData
import com.astrolocal.core.model.Body
import com.astrolocal.core.model.BodyPosition
import com.astrolocal.core.model.Chart
import com.astrolocal.core.model.ChartSettings
import com.astrolocal.core.model.HouseSystem
import com.astrolocal.core.model.Zodiac

/**
 * Assembles a [Chart] from raw ephemeris output.
 *
 * This is the whole of Layer 1's public surface for chart casting: give it birth data and
 * settings, get back a fully populated chart. It contains no interpretation — deciding what
 * a placement *means* belongs to the vedic/western modules.
 */
class ChartCalculator(private val provider: EphemerisProvider) {

    fun calculate(birthData: BirthData, settings: ChartSettings): Chart {
        val instant = birthData.instant

        if (instant < provider.supportedRange.start || instant > provider.supportedRange.endInclusive) {
            throw EphemerisRangeException(
                "Date $instant is outside the range supported by ${provider.id}",
            )
        }

        // Houses are computed even when the birth time is unknown, using whatever time the
        // caller supplied (conventionally noon). An empty chart is useless to a user, and a
        // noon chart still gives correct planetary positions, signs and nakshatras.
        //
        // The ascendant it produces is *not* meaningful though — it advances a full 360°
        // across a day — so `birthData.timeIsApproximate` stays set and the UI is expected
        // to label the angles as assumed rather than presenting them as fact.
        val houses = resolveHouses(birthData, settings)

        val positions = settings.bodies.map { body ->
            val position = provider.position(
                instant = instant,
                body = body,
                zodiac = settings.zodiac,
                ayanamsa = settings.ayanamsa,
                nodeType = settings.nodeType,
            )
            BodyPosition(
                body = body,
                position = position,
                house = houses?.houseOf(position.longitudeDegrees),
            )
        }

        val ayanamsa = if (settings.zodiac == Zodiac.SIDEREAL) {
            provider.ayanamsaDegrees(instant, settings.ayanamsa)
        } else {
            null
        }

        return Chart(
            birthData = birthData,
            settings = settings,
            positions = positions,
            houses = houses,
            ayanamsaDegrees = ayanamsa,
        )
    }

    /**
     * Placidus and Koch are undefined inside the polar circles. Rather than failing the whole
     * chart we fall back to whole-sign, which is always computable — the UI is expected to
     * surface that substitution to the user.
     */
    private fun resolveHouses(birthData: BirthData, settings: ChartSettings) = try {
        provider.houses(
            instant = birthData.instant,
            coordinates = birthData.coordinates,
            system = settings.houseSystem,
            zodiac = settings.zodiac,
            ayanamsa = settings.ayanamsa,
        )
    } catch (e: HouseCalculationException) {
        if (settings.houseSystem.failsAtHighLatitude) {
            provider.houses(
                instant = birthData.instant,
                coordinates = birthData.coordinates,
                system = HouseSystem.WHOLE_SIGN,
                zodiac = settings.zodiac,
                ayanamsa = settings.ayanamsa,
            )
        } else {
            throw e
        }
    }

    companion object {
        /** Bodies needed by both systems, useful when caching a single ephemeris pass. */
        val ALL_SUPPORTED_BODIES: List<Body> = (Body.VEDIC + Body.WESTERN).distinct()
    }
}
