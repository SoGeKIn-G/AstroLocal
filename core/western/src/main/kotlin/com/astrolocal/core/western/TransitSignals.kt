package com.astrolocal.core.western

import com.astrolocal.core.model.Aspect
import com.astrolocal.core.model.AspectType
import com.astrolocal.core.model.AstroSignal
import com.astrolocal.core.model.Body
import com.astrolocal.core.model.BodyPosition
import com.astrolocal.core.model.LifeDomain
import com.astrolocal.core.model.TimeWindow

/**
 * Converts transit aspects into the [AstroSignal] list that Layer 2 narrates.
 *
 * The ranking here decides what the on-device model actually talks about. A 1–4B model
 * degrades quickly with a long prompt, so only a handful of signals survive — which makes
 * getting the weights right more important than it looks.
 */
object TransitSignals {

    /**
     * How much weight a transiting body carries.
     *
     * Slower bodies score higher because their transits last months or years and are
     * traditionally read as the substantive ones; the Moon changes sign every 2.5 days and
     * would otherwise dominate every daily reading.
     */
    private val TRANSIT_WEIGHT: Map<Body, Double> = mapOf(
        Body.PLUTO to 1.0,
        Body.NEPTUNE to 0.95,
        Body.URANUS to 0.95,
        Body.SATURN to 0.9,
        Body.JUPITER to 0.8,
        Body.MARS to 0.6,
        Body.SUN to 0.5,
        Body.VENUS to 0.45,
        Body.MERCURY to 0.4,
        Body.RAHU to 0.5,
        Body.KETU to 0.5,
        Body.MOON to 0.25,
        Body.CHIRON to 0.4,
        Body.LILITH to 0.3,
    )

    /** Hard aspects are read as events, soft ones as background conditions. */
    private val ASPECT_WEIGHT: Map<AspectType, Double> = mapOf(
        AspectType.CONJUNCTION to 1.0,
        AspectType.OPPOSITION to 0.9,
        AspectType.SQUARE to 0.9,
        AspectType.TRINE to 0.7,
        AspectType.SEXTILE to 0.5,
        AspectType.QUINCUNX to 0.4,
        AspectType.SEMISQUARE to 0.3,
        AspectType.SESQUIQUADRATE to 0.3,
        AspectType.SEMISEXTILE to 0.2,
    )

    private val BODY_DOMAINS: Map<Body, Set<LifeDomain>> = mapOf(
        Body.SUN to setOf(LifeDomain.GENERAL, LifeDomain.CAREER),
        Body.MOON to setOf(LifeDomain.GENERAL, LifeDomain.FAMILY, LifeDomain.HEALTH),
        Body.MERCURY to setOf(LifeDomain.CAREER),
        Body.VENUS to setOf(LifeDomain.RELATIONSHIPS),
        Body.MARS to setOf(LifeDomain.CAREER, LifeDomain.HEALTH),
        Body.JUPITER to setOf(LifeDomain.CAREER, LifeDomain.SPIRITUAL),
        Body.SATURN to setOf(LifeDomain.CAREER, LifeDomain.HEALTH),
        Body.URANUS to setOf(LifeDomain.GENERAL),
        Body.NEPTUNE to setOf(LifeDomain.SPIRITUAL),
        Body.PLUTO to setOf(LifeDomain.GENERAL),
        Body.RAHU to setOf(LifeDomain.GENERAL),
        Body.KETU to setOf(LifeDomain.SPIRITUAL),
    )

    /**
     * Builds signals for transiting bodies aspecting a natal chart.
     *
     * @param natalHouseOf resolves which natal house a longitude falls in; supplying it
     *   makes descriptions far more specific ("in your 7th house" rather than just an aspect)
     */
    fun fromTransits(
        transiting: List<BodyPosition>,
        natal: List<BodyPosition>,
        window: TimeWindow,
        natalHouseOf: ((Double) -> Int)? = null,
    ): List<AstroSignal> =
        Aspects.betweenCharts(transiting, natal).map { aspect ->
            val house = natalHouseOf?.invoke(
                transiting.first { it.body == aspect.from }.position.longitudeDegrees,
            )
            toSignal(aspect, window, house)
        }

    private fun toSignal(aspect: Aspect, window: TimeWindow, transitHouse: Int?): AstroSignal {
        val bodyWeight = TRANSIT_WEIGHT[aspect.from] ?: 0.5
        val aspectWeight = ASPECT_WEIGHT[aspect.type] ?: 0.5

        val domains = buildSet {
            addAll(BODY_DOMAINS[aspect.from].orEmpty())
            addAll(BODY_DOMAINS[aspect.to].orEmpty())
            if (isEmpty()) add(LifeDomain.GENERAL)
        }

        val housePhrase = transitHouse?.let { " in your ${ordinal(it)} house" }.orEmpty()
        val tense = if (aspect.isApplying) "is moving into" else "is separating from"

        return AstroSignal(
            code = "transit.${aspect.from.name.lowercase()}." +
                "${aspect.type.name.lowercase()}.natal_${aspect.to.name.lowercase()}",
            description = "Transiting ${aspect.from.displayName}$housePhrase $tense a " +
                "${aspect.type.displayName.lowercase()} with natal ${aspect.to.displayName} " +
                "(orb ${"%.1f".format(aspect.orbDegrees)}°)",
            weight = (bodyWeight * aspectWeight * aspect.strength).coerceIn(0.0, 1.0),
            bodies = listOf(aspect.from, aspect.to),
            domains = domains,
            window = window,
        )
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
