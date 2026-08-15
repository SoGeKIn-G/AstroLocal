package com.astrolocal.core.model

/**
 * The 27 lunar mansions. Each spans exactly 13°20' (= 360/27) of *sidereal* longitude,
 * so these are only meaningful against [Zodiac.SIDEREAL] positions.
 *
 * [vimshottariLord] drives the Vimshottari dasha timeline — the Moon's nakshatra at birth
 * determines which planetary period the native is born into, which is the backbone of
 * Vedic timing predictions.
 */
enum class Nakshatra(
    val index: Int,
    val displayName: String,
    val vimshottariLord: Body,
) {
    ASHWINI(0, "Ashwini", Body.KETU),
    BHARANI(1, "Bharani", Body.VENUS),
    KRITTIKA(2, "Krittika", Body.SUN),
    ROHINI(3, "Rohini", Body.MOON),
    MRIGASHIRA(4, "Mrigashira", Body.MARS),
    ARDRA(5, "Ardra", Body.RAHU),
    PUNARVASU(6, "Punarvasu", Body.JUPITER),
    PUSHYA(7, "Pushya", Body.SATURN),
    ASHLESHA(8, "Ashlesha", Body.MERCURY),
    MAGHA(9, "Magha", Body.KETU),
    PURVA_PHALGUNI(10, "Purva Phalguni", Body.VENUS),
    UTTARA_PHALGUNI(11, "Uttara Phalguni", Body.SUN),
    HASTA(12, "Hasta", Body.MOON),
    CHITRA(13, "Chitra", Body.MARS),
    SWATI(14, "Swati", Body.RAHU),
    VISHAKHA(15, "Vishakha", Body.JUPITER),
    ANURADHA(16, "Anuradha", Body.SATURN),
    JYESHTHA(17, "Jyeshtha", Body.MERCURY),
    MULA(18, "Mula", Body.KETU),
    PURVA_ASHADHA(19, "Purva Ashadha", Body.VENUS),
    UTTARA_ASHADHA(20, "Uttara Ashadha", Body.SUN),
    SHRAVANA(21, "Shravana", Body.MOON),
    DHANISHTA(22, "Dhanishta", Body.MARS),
    SHATABHISHA(23, "Shatabhisha", Body.RAHU),
    PURVA_BHADRAPADA(24, "Purva Bhadrapada", Body.JUPITER),
    UTTARA_BHADRAPADA(25, "Uttara Bhadrapada", Body.SATURN),
    REVATI(26, "Revati", Body.MERCURY),
    ;

    val startDegrees: Double get() = index * SPAN_DEGREES

    companion object {
        /** 13°20' — one 27th of the zodiac. */
        const val SPAN_DEGREES: Double = 360.0 / 27.0

        /** Each nakshatra divides into four padas of 3°20'. */
        const val PADA_SPAN_DEGREES: Double = SPAN_DEGREES / 4.0

        fun fromSiderealLongitude(longitudeDegrees: Double): Nakshatra {
            val normalised = ((longitudeDegrees % 360.0) + 360.0) % 360.0
            return entries[(normalised / SPAN_DEGREES).toInt()]
        }
    }
}

/**
 * A body's placement within a nakshatra.
 *
 * @param pada quarter of the nakshatra, 1..4
 * @param fractionElapsed 0.0 at the start of the nakshatra, 1.0 at its end — the Moon's value
 *   at birth sets how much of the first dasha period has already been consumed.
 */
data class NakshatraPosition(
    val nakshatra: Nakshatra,
    val pada: Int,
    val fractionElapsed: Double,
) {
    init {
        require(pada in 1..4) { "pada must be 1..4, was $pada" }
        require(fractionElapsed in 0.0..1.0) { "fractionElapsed out of range: $fractionElapsed" }
    }
}
