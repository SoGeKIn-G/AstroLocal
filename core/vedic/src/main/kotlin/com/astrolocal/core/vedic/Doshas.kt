package com.astrolocal.core.vedic

import com.astrolocal.core.model.Body
import com.astrolocal.core.model.Chart
import com.astrolocal.core.model.ZodiacSign
import java.time.Instant

/** A classical affliction found in a chart, with whatever cancels it. */
data class Dosha(
    val name: String,
    val present: Boolean,
    val severity: Severity,
    val description: String,
    val cancellations: List<String> = emptyList(),
) {
    enum class Severity { NONE, MILD, MODERATE, HIGH }
}

/** Where a person stands in the seven-and-a-half year Saturn transit. */
data class SadeSatiStatus(
    val active: Boolean,
    val phase: Phase?,
    val start: Instant?,
    val end: Instant?,
    val description: String,
) {
    enum class Phase(val displayName: String, val description: String) {
        RISING("Rising phase", "Saturn in the sign before your Moon — pressure builds, often around home and security"),
        PEAK("Peak phase", "Saturn over your Moon — the most demanding stretch, testing emotional foundations"),
        SETTING("Setting phase", "Saturn in the sign after your Moon — the load lifts and the lessons consolidate"),
    }
}

/**
 * Doshas and long-cycle afflictions.
 *
 * These are the questions Vedic clients actually ask about — "am I Manglik?", "when does my
 * Sade Sati end?" — so they are treated as first-class features rather than footnotes.
 * Cancellation rules are included because reporting an affliction without them is how
 * astrology apps needlessly alarm people.
 */
object Doshas {

    /**
     * Mangal (Kuja) Dosha: Mars in the 1st, 2nd, 4th, 7th, 8th or 12th house.
     *
     * Traditionally checked from the ascendant, the Moon and Venus; agreement across more
     * reference points is read as a stronger effect.
     */
    fun mangalDosha(chart: Chart): Dosha {
        val marsPosition = chart[Body.MARS] ?: return absent("Mangal Dosha")
        val marsSign = marsPosition.position.sign
        val afflictedHouses = setOf(1, 2, 4, 7, 8, 12)

        val references = buildList {
            chart.ascendantSign?.let { add("Ascendant" to it) }
            chart.moonSign?.let { add("Moon" to it) }
            chart[Body.VENUS]?.let { add("Venus" to it.position.sign) }
        }

        val hits = references.filter { (_, reference) ->
            houseFrom(reference, marsSign) in afflictedHouses
        }

        if (hits.isEmpty()) {
            return Dosha(
                name = "Mangal Dosha",
                present = false,
                severity = Dosha.Severity.NONE,
                description = "Mars does not fall in an afflicting house from the ascendant, " +
                    "Moon or Venus. No Mangal Dosha.",
            )
        }

        val cancellations = mangalCancellations(chart, marsSign)
        val severity = when {
            cancellations.isNotEmpty() -> Dosha.Severity.MILD
            hits.size >= 3 -> Dosha.Severity.HIGH
            hits.size == 2 -> Dosha.Severity.MODERATE
            else -> Dosha.Severity.MILD
        }

        return Dosha(
            name = "Mangal Dosha",
            present = true,
            severity = severity,
            description = "Mars falls in an afflicting house counted from " +
                hits.joinToString(", ") { it.first } +
                ". Traditionally associated with friction in marriage, and conventionally " +
                "matched with a partner carrying the same placement.",
            cancellations = cancellations,
        )
    }

    private fun mangalCancellations(chart: Chart, marsSign: ZodiacSign): List<String> {
        val reasons = mutableListOf<String>()

        if (Dignity.signsRuledBy(Body.MARS).contains(marsSign)) {
            reasons += "Mars is in its own sign (${marsSign.displayName}), which cancels the dosha"
        }
        if (Dignity.exaltationSign(Body.MARS) == marsSign) {
            reasons += "Mars is exalted in ${marsSign.displayName}, which cancels the dosha"
        }
        if (marsSign == ZodiacSign.LEO || marsSign == ZodiacSign.AQUARIUS) {
            reasons += "Mars in ${marsSign.displayName} is a classical exemption"
        }

        val jupiter = chart[Body.JUPITER]
        val mars = chart[Body.MARS]
        if (jupiter != null && mars != null && jupiter.position.sign == mars.position.sign) {
            reasons += "Jupiter sits with Mars, tempering the placement"
        }
        return reasons
    }

