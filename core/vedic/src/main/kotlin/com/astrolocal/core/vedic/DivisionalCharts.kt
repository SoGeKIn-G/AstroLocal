package com.astrolocal.core.vedic

import com.astrolocal.core.model.Body
import com.astrolocal.core.model.Chart
import com.astrolocal.core.model.ZodiacSign

/**
 * A varga (divisional chart): each graha mapped to the sign it occupies in that division.
 */
data class DivisionalChart(
    val varga: Varga,
    val ascendantSign: ZodiacSign?,
    val positions: Map<Body, ZodiacSign>,
) {
    fun signOf(body: Body): ZodiacSign? = positions[body]

    /** House counted from the divisional ascendant, 1..12. */
    fun houseOf(body: Body): Int? {
        val asc = ascendantSign ?: return null
        val sign = positions[body] ?: return null
        return ((sign.index - asc.index + 12) % 12) + 1
    }
}

/** The divisional charts this app computes, with the life area each is read for. */
enum class Varga(
    val divisions: Int,
    val displayName: String,
    val signification: String,
) {
    D1(1, "Rashi", "The birth chart — overall life"),
    D2(2, "Hora", "Wealth and resources"),
    D3(3, "Drekkana", "Siblings, courage, initiative"),
    D7(7, "Saptamsha", "Children and progeny"),
    D9(9, "Navamsa", "Marriage, dharma, inner strength"),
    D10(10, "Dashamsha", "Career and public standing"),
    D12(12, "Dwadashamsha", "Parents and ancestry"),
}

/**
 * Divisional charts, the backbone of serious Jyotish analysis.
 *
 * A graha that looks strong in the birth chart but falls apart in the Navamsa is read very
 * differently from one strong in both, so these are not decoration — the D9 in particular is
 * treated as almost a second birth chart.
 */
object DivisionalCharts {

    fun compute(chart: Chart, varga: Varga): DivisionalChart {
        val ascendant = chart.houses?.ascendantDegrees?.let { signIn(it, varga) }
        val positions = chart.positions.associate { position ->
            position.body to signIn(position.position.longitudeDegrees, varga)
        }
        return DivisionalChart(varga, ascendant, positions)
    }

    fun all(chart: Chart): Map<Varga, DivisionalChart> =
        Varga.entries.associateWith { compute(chart, it) }

    /** Which sign a longitude falls into within a given division. */
    fun signIn(longitude: Double, varga: Varga): ZodiacSign {
        val normalised = ((longitude % 360.0) + 360.0) % 360.0
        val sign = ZodiacSign.fromLongitude(normalised)
        val degreeInSign = normalised % 30.0
        val part = (degreeInSign / (30.0 / varga.divisions)).toInt().coerceIn(0, varga.divisions - 1)

        return when (varga) {
            Varga.D1 -> sign

            // Hora: the first half of an odd sign goes to Leo, the second to Cancer;
            // the order reverses for even signs.
            Varga.D2 -> if (isOdd(sign)) {
                if (part == 0) ZodiacSign.LEO else ZodiacSign.CANCER
            } else {
                if (part == 0) ZodiacSign.CANCER else ZodiacSign.LEO
            }

            // Drekkana: the sign itself, then the 5th and 9th from it.
            Varga.D3 -> shift(sign, part * 4)

            // Saptamsha starts at the sign itself for odd signs, at the 7th for even ones.
            Varga.D7 -> if (isOdd(sign)) shift(sign, part) else shift(sign, 6 + part)

            // Navamsa counts onward from the first sign of the same element.
            Varga.D9 -> shift(elementStart(sign), part)

            // Dashamsha starts at the sign for odd signs, at the 9th for even ones.
            Varga.D10 -> if (isOdd(sign)) shift(sign, part) else shift(sign, 8 + part)

            // Dwadashamsha always counts on from the sign itself.
            Varga.D12 -> shift(sign, part)
        }
    }

    private fun isOdd(sign: ZodiacSign): Boolean = sign.index % 2 == 0

    private fun shift(sign: ZodiacSign, steps: Int): ZodiacSign =
        ZodiacSign.entries[((sign.index + steps) % 12 + 12) % 12]

    /**
     * The movable sign sharing this sign's element, where its navamsas begin.
     *
     * Equivalent to the classical statement of the rule — movable signs count from
     * themselves, fixed signs from the 9th, and dual signs from the 5th — but expressed as
     * a triplicity lookup, which is harder to get subtly wrong.
     *
     * Fire begins at Aries, earth at Capricorn, air at Libra, water at Cancer.
     */
    private fun elementStart(sign: ZodiacSign): ZodiacSign =
        ZodiacSign.entries[(12 - 3 * (sign.index % 4)) % 12]
}
