package com.astrolocal.core.vedic

import com.astrolocal.core.model.Body
import com.astrolocal.core.model.Nakshatra
import com.astrolocal.core.model.ZodiacSign

/** One of the eight koots, with the points earned out of its maximum. */
data class KootScore(
    val name: String,
    val earned: Double,
    val maximum: Double,
    val explanation: String,
)

/** Full Guna Milan result out of 36 points. */
data class MatchResult(
    val koots: List<KootScore>,
    val totalEarned: Double,
    val mangalCompatible: Boolean,
    val verdict: String,
) {
    val maximumPossible: Double = 36.0
    val percentage: Double get() = totalEarned / maximumPossible * 100.0
}

/**
 * Ashtakoot Guna Milan — the eight-fold compatibility scoring used across North India.
 *
 * Both charts are reduced to their Moon nakshatra and Moon sign, and eight factors are
 * scored against each other for a total of 36. This is the single most requested feature in
 * Indian astrology apps, so it is implemented in full rather than approximated.
 *
 * The scoring tables below are the standard ones; where schools differ the more common
 * variant is used.
 */
object Ashtakoot {

    // --- Varna: social-spiritual grouping, from the Moon sign's element. 1 point. ---

    private fun varnaRank(sign: ZodiacSign): Int = when (sign) {
        ZodiacSign.CANCER, ZodiacSign.SCORPIO, ZodiacSign.PISCES -> 4 // Brahmin
        ZodiacSign.ARIES, ZodiacSign.LEO, ZodiacSign.SAGITTARIUS -> 3 // Kshatriya
        ZodiacSign.TAURUS, ZodiacSign.VIRGO, ZodiacSign.CAPRICORN -> 2 // Vaishya
        else -> 1 // Shudra
    }

    // --- Vashya: mutual influence, from Moon sign groups. 2 points. ---

    private fun vashyaGroup(sign: ZodiacSign): String = when (sign) {
        ZodiacSign.ARIES, ZodiacSign.TAURUS, ZodiacSign.CAPRICORN -> "quadruped"
        ZodiacSign.GEMINI, ZodiacSign.VIRGO, ZodiacSign.LIBRA, ZodiacSign.AQUARIUS -> "human"
        ZodiacSign.CANCER, ZodiacSign.PISCES -> "water"
        ZodiacSign.SAGITTARIUS -> "human"
        ZodiacSign.LEO -> "wild"
        ZodiacSign.SCORPIO -> "insect"
    }

    // --- Yoni: the animal symbol of each nakshatra. 4 points. ---

    private val YONI: Array<String> = arrayOf(
        "horse", "elephant", "sheep", "serpent", "serpent", "dog", "cat", "sheep", "cat",
        "rat", "rat", "cow", "buffalo", "tiger", "buffalo", "tiger", "deer", "deer",
        "dog", "monkey", "mongoose", "monkey", "lion", "horse", "lion", "cow", "elephant",
    )

    /** Pairs read as natural enemies; a shared yoni scores full marks. */
    private val YONI_ENEMIES: Set<Set<String>> = setOf(
        setOf("cow", "tiger"), setOf("elephant", "lion"), setOf("horse", "buffalo"),
        setOf("dog", "deer"), setOf("serpent", "mongoose"), setOf("cat", "rat"),
        setOf("monkey", "sheep"), setOf("lion", "elephant"),
    )

    // --- Gana: temperament. 6 points. ---

    private val GANA: Array<String> = arrayOf(
        "deva", "manushya", "rakshasa", "manushya", "deva", "manushya", "deva", "deva",
        "rakshasa", "rakshasa", "manushya", "manushya", "deva", "rakshasa", "deva",
        "rakshasa", "deva", "rakshasa", "rakshasa", "manushya", "manushya", "deva",
        "rakshasa", "rakshasa", "manushya", "manushya", "deva",
    )

    // --- Nadi: constitutional type. 8 points, the heaviest single koot. ---

    private val NADI: Array<String> = arrayOf(
        "aadi", "madhya", "antya", "antya", "madhya", "aadi", "aadi", "madhya", "antya",
        "antya", "madhya", "aadi", "aadi", "madhya", "antya", "antya", "madhya", "aadi",
        "aadi", "madhya", "antya", "antya", "madhya", "aadi", "aadi", "madhya", "antya",
    )

