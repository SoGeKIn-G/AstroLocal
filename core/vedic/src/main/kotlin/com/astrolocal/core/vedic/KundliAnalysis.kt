package com.astrolocal.core.vedic

import com.astrolocal.core.model.AstroSignal
import com.astrolocal.core.model.Body
import com.astrolocal.core.model.Chart
import com.astrolocal.core.model.DashaLevel
import com.astrolocal.core.model.DashaPeriod
import com.astrolocal.core.model.LifeDomain
import com.astrolocal.core.model.Nakshatra
import com.astrolocal.core.model.NakshatraPosition
import com.astrolocal.core.model.ZodiacSign
import java.time.Instant

/** A graha with everything a Vedic reading needs to say about it. */
data class GrahaAnalysis(
    val body: Body,
    val sign: ZodiacSign,
    val degreeInSign: Double,
    val house: Int?,
    val nakshatra: NakshatraPosition,
    val dignity: DignityState,
    val isRetrograde: Boolean,
    val isCombust: Boolean,
)

/** The complete Vedic picture of a birth chart. */
data class KundliAnalysis(
    val chart: Chart,
    val grahas: List<GrahaAnalysis>,
    val ascendantSign: ZodiacSign?,
    val moonSign: ZodiacSign?,
    val sunSign: ZodiacSign?,
    val birthNakshatra: NakshatraPosition?,
    val divisionals: Map<Varga, DivisionalChart>,
    val yogas: List<Yoga>,
    val doshas: List<Dosha>,
    val dashaTimeline: List<DashaPeriod>,
    val currentDasha: List<DashaPeriod>,
)

/**
 * Assembles every Vedic calculation into one object.
 *
 * Having a single entry point matters for the UI: casting a chart and deriving dashas,
 * vargas, yogas and doshas is a few milliseconds of work, but doing it separately per screen
 * would mean each screen could disagree with the others.
 */
object KundliAnalyzer {

    fun analyze(chart: Chart, at: Instant = Instant.now()): KundliAnalysis {
        val sunLongitude = chart.longitudeOf(Body.SUN)

        val grahas = chart.positions.map { position ->
            val longitude = position.position.longitudeDegrees
            GrahaAnalysis(
                body = position.body,
                sign = position.position.sign,
                degreeInSign = position.position.degreesInSign,
                house = position.house,
                nakshatra = Nakshatras.positionOf(longitude),
                dignity = Dignity.of(position.body, longitude),
                isRetrograde = position.position.isRetrograde,
                isCombust = sunLongitude?.let {
                    Dignity.isCombust(position.body, longitude, it)
                } ?: false,
            )
        }

        val moonLongitude = chart.longitudeOf(Body.MOON)
        val timeline = moonLongitude?.let {
            Vimshottari.timeline(
                moonSiderealLongitude = it,
                birthInstant = chart.birthData.instant,
                depth = DashaLevel.PRATYANTAR,
            )
        }.orEmpty()

        return KundliAnalysis(
            chart = chart,
            grahas = grahas,
            ascendantSign = chart.ascendantSign,
            moonSign = chart.moonSign,
            sunSign = chart.sunSign,
            birthNakshatra = moonLongitude?.let { Nakshatras.positionOf(it) },
            divisionals = DivisionalCharts.all(chart),
            yogas = Yogas.detect(chart),
            doshas = listOfNotNull(
                Doshas.mangalDosha(chart),
                Doshas.kaalSarpDosha(chart),
                Doshas.pitruDosha(chart),
            ),
            dashaTimeline = timeline,
            currentDasha = Vimshottari.activeAt(timeline, at),
        )
    }
}

/**
 * Turns a Vedic analysis into signals the narrator can talk about.
 *
 * Weights decide what actually reaches the on-device model, which only sees a handful of
 * signals. The ordering here reflects Jyotish priorities rather than Western ones: the
 * running dasha outranks everything, then the Moon, then yogas.
 */
object VedicSignals {

    fun fromAnalysis(analysis: KundliAnalysis): List<AstroSignal> = buildList {
        // The running dasha is the primary timing statement in Jyotish.
        analysis.currentDasha.forEachIndexed { index, period ->
            add(
                AstroSignal(
                    code = "dasha.${period.level.name.lowercase()}.${period.lord.name.lowercase()}",
                    description = "${period.lord.displayName} ${period.level.displayName} is " +
                        "running${if (index > 0) " within it" else ""}",
                    weight = 1.0 - index * 0.15,
                    bodies = listOf(period.lord),
                ),
            )
        }

        analysis.birthNakshatra?.let { nakshatra ->
            val lord = nakshatra.nakshatra.vimshottariLord
            // Rohini and Hasta are Moon-ruled, so naming the lord there reads as
            // "Moon is in Rohini … ruled by Moon". Drop the clause in that case.
            val lordClause = if (lord == Body.MOON) "" else ", ruled by ${lord.displayName}"

            add(
                AstroSignal(
                    code = "birth.nakshatra.${nakshatra.nakshatra.name.lowercase()}",
                    description = "Moon is in ${nakshatra.nakshatra.displayName} nakshatra, " +
                        "pada ${nakshatra.pada}$lordClause",
                    weight = 0.85,
                    bodies = listOf(Body.MOON),
                ),
            )
        }

        analysis.ascendantSign?.let { sign ->
            add(
                AstroSignal(
                    code = "lagna.${sign.name.lowercase()}",
                    description = "${sign.displayName} (${sign.sanskritName}) rises as the lagna",
                    weight = 0.8,
                ),
            )
        }

        // Only strongly placed or badly placed grahas are worth mentioning.
        analysis.grahas
            .filter { it.dignity.score >= 3 || it.dignity == DignityState.DEBILITATED }
            .forEach { graha ->
                add(
                    AstroSignal(
                        code = "dignity.${graha.body.name.lowercase()}.${graha.dignity.name.lowercase()}",
                        description = "${graha.body.displayName} is ${graha.dignity.displayName.lowercase()} " +
                            "in ${graha.sign.displayName}" +
                            (graha.house?.let { " in the ${ordinal(it)} house" } ?: ""),
                        weight = if (graha.dignity == DignityState.DEBILITATED) 0.7 else 0.75,
                        bodies = listOf(graha.body),
                        domains = domainsFor(graha.house),
                    ),
                )
            }

        analysis.yogas.take(4).forEach { yoga ->
            add(
                AstroSignal(
                    code = "yoga.${yoga.name.lowercase().replace(" ", "_")}",
                    description = "${yoga.name}: ${yoga.description}",
                    weight = yoga.strength * 0.9,
                    bodies = yoga.involvedBodies,
                ),
            )
        }

        analysis.doshas.filter { it.present }.forEach { dosha ->
            add(
                AstroSignal(
                    code = "dosha.${dosha.name.lowercase().replace(" ", "_")}",
                    description = "${dosha.name} is present (${dosha.severity.name.lowercase()})" +
                        if (dosha.cancellations.isNotEmpty()) ", with cancellations" else "",
                    weight = 0.6,
                ),
            )
        }
    }

    /** Maps a house to the life areas it governs, so a reading can be filtered by topic. */
    private fun domainsFor(house: Int?): Set<LifeDomain> = when (house) {
        2, 6, 10, 11 -> setOf(LifeDomain.CAREER)
        5, 7 -> setOf(LifeDomain.RELATIONSHIPS)
        1, 6, 8 -> setOf(LifeDomain.HEALTH)
        3, 4 -> setOf(LifeDomain.FAMILY)
        9, 12 -> setOf(LifeDomain.SPIRITUAL)
        else -> setOf(LifeDomain.GENERAL)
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
