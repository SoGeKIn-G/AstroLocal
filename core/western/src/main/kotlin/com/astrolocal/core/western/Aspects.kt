package com.astrolocal.core.western

import com.astrolocal.core.model.Aspect
import com.astrolocal.core.model.AspectType
import com.astrolocal.core.model.Body
import com.astrolocal.core.model.BodyPosition
import com.astrolocal.core.model.Chart
import kotlin.math.abs

/** Aspect detection between chart positions. */
object Aspects {

    /**
     * Shortest angular separation between two ecliptic longitudes, always 0..180.
     *
     * Working with the shortest arc is what lets a single orb check cover both directions
     * of an aspect without special-casing the wrap at 0° Aries.
     */
    fun separation(longitudeA: Double, longitudeB: Double): Double {
        val diff = abs(((longitudeA - longitudeB) % 360.0 + 360.0) % 360.0)
        return if (diff > 180.0) 360.0 - diff else diff
    }

    /**
     * The aspect formed between two bodies, or null if none is within orb.
     *
     * When several aspect types are within orb the tightest one wins — in practice they
     * cannot overlap with default orbs, but custom orb factors can make them.
     */
    fun between(
        from: BodyPosition,
        to: BodyPosition,
        types: List<AspectType> = AspectType.MAJOR,
        orbFactor: Double = 1.0,
    ): Aspect? {
        val separation = separation(
            from.position.longitudeDegrees,
            to.position.longitudeDegrees,
        )

        val match = types
            .map { it to abs(separation - it.exactAngleDegrees) }
            .filter { (type, orb) -> orb <= type.defaultOrbDegrees * orbFactor }
            .minByOrNull { it.second }
            ?: return null

        val (type, orb) = match

        return Aspect(
            from = from.body,
            to = to.body,
            type = type,
            orbDegrees = orb,
            isApplying = isApplying(from, to, type),
        )
    }

    /**
     * True when the separation is still closing toward exactness.
     *
     * Applying aspects are traditionally read as "still building", separating ones as
     * "already played out", so this flag changes the tense of the generated narrative.
     * Determined by nudging both bodies forward by their daily speeds and checking whether
     * the orb shrank.
     */
    private fun isApplying(from: BodyPosition, to: BodyPosition, type: AspectType): Boolean {
        val step = 0.01 // days
        val currentOrb = abs(
            separation(from.position.longitudeDegrees, to.position.longitudeDegrees) -
                type.exactAngleDegrees,
        )
        val futureOrb = abs(
            separation(
                from.position.longitudeDegrees + from.position.longitudeSpeedDegPerDay * step,
                to.position.longitudeDegrees + to.position.longitudeSpeedDegPerDay * step,
            ) - type.exactAngleDegrees,
        )
        return futureOrb < currentOrb
    }

    /** Every aspect within a single chart, each pair reported once. */
    fun within(
        chart: Chart,
        types: List<AspectType> = AspectType.MAJOR,
        orbFactor: Double = 1.0,
    ): List<Aspect> {
        val positions = chart.positions
        val result = mutableListOf<Aspect>()

        for (i in positions.indices) {
            for (j in i + 1 until positions.size) {
                // Rahu and Ketu are always exactly opposite, so the aspect between them
                // carries no information and would clutter every reading.
                if (isNodalPair(positions[i].body, positions[j].body)) continue

                between(positions[i], positions[j], types, orbFactor)?.let(result::add)
            }
        }

        return result.sortedBy { it.orbDegrees }
    }

    /** Aspects from transiting positions to a natal chart. */
    fun betweenCharts(
        transiting: List<BodyPosition>,
        natal: List<BodyPosition>,
        types: List<AspectType> = AspectType.MAJOR,
        orbFactor: Double = 1.0,
    ): List<Aspect> = buildList {
        for (t in transiting) {
            for (n in natal) {
                between(t, n, types, orbFactor)?.let(::add)
            }
        }
    }.sortedBy { it.orbDegrees }

    private fun isNodalPair(a: Body, b: Body): Boolean =
        (a == Body.RAHU && b == Body.KETU) || (a == Body.KETU && b == Body.RAHU)
}