    fun match(
        groomMoonLongitude: Double,
        brideMoonLongitude: Double,
        groomMangalDosha: Boolean = false,
        brideMangalDosha: Boolean = false,
    ): MatchResult {
        val groomNakshatra = Nakshatra.fromSiderealLongitude(groomMoonLongitude)
        val brideNakshatra = Nakshatra.fromSiderealLongitude(brideMoonLongitude)
        val groomSign = ZodiacSign.fromLongitude(groomMoonLongitude)
        val brideSign = ZodiacSign.fromLongitude(brideMoonLongitude)

        val koots = listOf(
            varna(groomSign, brideSign),
            vashya(groomSign, brideSign),
            tara(groomNakshatra, brideNakshatra),
            yoni(groomNakshatra, brideNakshatra),
            grahaMaitri(groomSign, brideSign),
            gana(groomNakshatra, brideNakshatra),
            bhakoot(groomSign, brideSign),
            nadi(groomNakshatra, brideNakshatra),
        )

        val total = koots.sumOf { it.earned }

        // Mangal Dosha is judged separately from the 36 points: two afflicted charts are
        // held to cancel each other, one afflicted chart is the traditional concern.
        val mangalCompatible = groomMangalDosha == brideMangalDosha

        return MatchResult(
            koots = koots,
            totalEarned = total,
            mangalCompatible = mangalCompatible,
            verdict = verdict(total, mangalCompatible),
        )
    }

    private fun varna(groom: ZodiacSign, bride: ZodiacSign): KootScore {
        val earned = if (varnaRank(groom) >= varnaRank(bride)) 1.0 else 0.0
        return KootScore(
            "Varna", earned, 1.0,
            if (earned > 0) "Work and temperament align." else "Traditionally mismatched, but the lightest of the eight factors.",
        )
    }

    private fun vashya(groom: ZodiacSign, bride: ZodiacSign): KootScore {
        val g = vashyaGroup(groom)
        val b = vashyaGroup(bride)
        val earned = when {
            g == b -> 2.0
            (g == "human" && b == "quadruped") || (g == "quadruped" && b == "human") -> 1.0
            g == "wild" || b == "wild" -> 0.0
            else -> 0.5
        }
        return KootScore("Vashya", earned, 2.0, "Mutual influence and give-and-take between the two.")
    }

    /**
     * Tara: counting nakshatras in both directions, with the 3rd, 5th and 7th positions
     * read as inauspicious.
     */
    private fun tara(groom: Nakshatra, bride: Nakshatra): KootScore {
        fun favourable(from: Nakshatra, to: Nakshatra): Boolean {
            val count = ((to.index - from.index + 27) % 27) + 1
            return (count % 9) !in setOf(3, 5, 7)
        }

        val forward = favourable(bride, groom)
        val reverse = favourable(groom, bride)
        val earned = when {
            forward && reverse -> 3.0
            forward || reverse -> 1.5
            else -> 0.0
        }
        return KootScore("Tara", earned, 3.0, "Mutual wellbeing and fortune.")
    }

    private fun yoni(groom: Nakshatra, bride: Nakshatra): KootScore {
        val g = YONI[groom.index]
        val b = YONI[bride.index]
        val earned = when {
            g == b -> 4.0
            setOf(g, b) in YONI_ENEMIES -> 0.0
            else -> 2.0
        }
        return KootScore(
            "Yoni", earned, 4.0,
            "Physical and instinctive compatibility ($g / $b).",
        )
    }

    /** Graha Maitri: friendship between the lords of the two Moon signs. */
    private fun grahaMaitri(groom: ZodiacSign, bride: ZodiacSign): KootScore {
        val lordG = groom.ruler
        val lordB = bride.ruler

        val earned = when {
            lordG == lordB -> 5.0
            areFriends(lordG, lordB) && areFriends(lordB, lordG) -> 5.0
            areFriends(lordG, lordB) || areFriends(lordB, lordG) -> 3.0
            areEnemies(lordG, lordB) && areEnemies(lordB, lordG) -> 0.0
            areEnemies(lordG, lordB) || areEnemies(lordB, lordG) -> 1.0
            else -> 4.0
        }
        return KootScore(
            "Graha Maitri", earned, 5.0,
            "Mental and temperamental affinity (${lordG.displayName} / ${lordB.displayName}).",
        )
    }

