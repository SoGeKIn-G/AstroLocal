package com.astrolocal.core.model

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Geographic position of a birth/event location.
 *
 * @param latitude degrees, positive north, range -90..90
 * @param longitude degrees, positive east, range -180..180
 * @param altitudeMeters metres above sea level; only matters for topocentric positions
 */
data class GeoCoordinates(
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double = 0.0,
) {
    init {
        require(latitude in -90.0..90.0) { "latitude out of range: $latitude" }
        require(longitude in -180.0..180.0) { "longitude out of range: $longitude" }
    }
}

/**
 * Everything needed to cast a chart.
 *
 * The [localDateTime] + [zoneId] pair is kept alongside the resolved [instant] deliberately:
 * the ascendant moves roughly one degree every four minutes, so a wrong historical DST offset
 * produces a visibly wrong chart. Keeping the original local wall-clock time lets us re-resolve
 * the instant if the timezone database is later corrected.
 */
data class BirthData(
    val localDateTime: LocalDateTime,
    val zoneId: ZoneId,
    val coordinates: GeoCoordinates,
    val placeName: String? = null,
    /** True when the birth time is unknown/approximate — houses and ascendant are unreliable. */
    val timeIsApproximate: Boolean = false,
) {
    val instant: Instant get() = localDateTime.atZone(zoneId).toInstant()
}
