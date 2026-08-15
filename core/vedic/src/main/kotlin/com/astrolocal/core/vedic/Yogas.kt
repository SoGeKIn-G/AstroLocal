package com.astrolocal.core.vedic

import com.astrolocal.core.model.Body
import com.astrolocal.core.model.Chart
import com.astrolocal.core.model.ZodiacSign

/** A named planetary combination found in a chart. */
data class Yoga(
    val name: String,
    val description: String,
    val isBenefic: Boolean,
    val strength: Double,
    val involvedBodies: List<Body>,
)

/**
 * Classical yogas — named planetary combinations.
 *
 * Yogas are what make a Vedic reading feel specific rather than generic: they name a
 * recognisable pattern instead of listing placements. Only well-defined, widely agreed
 * combinations are detected here; the literature contains thousands, many contradictory.
 */
object Yogas {

    private val KENDRAS = setOf(1, 4, 7, 10)
    private val TRIKONAS = setOf(1, 5, 9)

    fun detect(chart: Chart): List<Yoga> {
        val houses = chart.positions.mapNotNull { p -> p.house?.let { p.body to it } }.toMap()
        if (houses.isEmpty()) return emptyList()

        val signs = chart.positions.associate { it.body to it.position.sign }
        val ascendant = chart.ascendantSign ?: return emptyList()

        val found = mutableListOf<Yoga>()

        found += panchaMahapurusha(houses, signs)
        gajakesari(houses, signs)?.let { found += it }
        budhaditya(houses, signs)?.let { found += it }
        chandraMangala(houses, signs)?.let { found += it }
        found += rajaYogas(houses, ascendant)
        found += dhanaYoga(houses, ascendant)
        kemadruma(houses)?.let { found += it }
        found += neechaBhanga(chart)

        return found.sortedByDescending { it.strength }
    }

    /**
     * The five Mahapurusha yogas: a non-luminary in its own or exaltation sign, sitting in a
     * kendra from the ascendant. Each is named for the kind of person it is said to produce.
     */
    private fun panchaMahapurusha(
        houses: Map<Body, Int>,
        signs: Map<Body, ZodiacSign>,
    ): List<Yoga> {
        val definitions = listOf(
            Triple(Body.MARS, "Ruchaka", "Courage, leadership, physical drive"),
            Triple(Body.MERCURY, "Bhadra", "Intellect, communication, adaptability"),
            Triple(Body.JUPITER, "Hamsa", "Wisdom, ethics, respect from others"),
            Triple(Body.VENUS, "Malavya", "Charm, comfort, artistic sensibility"),
            Triple(Body.SATURN, "Shasha", "Discipline, authority, endurance"),
        )

        return definitions.mapNotNull { (body, name, meaning) ->
            val house = houses[body] ?: return@mapNotNull null
            val sign = signs[body] ?: return@mapNotNull null
            if (house !in KENDRAS) return@mapNotNull null

            val own = Dignity.signsRuledBy(body).contains(sign)
            val exalted = Dignity.exaltationSign(body) == sign
            if (!own && !exalted) return@mapNotNull null

            Yoga(
                name = "$name Yoga",
                description = "${body.displayName} is ${if (exalted) "exalted" else "in its own sign"} " +
                    "in the ${ordinal(house)} house. $meaning.",
                isBenefic = true,
                strength = if (exalted) 0.9 else 0.75,
                involvedBodies = listOf(body),
            )
        }
    }

    /** Jupiter in a kendra from the Moon — read as protection and good judgement. */
    private fun gajakesari(houses: Map<Body, Int>, signs: Map<Body, ZodiacSign>): Yoga? {
        val moonSign = signs[Body.MOON] ?: return null
        val jupiterSign = signs[Body.JUPITER] ?: return null
        val distance = ((jupiterSign.index - moonSign.index + 12) % 12) + 1
        if (distance !in KENDRAS) return null

        return Yoga(
            name = "Gajakesari Yoga",
            description = "Jupiter sits in a kendra from the Moon, a combination read as " +
                "steady judgement, protection in difficulty, and standing that grows with age.",
            isBenefic = true,
            strength = 0.7,
            involvedBodies = listOf(Body.JUPITER, Body.MOON),
        )
    }

    /** Sun and Mercury together — the classic marker of an analytical mind. */
    private fun budhaditya(houses: Map<Body, Int>, signs: Map<Body, ZodiacSign>): Yoga? {
        if (signs[Body.SUN] != signs[Body.MERCURY]) return null
        return Yoga(
            name = "Budha-Aditya Yoga",
            description = "Sun and Mercury share a sign, associated with a sharp analytical " +
                "mind and skill in communication.",
            isBenefic = true,
            strength = 0.6,
            involvedBodies = listOf(Body.SUN, Body.MERCURY),
        )
    }

    /** Moon with Mars — drive and resourcefulness, especially around money. */
    private fun chandraMangala(houses: Map<Body, Int>, signs: Map<Body, ZodiacSign>): Yoga? {
        if (signs[Body.MOON] != signs[Body.MARS]) return null
        return Yoga(
            name = "Chandra-Mangala Yoga",
            description = "Moon and Mars are joined, giving drive and resourcefulness, often " +
                "linked to earning capacity but also to a short fuse.",
            isBenefic = true,
            strength = 0.55,
            involvedBodies = listOf(Body.MOON, Body.MARS),
        )
    }