    /**
     * Kaal Sarp: every graha hemmed between Rahu and Ketu.
     *
     * The reputation of this yoga far exceeds its classical basis, so the description says so
     * rather than treating it as catastrophe.
     */
    fun kaalSarpDosha(chart: Chart): Dosha {
        val rahu = chart.longitudeOf(Body.RAHU) ?: return absent("Kaal Sarp Dosha")
        val ketu = chart.longitudeOf(Body.KETU) ?: return absent("Kaal Sarp Dosha")

        val others = chart.positions.filter { it.body != Body.RAHU && it.body != Body.KETU }
        if (others.isEmpty()) return absent("Kaal Sarp Dosha")

        // Measure every graha's position in the arc that runs from Rahu to Ketu.
        val arc = others.map { norm360(it.position.longitudeDegrees - rahu) }
        val allOneSide = arc.all { it < 180.0 } || arc.all { it > 180.0 }

        if (!allOneSide) {
            return Dosha(
                name = "Kaal Sarp Dosha",
                present = false,
                severity = Dosha.Severity.NONE,
                description = "The grahas are spread on both sides of the nodal axis, so no " +
                    "Kaal Sarp Dosha is formed.",
            )
        }

        return Dosha(
            name = "Kaal Sarp Dosha",
            present = true,
            severity = Dosha.Severity.MODERATE,
            description = "All grahas fall on one side of the Rahu-Ketu axis. Associated with " +
                "delays and a sense of obstruction, though its fearsome reputation in modern " +
                "practice goes well beyond what the classical texts claim for it.",
            cancellations = listOf("Widely regarded as softened when benefics occupy kendras"),
        )
    }

    /** Pitru Dosha: Sun, Rahu or Saturn afflicting the 9th house of ancestry. */
    fun pitruDosha(chart: Chart): Dosha {
        val ninthOccupants = chart.bodiesInHouse(9).map { it.body }
        val afflicting = ninthOccupants.filter { it in setOf(Body.SUN, Body.RAHU, Body.SATURN) }

        if (afflicting.isEmpty()) return absent("Pitru Dosha")

        return Dosha(
            name = "Pitru Dosha",
            present = true,
            severity = Dosha.Severity.MILD,
            description = afflicting.joinToString(", ") { it.displayName } +
                " occupies the 9th house of ancestry and fortune. Traditionally read as " +
                "unfinished obligations carried from previous generations.",
        )
    }

    /**
     * Sade Sati — the roughly seven-and-a-half years while Saturn transits the sign before
     * the natal Moon, the Moon's own sign, and the sign after.
     */
    fun sadeSati(natalMoonSign: ZodiacSign, transitSaturnSign: ZodiacSign): SadeSatiStatus {
        val distance = ((transitSaturnSign.index - natalMoonSign.index + 12) % 12)

        val phase = when (distance) {
            11 -> SadeSatiStatus.Phase.RISING
            0 -> SadeSatiStatus.Phase.PEAK
            1 -> SadeSatiStatus.Phase.SETTING
            else -> null
        }

        if (phase == null) {
            // Dhaiya, the two-and-a-half year half-cycle, is worth flagging separately.
            val isDhaiya = distance == 3 || distance == 7
            return SadeSatiStatus(
                active = false,
                phase = null,
                start = null,
                end = null,
                description = if (isDhaiya) {
                    "Not in Sade Sati, but Saturn is transiting the ${distance + 1}th from your " +
                        "Moon — the shorter Dhaiya period, which brings its own workload."
                } else {
                    "Saturn is not transiting near your Moon. You are outside Sade Sati."
                },
            )
        }

        return SadeSatiStatus(
            active = true,
            phase = phase,
            start = null,
            end = null,
            description = "${phase.displayName}: ${phase.description}.",
        )
    }

    private fun absent(name: String) = Dosha(
        name = name,
        present = false,
        severity = Dosha.Severity.NONE,
        description = "Not present in this chart.",
    )

    /** House number of [target] counted from [reference], 1..12. */
    private fun houseFrom(reference: ZodiacSign, target: ZodiacSign): Int =
        ((target.index - reference.index + 12) % 12) + 1

    private fun norm360(d: Double): Double {
        val r = d % 360.0
        return if (r < 0) r + 360.0 else r
    }
}
