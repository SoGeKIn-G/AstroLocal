package com.astrolocal.core.model

/**
 * House division method.
 *
 * [WHOLE_SIGN] is the Vedic default (and increasingly common in traditional Western work):
 * the whole sign containing the ascendant is the 1st house. [PLACIDUS] is the modern
 * Western default but degenerates at high latitudes — above roughly 66° it cannot be
 * computed at all, so callers must handle that.
 */
enum class HouseSystem(val displayName: String, val swissEphemerisCode: Char) {
    WHOLE_SIGN("Whole Sign", 'W'),
    PLACIDUS("Placidus", 'P'),
    KOCH("Koch", 'K'),
    EQUAL("Equal", 'E'),
    CAMPANUS("Campanus", 'C'),
    REGIOMONTANUS("Regiomontanus", 'R'),
    PORPHYRY("Porphyry", 'O'),
    ;

    /** True for systems that fail or distort near the poles. */
    val failsAtHighLatitude: Boolean
        get() = this == PLACIDUS || this == KOCH

    companion object {
        val VEDIC_DEFAULT = WHOLE_SIGN
        val WESTERN_DEFAULT = PLACIDUS
    }
}

/**
 * The twelve house cusps plus the four angles.
 *
 * @param cuspLongitudes 12 ecliptic longitudes; index 0 is the 1st house cusp
 */
data class HouseCusps(
    val system: HouseSystem,
    val cuspLongitudes: List<Double>,
    val ascendantDegrees: Double,
    val midheavenDegrees: Double,
) {
    init {
        require(cuspLongitudes.size == 12) {
            "expected 12 cusps, got ${cuspLongitudes.size}"
        }
    }

    val descendantDegrees: Double get() = (ascendantDegrees + 180.0) % 360.0
    val imumCoeliDegrees: Double get() = (midheavenDegrees + 180.0) % 360.0

    /** 1-based cusp accessor, matching how houses are referred to everywhere else. */
    fun cusp(house: Int): Double {
        require(house in 1..12) { "house must be 1..12, was $house" }
        return cuspLongitudes[house - 1]
    }

    /** Which house a given ecliptic longitude falls in, 1..12. */
    fun houseOf(longitudeDegrees: Double): Int {
        val normalised = ((longitudeDegrees % 360.0) + 360.0) % 360.0
        for (i in 0 until 12) {
            val start = cuspLongitudes[i]
            val end = cuspLongitudes[(i + 1) % 12]
            val span = ((end - start) % 360.0 + 360.0) % 360.0
            val offset = ((normalised - start) % 360.0 + 360.0) % 360.0
            if (offset < span) return i + 1
        }
        return 12
    }
}
