package com.astrolocal.core.model

/**
 * Which zodiac the longitudes are expressed in.
 *
 * This is the single most important switch between the two systems the app supports:
 * Western uses [TROPICAL] (0° Aries = vernal equinox), Vedic uses [SIDEREAL]
 * (0° Aries = a fixed star reference, offset by the ayanamsa).
 */
enum class Zodiac { TROPICAL, SIDEREAL }

/**
 * Ayanamsa — the tropical/sidereal offset. Only meaningful when [Zodiac.SIDEREAL] is used.
 *
 * Different schools disagree by up to ~2°, which is enough to move a planet into a
 * different nakshatra, so this must be a user-visible setting rather than a hardcoded default.
 */
enum class Ayanamsa(val displayName: String) {
    LAHIRI("Lahiri (Chitrapaksha)"),
    RAMAN("B.V. Raman"),
    KRISHNAMURTI("Krishnamurti (KP)"),
    FAGAN_BRADLEY("Fagan/Bradley"),
    TRUE_CITRA("True Chitrapaksha"),
    ;

    companion object {
        /** Government-of-India standard and the default for most Jyotish software. */
        val DEFAULT = LAHIRI
    }
}

enum class Element { FIRE, EARTH, AIR, WATER }

enum class Modality { CARDINAL, FIXED, MUTABLE }

/** The twelve signs, ordered from Aries. [index] is 0-based; each sign spans 30° of longitude. */
enum class ZodiacSign(
    val index: Int,
    val displayName: String,
    val sanskritName: String,
    val element: Element,
    val modality: Modality,
    val ruler: Body,
) {
    ARIES(0, "Aries", "Mesha", Element.FIRE, Modality.CARDINAL, Body.MARS),
    TAURUS(1, "Taurus", "Vrishabha", Element.EARTH, Modality.FIXED, Body.VENUS),
    GEMINI(2, "Gemini", "Mithuna", Element.AIR, Modality.MUTABLE, Body.MERCURY),
    CANCER(3, "Cancer", "Karka", Element.WATER, Modality.CARDINAL, Body.MOON),
    LEO(4, "Leo", "Simha", Element.FIRE, Modality.FIXED, Body.SUN),
    VIRGO(5, "Virgo", "Kanya", Element.EARTH, Modality.MUTABLE, Body.MERCURY),
    LIBRA(6, "Libra", "Tula", Element.AIR, Modality.CARDINAL, Body.VENUS),
    SCORPIO(7, "Scorpio", "Vrischika", Element.WATER, Modality.FIXED, Body.MARS),
    SAGITTARIUS(8, "Sagittarius", "Dhanu", Element.FIRE, Modality.MUTABLE, Body.JUPITER),
    CAPRICORN(9, "Capricorn", "Makara", Element.EARTH, Modality.CARDINAL, Body.SATURN),
    AQUARIUS(10, "Aquarius", "Kumbha", Element.AIR, Modality.FIXED, Body.SATURN),
    PISCES(11, "Pisces", "Meena", Element.WATER, Modality.MUTABLE, Body.JUPITER),
    ;

    /** Ecliptic longitude where this sign begins, in degrees. */
    val startDegrees: Double get() = index * 30.0

    companion object {
        /** Maps an ecliptic longitude (any value, normalised internally) to its sign. */
        fun fromLongitude(longitudeDegrees: Double): ZodiacSign {
            val normalised = ((longitudeDegrees % 360.0) + 360.0) % 360.0
            return entries[(normalised / 30.0).toInt()]
        }
    }
}
