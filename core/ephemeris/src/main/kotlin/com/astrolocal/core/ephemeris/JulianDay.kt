package com.astrolocal.core.ephemeris

import java.time.Instant

/**
 * Julian Day conversions. Every ephemeris implementation takes a Julian Day rather than a
 * calendar date, so this is the boundary between app time and astronomical time.
 */
object JulianDay {

    /** Julian Day number at the Unix epoch, 1970-01-01T00:00:00Z. */
    const val UNIX_EPOCH_JD: Double = 2440587.5

    const val SECONDS_PER_DAY: Double = 86_400.0

    /**
     * Converts an instant to Julian Day in **Universal Time**.
     *
     * Ephemerides that expect Terrestrial Time need Delta T added on top — see [deltaTSeconds].
     * Getting this wrong shifts positions by tens of arcseconds, which matters for the Moon
     * (it moves ~0.5°/hour) far more than for the outer planets.
     */
    fun fromInstant(instant: Instant): Double =
        UNIX_EPOCH_JD + instant.toEpochMilli() / (SECONDS_PER_DAY * 1000.0)

    fun toInstant(julianDay: Double): Instant =
        Instant.ofEpochMilli(((julianDay - UNIX_EPOCH_JD) * SECONDS_PER_DAY * 1000.0).toLong())

    /**
     * Approximate Delta T (TT − UT) in seconds, using the NASA/Espenak polynomial set.
     *
     * Only the 1900+ branches are implemented here because the app's supported birth-date
     * range starts in the 20th century; extend this before widening that range.
     */
    fun deltaTSeconds(year: Double): Double = when {
        year < 1900 -> error("Delta T before 1900 is not implemented; see docs/ephemeris.md")

        year < 1920 -> {
            val t = year - 1900
            -2.79 + 1.494119 * t - 0.0598939 * t * t + 0.0061966 * t * t * t -
                0.000197 * t * t * t * t
        }

        year < 1941 -> {
            val t = year - 1920
            21.20 + 0.84493 * t - 0.076100 * t * t + 0.0020936 * t * t * t
        }

        year < 1961 -> {
            val t = year - 1950
            29.07 + 0.407 * t - t * t / 233.0 + t * t * t / 2547.0
        }

        year < 1986 -> {
            val t = year - 1975
            45.45 + 1.067 * t - t * t / 260.0 - t * t * t / 718.0
        }

        year < 2005 -> {
            val t = year - 2000
            63.86 + 0.3345 * t - 0.060374 * t * t + 0.0017275 * t * t * t +
                0.000651814 * t * t * t * t + 0.00002373599 * t * t * t * t * t
        }

        year < 2050 -> {
            val t = year - 2000
            62.92 + 0.32217 * t + 0.005589 * t * t
        }

        else -> {
            val t = year - 1820
            -20.0 + 32.0 * (t / 100.0) * (t / 100.0) - 0.5628 * (2150.0 - year)
        }
    }
}