    /**
     * Raja yoga: a kendra lord and a trikona lord in relationship.
     *
     * This is the single most important yoga family in Jyotish — the combination of the
     * houses of power with the houses of fortune.
     */
    private fun rajaYogas(houses: Map<Body, Int>, ascendant: ZodiacSign): List<Yoga> {
        val kendraLords = houseLords(ascendant, KENDRAS)
        val trikonaLords = houseLords(ascendant, TRIKONAS)

        val results = mutableListOf<Yoga>()
        kendraLords.forEach { (kendraHouse, kendraLord) ->
            trikonaLords.forEach { (trikonaHouse, trikonaLord) ->
                if (kendraLord == trikonaLord) return@forEach
                val a = houses[kendraLord] ?: return@forEach
                val b = houses[trikonaLord] ?: return@forEach
                if (a != b) return@forEach

                results += Yoga(
                    name = "Raja Yoga",
                    description = "${kendraLord.displayName}, lord of the ${ordinal(kendraHouse)}, " +
                        "joins ${trikonaLord.displayName}, lord of the ${ordinal(trikonaHouse)}, " +
                        "in the ${ordinal(a)} house — a combination of capability and fortune.",
                    isBenefic = true,
                    strength = 0.85,
                    involvedBodies = listOf(kendraLord, trikonaLord),
                )
            }
        }
        return results.distinctBy { it.involvedBodies.toSet() }
    }

    /** Dhana yoga: lords of the wealth houses connected to each other. */
    private fun dhanaYoga(houses: Map<Body, Int>, ascendant: ZodiacSign): List<Yoga> {
        val wealthHouses = setOf(2, 11)
        val lords = houseLords(ascendant, wealthHouses)
        val results = mutableListOf<Yoga>()

        lords.forEach { (house, lord) ->
            val placement = houses[lord] ?: return@forEach
            if (placement in wealthHouses || placement in TRIKONAS) {
                results += Yoga(
                    name = "Dhana Yoga",
                    description = "${lord.displayName}, lord of the ${ordinal(house)} house of " +
                        "wealth, is placed in the ${ordinal(placement)} — supportive for " +
                        "accumulation and financial recovery.",
                    isBenefic = true,
                    strength = 0.6,
                    involvedBodies = listOf(lord),
                )
            }
        }
        return results
    }

    /**
     * Kemadruma: no graha in the houses adjacent to the Moon.
     *
     * Read as emotional isolation. Included because a chart reading that only lists benefic
     * combinations is not an honest reading.
     */
    private fun kemadruma(houses: Map<Body, Int>): Yoga? {
        val moonHouse = houses[Body.MOON] ?: return null
        val neighbours = setOf(
            if (moonHouse == 1) 12 else moonHouse - 1,
            if (moonHouse == 12) 1 else moonHouse + 1,
        )
        val occupied = houses.any { (body, house) ->
            body != Body.MOON && body != Body.SUN && house in neighbours
        }
        if (occupied) return null

        return Yoga(
            name = "Kemadruma Yoga",
            description = "No graha flanks the Moon, a placement associated with periods of " +
                "feeling unsupported. It is commonly cancelled by other strengths in the chart.",
            isBenefic = false,
            strength = 0.5,
            involvedBodies = listOf(Body.MOON),
        )
    }

    /**
     * Neecha Bhanga: a debilitated graha whose weakness is cancelled, often read as a
     * difficulty that later becomes a strength.
     */
    private fun neechaBhanga(chart: Chart): List<Yoga> {
        val results = mutableListOf<Yoga>()
        chart.positions.forEach { position ->
            val body = position.body
            val sign = position.position.sign
            if (Dignity.debilitationSign(body) != sign) return@forEach

            val dispositor = sign.ruler
            val dispositorHouse = chart[dispositor]?.house ?: return@forEach

            if (dispositorHouse in KENDRAS) {
                results += Yoga(
                    name = "Neecha Bhanga Raja Yoga",
                    description = "${body.displayName} is debilitated, but its dispositor " +
                        "${dispositor.displayName} sits in a kendra — the classical cancellation. " +
                        "Read as an early weakness that becomes a source of strength.",
                    isBenefic = true,
                    strength = 0.7,
                    involvedBodies = listOf(body, dispositor),
                )
            }
        }
        return results
    }

    /** Which graha rules each of the given houses, counted from the ascendant. */
    private fun houseLords(ascendant: ZodiacSign, houses: Set<Int>): Map<Int, Body> =
        houses.associateWith { house ->
            com.astrolocal.core.model.ZodiacSign.entries[(ascendant.index + house - 1) % 12].ruler
        }

    private fun ordinal(n: Int): String {
        val suffix = when {
            n % 100 in 11..13 -> "th"
            n % 10 == 1 -> "st"
            n % 10 == 2 -> "nd"
            n % 10 == 3 -> "rd"
            else -> "th"
        }
        return "$n$suffix"
    }
}
