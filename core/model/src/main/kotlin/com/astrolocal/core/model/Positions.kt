package com.astrolocal.core.model

/**
 * Raw ecliptic coordinates as returned by the ephemeris.
 *
 * @param longitudeDegrees 0..360 along the ecliptic — the value nearly all astrological logic uses
 * @param latitudeDegrees distance north/south of the ecliptic plane
 * @param distanceAu distance from Earth in astronomical units
 * @param longitudeSpeedDegPerDay daily motion; negative means retrograde
 */
data class EclipticPosition(
    val longitudeDegrees: Double,
    val latitudeDegrees: Double = 0.0,
    val distanceAu: Double = 0.0,
    val longitudeSpeedDegPerDay: Double = 0.0,
) {
    val isRetrograde: Boolean get() = longitudeSpeedDegPerDay < 0.0

    val sign: ZodiacSign get() = ZodiacSign.fromLongitude(longitudeDegrees)

    /** Position within the sign, 0..30 degrees. */
    val degreesInSign: Double
        get() = ((longitudeDegrees % 30.0) + 30.0) % 30.0
}

/** A single body placed in a chart. [house] is null when the birth time is unknown. */
data class BodyPosition(
    val body: Body,
    val position: EclipticPosition,
    val house: Int? = null,
) {
    init {
        require(house == null || house in 1..12) { "house must be 1..12, was $house" }
    }
}
