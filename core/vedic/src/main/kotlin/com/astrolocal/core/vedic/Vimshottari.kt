package com.astrolocal.core.vedic

import com.astrolocal.core.model.Body
import com.astrolocal.core.model.DashaLevel
import com.astrolocal.core.model.DashaPeriod
import java.time.Duration
import java.time.Instant

/**
 * Vimshottari dasha — the main Vedic timing system, and the engine behind any
 * "what happens in year X" prediction the app makes.
 *
 * The 120-year cycle is divided among nine lords in a fixed order. Which lord you are born
 * under, and how far into that period you already are, is fixed by the Moon's nakshatra at
 * birth. Everything below follows from those two facts.
 */
object Vimshottari {

    /** Lords in cycle order with their period length in years. The total is exactly 120. */
    private val CYCLE: List<Pair<Body, Double>> = listOf(
        Body.KETU to 7.0,
        Body.VENUS to 20.0,
        Body.SUN to 6.0,
        Body.MOON to 10.0,
        Body.MARS to 7.0,
        Body.RAHU to 18.0,
        Body.JUPITER to 16.0,
        Body.SATURN to 19.0,
        Body.MERCURY to 17.0,
    )

    const val TOTAL_YEARS: Double = 120.0

    /**
     * Days per year used to convert dasha years into real dates.
     *
     * Schools differ here — some use a 360-day "savana" year — and the choice shifts
     * period boundaries by months over a lifetime. Exposed as a parameter rather than
     * hardcoded so the app can match whichever convention the user's astrologer uses.
     */
    const val SOLAR_YEAR_DAYS: Double = 365.2425

    private val lordOrder: List<Body> = CYCLE.map { it.first }
    private val yearsByLord: Map<Body, Double> = CYCLE.toMap()

    fun yearsFor(lord: Body): Double =
        yearsByLord[lord] ?: error("$lord is not a Vimshottari dasha lord")

    /**
     * Builds the Mahadasha sequence with Antardasha sub-periods.
     *
     * @param moonSiderealLongitude Moon's longitude at birth, ayanamsa already applied
     * @param birthInstant moment of birth
     * @param depth how many nesting levels to materialise; two ([DashaLevel.ANTAR]) is
     *   what readings normally need, deeper levels multiply the node count fast
     * @param cycles how many 120-year cycles to generate — one covers any human lifespan
     */
    fun timeline(
        moonSiderealLongitude: Double,
        birthInstant: Instant,
        depth: DashaLevel = DashaLevel.ANTAR,
        cycles: Int = 1,
        solarYearDays: Double = SOLAR_YEAR_DAYS,
    ): List<DashaPeriod> {
        val moonPosition = Nakshatras.positionOf(moonSiderealLongitude)
        val startLord = moonPosition.nakshatra.vimshottariLord
        val startIndex = lordOrder.indexOf(startLord)

        // The native is born partway through the first Mahadasha. Rewinding to that period's
        // notional start keeps every later boundary consistent without special-casing it.
        val firstLordYears = yearsFor(startLord)
        val elapsedYears = firstLordYears * moonPosition.fractionElapsed
        var cursor = birthInstant.minus(yearsToDuration(elapsedYears, solarYearDays))

        val periods = mutableListOf<DashaPeriod>()
        val totalPeriods = lordOrder.size * cycles

        for (i in 0 until totalPeriods) {
            val lord = lordOrder[(startIndex + i) % lordOrder.size]
            val duration = yearsToDuration(yearsFor(lord), solarYearDays)
            val end = cursor.plus(duration)

            periods += DashaPeriod(
                lord = lord,
                level = DashaLevel.MAHA,
                start = cursor,
                end = end,
                subPeriods = if (depth > DashaLevel.MAHA) {
                    subPeriods(lord, cursor, yearsFor(lord), DashaLevel.ANTAR, depth, solarYearDays)
                } else {
                    emptyList()
                },
            )
            cursor = end
        }

        return periods
    }

    /**
     * Sub-periods of a period ruled by [parentLord].
     *
     * A sub-period's share of its parent is the same as its lord's share of the full
     * 120-year cycle, and the sequence starts from the parent's own lord.
     */
    private fun subPeriods(
        parentLord: Body,
        parentStart: Instant,
        parentYears: Double,
        level: DashaLevel,
        maxDepth: DashaLevel,
        solarYearDays: Double,
    ): List<DashaPeriod> {
        val startIndex = lordOrder.indexOf(parentLord)
        var cursor = parentStart
        val result = mutableListOf<DashaPeriod>()

        for (i in lordOrder.indices) {
            val lord = lordOrder[(startIndex + i) % lordOrder.size]
            val years = parentYears * yearsFor(lord) / TOTAL_YEARS
            val end = cursor.plus(yearsToDuration(years, solarYearDays))

            result += DashaPeriod(
                lord = lord,
                level = level,
                start = cursor,
                end = end,
                subPeriods = level.next
                    ?.takeIf { level < maxDepth }
                    ?.let { next -> subPeriods(lord, cursor, years, next, maxDepth, solarYearDays) }
                    .orEmpty(),
            )
            cursor = end
        }

        return result
    }

    /** The active Mahadasha/Antardasha chain at a given moment. */
    fun activeAt(timeline: List<DashaPeriod>, instant: Instant): List<DashaPeriod> =
        timeline.firstOrNull { it.contains(instant) }?.activeChain(instant) ?: emptyList()

    private fun yearsToDuration(years: Double, solarYearDays: Double): Duration =
        Duration.ofSeconds((years * solarYearDays * 86_400.0).toLong())
}