    private fun gana(groom: Nakshatra, bride: Nakshatra): KootScore {
        val g = GANA[groom.index]
        val b = GANA[bride.index]
        val earned = when {
            g == b -> 6.0
            g == "deva" && b == "manushya" -> 5.0
            g == "manushya" && b == "deva" -> 6.0
            g == "rakshasa" && b == "manushya" -> 0.0
            g == "manushya" && b == "rakshasa" -> 1.0
            else -> 0.0
        }
        return KootScore("Gana", earned, 6.0, "Temperament and outlook ($g / $b).")
    }

    /**
     * Bhakoot: the distance between Moon signs. The 6-8, 9-5 and 12-2 axes are the
     * classical objections.
     */
    private fun bhakoot(groom: ZodiacSign, bride: ZodiacSign): KootScore {
        val forward = ((groom.index - bride.index + 12) % 12) + 1
        val reverse = ((bride.index - groom.index + 12) % 12) + 1
        val pair = setOf(forward, reverse)

        val blocked = pair == setOf(6, 8) || pair == setOf(9, 5) || pair == setOf(12, 2)
        return KootScore(
            "Bhakoot", if (blocked) 0.0 else 7.0, 7.0,
            if (blocked) {
                "The Moon signs sit on a $forward-$reverse axis, the classical objection."
            } else {
                "Moon signs are well placed relative to each other."
            },
        )
    }

    /**
     * Nadi: the heaviest koot. A shared nadi scores zero and is the most serious single
     * objection in the whole system.
     */
    private fun nadi(groom: Nakshatra, bride: Nakshatra): KootScore {
        val g = NADI[groom.index]
        val b = NADI[bride.index]
        val same = g == b
        return KootScore(
            "Nadi", if (same) 0.0 else 8.0, 8.0,
            if (same) {
                "Both share $g nadi — the most serious single objection in Guna Milan, " +
                    "though it is held to be cancelled when the Moon signs or nakshatra lords differ."
            } else {
                "Different nadi ($g / $b), which is what this factor asks for."
            },
        )
    }

    private fun areFriends(a: Body, b: Body): Boolean = FRIENDSHIP[a]?.contains(b) == true

    private fun areEnemies(a: Body, b: Body): Boolean = ENMITY[a]?.contains(b) == true

    private val FRIENDSHIP: Map<Body, Set<Body>> = mapOf(
        Body.SUN to setOf(Body.MOON, Body.MARS, Body.JUPITER),
        Body.MOON to setOf(Body.SUN, Body.MERCURY),
        Body.MARS to setOf(Body.SUN, Body.MOON, Body.JUPITER),
        Body.MERCURY to setOf(Body.SUN, Body.VENUS),
        Body.JUPITER to setOf(Body.SUN, Body.MOON, Body.MARS),
        Body.VENUS to setOf(Body.MERCURY, Body.SATURN),
        Body.SATURN to setOf(Body.MERCURY, Body.VENUS),
    )

    private val ENMITY: Map<Body, Set<Body>> = mapOf(
        Body.SUN to setOf(Body.VENUS, Body.SATURN),
        Body.MOON to emptySet(),
        Body.MARS to setOf(Body.MERCURY),
        Body.MERCURY to setOf(Body.MOON),
        Body.JUPITER to setOf(Body.MERCURY, Body.VENUS),
        Body.VENUS to setOf(Body.SUN, Body.MOON),
        Body.SATURN to setOf(Body.SUN, Body.MOON, Body.MARS),
    )

    private fun verdict(total: Double, mangalCompatible: Boolean): String = when {
        total >= 32 -> "Excellent match on the traditional scoring."
        total >= 25 -> "A strong match by conventional standards."
        total >= 18 -> "Acceptable — 18 is the usual threshold for a recommended match."
        else -> "Below the conventional 18-point threshold."
    } + if (!mangalCompatible) {
        " Note that only one chart carries Mangal Dosha, which traditional matching treats " +
            "as a separate concern from the guna count."
    } else {
        ""
    }
}
