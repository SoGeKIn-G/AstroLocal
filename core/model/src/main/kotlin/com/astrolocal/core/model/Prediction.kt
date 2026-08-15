package com.astrolocal.core.model

import java.time.Instant

/** The kinds of reading the app can produce, each backed by its own Layer 1 calculation. */
enum class PredictionKind(val displayName: String) {
    NATAL("Birth Chart"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
    DASHA("Life Periods"),
    COMPATIBILITY("Compatibility"),
    MUHURTA("Auspicious Timing"),
}

/** Life areas a reading can be scoped to. */
enum class LifeDomain(val displayName: String) {
    GENERAL("General"),
    CAREER("Career & Finance"),
    RELATIONSHIPS("Love & Relationships"),
    HEALTH("Health & Wellbeing"),
    FAMILY("Family & Home"),
    SPIRITUAL("Spiritual Growth"),
}

/** Half-open time range `[start, end)` a reading covers. */
data class TimeWindow(val start: Instant, val end: Instant) {
    init {
        require(end.isAfter(start)) { "window must end after it starts" }
    }
}

/**
 * A single factual astrological observation produced by Layer 1.
 *
 * This is the unit of grounding for the whole app. The LLM in `:core:llm` is given a list
 * of these and told to narrate *only* what they contain — so any claim in the output that
 * doesn't trace back to a signal is a hallucination and a bug.
 *
 * @param code stable machine identifier, e.g. `transit.saturn.square.natal_sun`
 * @param description plain-language statement of the fact, e.g. "Saturn squares natal Sun"
 * @param weight relative importance 0..1, used to rank which signals make it into the prompt
 * @param exactAt when the aspect/ingress perfects, if it has a distinct peak moment
 */
data class AstroSignal(
    val code: String,
    val description: String,
    val weight: Double,
    val bodies: List<Body> = emptyList(),
    val domains: Set<LifeDomain> = setOf(LifeDomain.GENERAL),
    val window: TimeWindow? = null,
    val exactAt: Instant? = null,
) {
    init {
        require(weight in 0.0..1.0) { "weight out of range: $weight" }
    }
}

/**
 * Everything Layer 2 receives. Deliberately contains no free text from the user and no
 * raw chart object — only the derived signals, so the prompt stays small enough for a
 * 1–4B on-device model to handle reliably.
 */
data class ReadingRequest(
    val kind: PredictionKind,
    val zodiac: Zodiac,
    val domain: LifeDomain,
    val window: TimeWindow,
    val signals: List<AstroSignal>,
    /**
     * The user's question, verbatim, when this reading answers one.
     *
     * Without it the model only sees derived facts and a topic label, so two different
     * questions about the same area of life produce nearly identical input — and identical
     * answers. Passing the question through is what lets the model actually respond to what
     * was asked rather than reciting the same placements.
     */
    val question: String? = null,
    /**
     * Prior exchanges in this conversation, oldest first.
     *
     * Without this each turn is answered in isolation, so a follow-up like "what about
     * finances" or "why is that" has nothing to attach to and the model treats it as a
     * fresh, unrelated question. A handful of recent turns is enough for continuity; the
     * caller is responsible for trimming so the prompt does not grow without bound.
     */
    val history: List<ConversationTurn> = emptyList(),
) {
    /** Highest-weight signals first — the prompt builder takes the top N of these. */
    val rankedSignals: List<AstroSignal> get() = signals.sortedByDescending { it.weight }
}

/** One prior question-and-answer pair, for prompts that need conversational continuity. */
data class ConversationTurn(val question: String, val answer: String)

/**
 * Generated narrative plus the signals it was grounded in, kept together so the UI can
 * show "why" behind any reading and so output can be audited during development.
 */
data class Reading(
    val request: ReadingRequest,
    val text: String,
    val generatedAt: Instant,
    val modelId: String,
)
