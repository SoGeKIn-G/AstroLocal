package com.astrolocal.core.model

import kotlin.math.abs

/**
 * Western aspect types with their exact angular separations.
 *
 * Note this is the *Western* aspect model. Vedic drishti works differently (whole-sign,
 * asymmetric, planet-specific) and lives in the `:core:vedic` module rather than here.
 */
enum class AspectType(
    val displayName: String,
    val exactAngleDegrees: Double,
    val defaultOrbDegrees: Double,
    val isMajor: Boolean,
) {
    CONJUNCTION("Conjunction", 0.0, 8.0, isMajor = true),
    SEXTILE("Sextile", 60.0, 4.0, isMajor = true),
    SQUARE("Square", 90.0, 7.0, isMajor = true),
    TRINE("Trine", 120.0, 8.0, isMajor = true),
    OPPOSITION("Opposition", 180.0, 8.0, isMajor = true),
    SEMISEXTILE("Semisextile", 30.0, 2.0, isMajor = false),
    SEMISQUARE("Semisquare", 45.0, 2.0, isMajor = false),
    SESQUIQUADRATE("Sesquiquadrate", 135.0, 2.0, isMajor = false),
    QUINCUNX("Quincunx", 150.0, 3.0, isMajor = false),
    ;

    companion object {
        val MAJOR: List<AspectType> = entries.filter { it.isMajor }
    }
}

/**
 * An aspect found between two bodies.
 *
 * @param orbDegrees how far from exact the aspect is — smaller means stronger
 * @param isApplying true when the faster body is still moving toward exactness
 */
data class Aspect(
    val from: Body,
    val to: Body,
    val type: AspectType,
    val orbDegrees: Double,
    val isApplying: Boolean,
) {
    /** 1.0 at exact, falling to 0.0 at the edge of the orb. */
    val strength: Double
        get() = (1.0 - abs(orbDegrees) / type.defaultOrbDegrees).coerceIn(0.0, 1.0)
}
