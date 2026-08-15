package com.astrolocal.core.model

/**
 * Settings that fully determine how a chart is computed. Two charts with the same
 * [BirthData] but different [ChartSettings] are legitimately different charts, so this
 * is part of the cache key when readings are stored.
 */
data class ChartSettings(
    val zodiac: Zodiac,
    val ayanamsa: Ayanamsa = Ayanamsa.DEFAULT,
    val houseSystem: HouseSystem,
    val nodeType: NodeType = NodeType.MEAN,
    val bodies: List<Body>,
) {
    companion object {
        val VEDIC = ChartSettings(
            zodiac = Zodiac.SIDEREAL,
            ayanamsa = Ayanamsa.LAHIRI,
            houseSystem = HouseSystem.WHOLE_SIGN,
            bodies = Body.VEDIC,
        )

        val WESTERN = ChartSettings(
            zodiac = Zodiac.TROPICAL,
            houseSystem = HouseSystem.PLACIDUS,
            bodies = Body.WESTERN,
        )
    }
}

/**
 * A fully computed chart — the output of Layer 1 and the *only* thing Layer 2 (the LLM)
 * is allowed to talk about. Keeping this a plain data class means every narrative the app
 * generates can be traced back to concrete numbers.
 */
data class Chart(
    val birthData: BirthData,
    val settings: ChartSettings,
    val positions: List<BodyPosition>,
    val houses: HouseCusps?,
    val ayanamsaDegrees: Double?,
) {
    private val byBody: Map<Body, BodyPosition> = positions.associateBy { it.body }

    operator fun get(body: Body): BodyPosition? = byBody[body]

    fun longitudeOf(body: Body): Double? = byBody[body]?.position?.longitudeDegrees

    /** Bodies sitting in a given house, empty when the chart has no house data. */
    fun bodiesInHouse(house: Int): List<BodyPosition> {
        require(house in 1..12) { "house must be 1..12, was $house" }
        return positions.filter { it.house == house }
    }

    val ascendantSign: ZodiacSign?
        get() = houses?.let { ZodiacSign.fromLongitude(it.ascendantDegrees) }

    /** Moon sign — the "rashi" most Vedic readings key off, as opposed to the Western Sun sign. */
    val moonSign: ZodiacSign?
        get() = longitudeOf(Body.MOON)?.let { ZodiacSign.fromLongitude(it) }

    val sunSign: ZodiacSign?
        get() = longitudeOf(Body.SUN)?.let { ZodiacSign.fromLongitude(it) }
}
