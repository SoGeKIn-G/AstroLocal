package com.astrolocal.core.vedic

import com.astrolocal.core.model.Nakshatra
import java.time.DayOfWeek

/** The five limbs of the Vedic almanac for a given moment. */
data class Panchang(
    val tithi: Tithi,
    val tithiPercentComplete: Double,
    val vara: DayOfWeek,
    val nakshatra: Nakshatra,
    val nakshatraPercentComplete: Double,
    val yoga: NityaYoga,
    val karana: Karana,
    val paksha: Paksha,
    val moonPhaseAngle: Double,
)

enum class Paksha(val displayName: String) {
    SHUKLA("Shukla (waxing)"),
    KRISHNA("Krishna (waning)"),
}

/** The 30 lunar days. Each spans 12 degrees of Moon-minus-Sun elongation. */
enum class Tithi(val displayName: String) {
    PRATIPADA("Pratipada"), DWITIYA("Dwitiya"), TRITIYA("Tritiya"), CHATURTHI("Chaturthi"),
    PANCHAMI("Panchami"), SHASHTHI("Shashthi"), SAPTAMI("Saptami"), ASHTAMI("Ashtami"),
    NAVAMI("Navami"), DASHAMI("Dashami"), EKADASHI("Ekadashi"), DWADASHI("Dwadashi"),
    TRAYODASHI("Trayodashi"), CHATURDASHI("Chaturdashi"), PURNIMA_AMAVASYA("Purnima/Amavasya"),
    ;

    companion object {
        /** True for tithis traditionally avoided when starting something new. */
        val INAUSPICIOUS = setOf(CHATURTHI, ASHTAMI, NAVAMI, CHATURDASHI)
    }
}

/** The 27 nitya yogas, from the combined longitude of Sun and Moon. */
enum class NityaYoga(val displayName: String, val auspicious: Boolean) {
    VISHKAMBHA("Vishkambha", false), PREETI("Preeti", true), AYUSHMAN("Ayushman", true),
    SAUBHAGYA("Saubhagya", true), SHOBHANA("Shobhana", true), ATIGANDA("Atiganda", false),
    SUKARMA("Sukarma", true), DHRITI("Dhriti", true), SHOOLA("Shoola", false),
    GANDA("Ganda", false), VRIDDHI("Vriddhi", true), DHRUVA("Dhruva", true),
    VYAGHATA("Vyaghata", false), HARSHANA("Harshana", true), VAJRA("Vajra", false),
    SIDDHI("Siddhi", true), VYATIPATA("Vyatipata", false), VARIYAN("Variyan", true),
    PARIGHA("Parigha", false), SHIVA("Shiva", true), SIDDHA("Siddha", true),
    SADHYA("Sadhya", true), SHUBHA("Shubha", true), SHUKLA("Shukla", true),
    BRAHMA("Brahma", true), INDRA("Indra", true), VAIDHRITI("Vaidhriti", false),
}

/** Half-tithi divisions: seven repeating plus four fixed. */
enum class Karana(val displayName: String, val benefic: Boolean) {
    BAVA("Bava", true), BALAVA("Balava", true), KAULAVA("Kaulava", true),
    TAITILA("Taitila", true), GARAJA("Garaja", true), VANIJA("Vanija", true),
    VISHTI("Vishti (Bhadra)", false),
    SHAKUNI("Shakuni", false), CHATUSHPADA("Chatushpada", false),
    NAGA("Naga", false), KIMSTUGHNA("Kimstughna", true),
}

/**
 * The Panchang — the daily almanac every Vedic timing decision starts from.
 *
 * All five limbs derive from just the Sun and Moon longitudes, so this is cheap to compute
 * and is what drives the daily screen and any muhurta question.
 */
object PanchangCalculator {

    fun compute(
        sunSiderealLongitude: Double,
        moonSiderealLongitude: Double,
        dayOfWeek: DayOfWeek,
    ): Panchang {
        val elongation = norm360(moonSiderealLongitude - sunSiderealLongitude)

        // Thirty tithis of 12 degrees each.
        val tithiIndex = (elongation / 12.0).toInt().coerceIn(0, 29)
        val tithiFraction = (elongation % 12.0) / 12.0
        val paksha = if (tithiIndex < 15) Paksha.SHUKLA else Paksha.KRISHNA
        val tithi = Tithi.entries[tithiIndex % 15]

        val moonPosition = Nakshatras.positionOf(moonSiderealLongitude)

        // Nitya yoga: the sum of the two longitudes, divided the same way as nakshatras.
        val yogaIndex = (norm360(sunSiderealLongitude + moonSiderealLongitude) /
            Nakshatra.SPAN_DEGREES).toInt().coerceIn(0, 26)

        return Panchang(
            tithi = tithi,
            tithiPercentComplete = tithiFraction * 100.0,
            vara = dayOfWeek,
            nakshatra = moonPosition.nakshatra,
            nakshatraPercentComplete = moonPosition.fractionElapsed * 100.0,
            yoga = NityaYoga.entries[yogaIndex],
            karana = karanaFor(elongation),
            paksha = paksha,
            moonPhaseAngle = elongation,
        )
    }

    /**
     * Karana for a given elongation.
     *
     * The sequence is irregular by design: Kimstughna occupies the first half-tithi of the
     * lunar month, the seven movable karanas then repeat eight times, and three fixed
     * karanas close the cycle.
     */
    private fun karanaFor(elongation: Double): Karana {
        val halfTithi = (elongation / 6.0).toInt().coerceIn(0, 59)
        return when {
            halfTithi == 0 -> Karana.KIMSTUGHNA
            halfTithi in 1..56 -> Karana.entries[(halfTithi - 1) % 7]
            halfTithi == 57 -> Karana.SHAKUNI
            halfTithi == 58 -> Karana.CHATUSHPADA
            else -> Karana.NAGA
        }
    }

    /** Illuminated fraction of the Moon's disc, 0 at new moon and 1 at full. */
    fun moonIllumination(elongationDegrees: Double): Double =
        (1.0 - kotlin.math.cos(Math.toRadians(elongationDegrees))) / 2.0

    private fun norm360(degrees: Double): Double {
        val r = degrees % 360.0
        return if (r < 0) r + 360.0 else r
    }
}
