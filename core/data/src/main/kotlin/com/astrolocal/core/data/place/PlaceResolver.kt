package com.astrolocal.core.data.place

import com.astrolocal.core.model.GeoCoordinates
import java.time.ZoneId

/**
 * A birth place with its coordinates and timezone.
 *
 * [zoneId] is the IANA identifier rather than a fixed UTC offset, because the offset that
 * applied at a birth in 1975 is frequently not the one that applies today — resolving the
 * offset from the zone plus the date is the only way to get historical DST right.
 */
data class Place(
    val name: String,
    val adminRegion: String?,
    val countryCode: String,
    val coordinates: GeoCoordinates,
    val zoneId: ZoneId,
    val population: Long = 0,
) {
    val displayName: String
        get() = listOfNotNull(name, adminRegion, countryCode).joinToString(", ")
}

/**
 * Offline place lookup.
 *
 * Deliberately offline: birth details are among the most personal data a user has, and
 * sending them to a geocoding API would undercut the app's whole privacy story. The
 * intended implementation is a prebuilt SQLite index derived from the GeoNames dump —
 * see docs/geodata.md.
 */
interface PlaceResolver {

    /** Type-ahead search over place names, ordered so large cities surface first. */
    suspend fun search(query: String, limit: Int = 20): List<Place>

    /**
     * Best-guess timezone for a coordinate, used when a user picks a point on a map
     * rather than a named place.
     */
    suspend fun zoneAt(coordinates: GeoCoordinates): ZoneId?
}
