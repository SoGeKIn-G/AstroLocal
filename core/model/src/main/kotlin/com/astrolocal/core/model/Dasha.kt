package com.astrolocal.core.model

import java.time.Instant

/** Nesting depth of a dasha period. Most readings only need [MAHA] and [ANTAR]. */
enum class DashaLevel(val displayName: String) {
    MAHA("Mahadasha"),
    ANTAR("Antardasha"),
    PRATYANTAR("Pratyantardasha"),
    SOOKSHMA("Sookshma"),
    PRANA("Prana"),
    ;

    val next: DashaLevel? get() = entries.getOrNull(ordinal + 1)
}

/**
 * One planetary period in a dasha tree.
 *
 * This is the primary Vedic timing structure: it answers "what will happen *when*" by
 * dividing a life into ruler-governed spans. Sub-periods are computed lazily by the
 * vedic module rather than materialising all five levels at once.
 */
data class DashaPeriod(
    val lord: Body,
    val level: DashaLevel,
    val start: Instant,
    val end: Instant,
    val subPeriods: List<DashaPeriod> = emptyList(),
) {
    init {
        require(end.isAfter(start)) { "dasha period must end after it starts" }
    }

    fun contains(instant: Instant): Boolean =
        !instant.isBefore(start) && instant.isBefore(end)

    /** Walks the tree to find the active period chain at [instant], outermost first. */
    fun activeChain(instant: Instant): List<DashaPeriod> {
        if (!contains(instant)) return emptyList()
        val child = subPeriods.firstOrNull { it.contains(instant) }
        return listOf(this) + (child?.activeChain(instant) ?: emptyList())
    }
}
