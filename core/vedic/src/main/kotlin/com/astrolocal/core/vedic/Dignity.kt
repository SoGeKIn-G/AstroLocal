package com.astrolocal.core.vedic

import com.astrolocal.core.model.Body
import com.astrolocal.core.model.ZodiacSign

/** How well placed a graha is in the sign it occupies. */
enum class DignityState(val displayName: String, val score: Int) {
    EXALTED("Exalted", 5),
    MOOLATRIKONA("Moolatrikona", 4),
    OWN_SIGN("Own sign", 3),
    FRIEND("Friendly sign", 2),
    NEUTRAL("Neutral sign", 1),
    ENEMY("Enemy sign", 0),
    DEBILITATED("Debilitated", -1),
}

/**
 * Classical dignity of the grahas.
 *
 * Dignity is the main lever on how a placement is read: the same planet in the same house
 * means something close to the opposite depending on whether it is exalted or debilitated,
 * so this feeds directly into the weight a signal carries.
 */
object Dignity {

    /** Sign of exaltation, with the exact degree at which exaltation is strongest. */
    private val EXALTATION: Map<Body, Pair<ZodiacSign, Double>> = mapOf(
        Body.SUN to (ZodiacSign.ARIES to 10.0),
        Body.MOON to (ZodiacSign.TAURUS to 3.0),
        Body.MARS to (ZodiacSign.CAPRICORN to 28.0),
        Body.MERCURY to (ZodiacSign.VIRGO to 15.0),
        Body.JUPITER to (ZodiacSign.CANCER to 5.0),
        Body.VENUS to (ZodiacSign.PISCES to 27.0),
        Body.SATURN to (ZodiacSign.LIBRA to 20.0),
        Body.RAHU to (ZodiacSign.TAURUS to 20.0),
        Body.KETU to (ZodiacSign.SCORPIO to 20.0),
    )

    /** Debilitation is always the sign opposite exaltation. */
    private val DEBILITATION: Map<Body, ZodiacSign> = EXALTATION.mapValues { (_, value) ->
        ZodiacSign.entries[(value.first.index + 6) % 12]
    }

    private val OWN_SIGNS: Map<Body, Set<ZodiacSign>> = mapOf(
        Body.SUN to setOf(ZodiacSign.LEO),
        Body.MOON to setOf(ZodiacSign.CANCER),
        Body.MARS to setOf(ZodiacSign.ARIES, ZodiacSign.SCORPIO),
        Body.MERCURY to setOf(ZodiacSign.GEMINI, ZodiacSign.VIRGO),
        Body.JUPITER to setOf(ZodiacSign.SAGITTARIUS, ZodiacSign.PISCES),
        Body.VENUS to setOf(ZodiacSign.TAURUS, ZodiacSign.LIBRA),
        Body.SATURN to setOf(ZodiacSign.CAPRICORN, ZodiacSign.AQUARIUS),
    )

    /** Moolatrikona sign with the degree range where it applies. */
    private val MOOLATRIKONA: Map<Body, Triple<ZodiacSign, Double, Double>> = mapOf(
        Body.SUN to Triple(ZodiacSign.LEO, 0.0, 20.0),
        Body.MOON to Triple(ZodiacSign.TAURUS, 3.0, 30.0),
        Body.MARS to Triple(ZodiacSign.ARIES, 0.0, 12.0),
        Body.MERCURY to Triple(ZodiacSign.VIRGO, 15.0, 20.0),
        Body.JUPITER to Triple(ZodiacSign.SAGITTARIUS, 0.0, 10.0),
        Body.VENUS to Triple(ZodiacSign.LIBRA, 0.0, 15.0),
        Body.SATURN to Triple(ZodiacSign.AQUARIUS, 0.0, 20.0),
    )

    /** Natural friendships between the grahas. */
    private val FRIENDS: Map<Body, Set<Body>> = mapOf(
        Body.SUN to setOf(Body.MOON, Body.MARS, Body.JUPITER),
        Body.MOON to setOf(Body.SUN, Body.MERCURY),
        Body.MARS to setOf(Body.SUN, Body.MOON, Body.JUPITER),
        Body.MERCURY to setOf(Body.SUN, Body.VENUS),
        Body.JUPITER to setOf(Body.SUN, Body.MOON, Body.MARS),
        Body.VENUS to setOf(Body.MERCURY, Body.SATURN),
        Body.SATURN to setOf(Body.MERCURY, Body.VENUS),
    )

    private val ENEMIES: Map<Body, Set<Body>> = mapOf(
        Body.SUN to setOf(Body.VENUS, Body.SATURN),
        Body.MOON to emptySet(),
        Body.MARS to setOf(Body.MERCURY),
        Body.MERCURY to setOf(Body.MOON),
        Body.JUPITER to setOf(Body.MERCURY, Body.VENUS),
        Body.VENUS to setOf(Body.SUN, Body.MOON),
        Body.SATURN to setOf(Body.SUN, Body.MOON, Body.MARS),
    )

    fun of(body: Body, siderealLongitude: Double): DignityState {
        val sign = ZodiacSign.fromLongitude(siderealLongitude)
        val degreeInSign = ((siderealLongitude % 30.0) + 30.0) % 30.0

        EXALTATION[body]?.let { (exaltSign, _) ->
            if (sign == exaltSign) return DignityState.EXALTED
        }
        DEBILITATION[body]?.let { debilSign ->
            if (sign == debilSign) return DignityState.DEBILITATED
        }
        MOOLATRIKONA[body]?.let { (mtSign, start, end) ->
            if (sign == mtSign && degreeInSign >= start && degreeInSign < end) {
                return DignityState.MOOLATRIKONA
            }
        }
        if (OWN_SIGNS[body]?.contains(sign) == true) return DignityState.OWN_SIGN

        val lord = sign.ruler
        return when {
            FRIENDS[body]?.contains(lord) == true -> DignityState.FRIEND
            ENEMIES[body]?.contains(lord) == true -> DignityState.ENEMY
            else -> DignityState.NEUTRAL
        }
    }

    /** Sign a graha rules; the nodes rule nothing. */
    fun signsRuledBy(body: Body): Set<ZodiacSign> = OWN_SIGNS[body].orEmpty()

    fun exaltationSign(body: Body): ZodiacSign? = EXALTATION[body]?.first

    fun debilitationSign(body: Body): ZodiacSign? = DEBILITATION[body]

    /**
     * Whether a graha is combust — too close to the Sun to act freely.
     *
     * Orbs follow classical practice and differ per graha; the Moon's is widest because it
     * moves fastest.
     */
    fun isCombust(body: Body, longitude: Double, sunLongitude: Double): Boolean {
        val orb = when (body) {
            Body.MOON -> 12.0
            Body.MARS -> 17.0
            Body.MERCURY -> 14.0
            Body.JUPITER -> 11.0
            Body.VENUS -> 10.0
            Body.SATURN -> 15.0
            else -> return false
        }
        val separation = kotlin.math.abs(((longitude - sunLongitude + 540.0) % 360.0) - 180.0)
        return separation < orb
    }
}
