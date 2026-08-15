package com.astrolocal.core.model

/**
 * Celestial bodies and calculated points used across both systems.
 *
 * Vedic work uses the seven classical grahas plus the lunar nodes ([RAHU]/[KETU]);
 * Western work adds the outer planets and commonly [CHIRON]/[LILITH].
 */
enum class Body(val displayName: String) {
    SUN("Sun"),
    MOON("Moon"),
    MERCURY("Mercury"),
    VENUS("Venus"),
    MARS("Mars"),
    JUPITER("Jupiter"),
    SATURN("Saturn"),
    URANUS("Uranus"),
    NEPTUNE("Neptune"),
    PLUTO("Pluto"),

    /** North lunar node (mean or true depending on [com.astrolocal.core.model.NodeType]). */
    RAHU("Rahu"),

    /** South lunar node — always exactly 180° from [RAHU]. */
    KETU("Ketu"),

    CHIRON("Chiron"),
    LILITH("Lilith"),
    ;

    /** The seven visible bodies of classical astrology. */
    val isClassical: Boolean
        get() = this in CLASSICAL

    companion object {
        val CLASSICAL: Set<Body> = setOf(SUN, MOON, MERCURY, VENUS, MARS, JUPITER, SATURN)

        /** Grahas used in standard Vedic chart work. */
        val VEDIC: List<Body> = listOf(SUN, MOON, MERCURY, VENUS, MARS, JUPITER, SATURN, RAHU, KETU)

        /** Bodies used in standard Western chart work. */
        val WESTERN: List<Body> =
            listOf(SUN, MOON, MERCURY, VENUS, MARS, JUPITER, SATURN, URANUS, NEPTUNE, PLUTO)
    }
}

/** Whether lunar nodes are computed as the mean or the osculating ("true") node. */
enum class NodeType { MEAN, TRUE }
