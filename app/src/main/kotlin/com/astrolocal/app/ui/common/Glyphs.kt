package com.astrolocal.app.ui.common

import androidx.compose.ui.graphics.Color
import com.astrolocal.app.ui.theme.AstroColors
import com.astrolocal.core.model.Body
import com.astrolocal.core.model.ZodiacSign

/**
 * Astrological glyphs and colours.
 *
 * The traditional Unicode symbols are used rather than icons: they are what every printed
 * ephemeris and chart uses, so anyone who reads charts recognises them instantly, and they
 * scale to any size without assets.
 */
object Glyphs {

    fun of(body: Body): String = when (body) {
        Body.SUN -> "☉"
        Body.MOON -> "☽"
        Body.MERCURY -> "☿"
        Body.VENUS -> "♀"
        Body.MARS -> "♂"
        Body.JUPITER -> "♃"
        Body.SATURN -> "♄"
        Body.URANUS -> "♅"
        Body.NEPTUNE -> "♆"
        Body.PLUTO -> "♇"
        Body.RAHU -> "☊"
        Body.KETU -> "☋"
        Body.CHIRON -> "⚷"
        Body.LILITH -> "⚸"
    }

    fun of(sign: ZodiacSign): String = when (sign) {
        ZodiacSign.ARIES -> "♈"
        ZodiacSign.TAURUS -> "♉"
        ZodiacSign.GEMINI -> "♊"
        ZodiacSign.CANCER -> "♋"
        ZodiacSign.LEO -> "♌"
        ZodiacSign.VIRGO -> "♍"
        ZodiacSign.LIBRA -> "♎"
        ZodiacSign.SCORPIO -> "♏"
        ZodiacSign.SAGITTARIUS -> "♐"
        ZodiacSign.CAPRICORN -> "♑"
        ZodiacSign.AQUARIUS -> "♒"
        ZodiacSign.PISCES -> "♓"
    }

    /** Short Vedic abbreviation, used where a wheel is too tight for a full name. */
    fun shortName(body: Body): String = when (body) {
        Body.SUN -> "Su"
        Body.MOON -> "Mo"
        Body.MERCURY -> "Me"
        Body.VENUS -> "Ve"
        Body.MARS -> "Ma"
        Body.JUPITER -> "Ju"
        Body.SATURN -> "Sa"
        Body.URANUS -> "Ur"
        Body.NEPTUNE -> "Ne"
        Body.PLUTO -> "Pl"
        Body.RAHU -> "Ra"
        Body.KETU -> "Ke"
        Body.CHIRON -> "Ch"
        Body.LILITH -> "Li"
    }

    /**
     * Colour per body, chosen so the wheel stays readable rather than to match tradition
     * exactly: luminaries warm, benefics cool, malefics red-shifted.
     */
    fun color(body: Body): Color = when (body) {
        Body.SUN -> AstroColors.Gold
        Body.MOON -> Color(0xFFC9CEDE)
        Body.MERCURY -> AstroColors.Teal
        Body.VENUS -> Color(0xFFE79FC4)
        Body.MARS -> Color(0xFFE0563B)
        Body.JUPITER -> Color(0xFFE8B84B)
        Body.SATURN -> Color(0xFF7F86B0)
        Body.URANUS -> Color(0xFF62C5D8)
        Body.NEPTUNE -> Color(0xFF6A8FE0)
        Body.PLUTO -> Color(0xFF9E7BB5)
        Body.RAHU -> Color(0xFF8E7CC3)
        Body.KETU -> Color(0xFFB08968)
        else -> AstroColors.Muted
    }

    /** Element colour, used for sign backgrounds in the wheel. */
    fun elementColor(sign: ZodiacSign): Color = when (sign.element) {
        com.astrolocal.core.model.Element.FIRE -> Color(0xFFE0563B)
        com.astrolocal.core.model.Element.EARTH -> Color(0xFF6E9E5C)
        com.astrolocal.core.model.Element.AIR -> Color(0xFF62A8D8)
        com.astrolocal.core.model.Element.WATER -> Color(0xFF6A7FE0)
    }

    /** Formats a longitude as the degrees-and-minutes-within-sign form charts always use. */
    fun formatPosition(longitude: Double): String {
        val normalised = ((longitude % 360.0) + 360.0) % 360.0
        val sign = ZodiacSign.fromLongitude(normalised)
        val degreesInSign = normalised % 30.0
        val degrees = degreesInSign.toInt()
        val minutes = ((degreesInSign - degrees) * 60).toInt()
        return "%d°%02d' %s".format(degrees, minutes, of(sign))
    }

    fun formatDegreeMinute(longitude: Double): String {
        val normalised = ((longitude % 360.0) + 360.0) % 360.0
        val degreesInSign = normalised % 30.0
        val degrees = degreesInSign.toInt()
        val minutes = ((degreesInSign - degrees) * 60).toInt()
        return "%d°%02d'".format(degrees, minutes)
    }
}
