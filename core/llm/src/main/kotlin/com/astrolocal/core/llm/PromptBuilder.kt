package com.astrolocal.core.llm

import com.astrolocal.core.model.AstroSignal
import com.astrolocal.core.model.PredictionKind
import com.astrolocal.core.model.ReadingRequest
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Turns a [ReadingRequest] into a grounded prompt.
 *
 * The design constraint that shapes everything here: the model is 1–4B parameters. It cannot
 * reliably reason about astrological rules, do arithmetic, or hold a long context. So the
 * prompt gives it *finished conclusions* from Layer 1 and asks only for prose. Anything the
 * model has to work out for itself is a chance for it to invent something.
 */
class PromptBuilder(
    /** Signals beyond this are dropped; small models lose coherence on long prompts. */
    private val maxSignals: Int = 6,
) {

    private val dateFormat: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMMM yyyy").withZone(ZoneOffset.UTC)

    fun build(request: ReadingRequest, retrievedRules: List<String> = emptyList()): String {
        val signals = request.rankedSignals.take(maxSignals)

        return buildString {
            appendLine(systemInstruction())
            appendLine()

            if (retrievedRules.isNotEmpty()) {
                appendLine("Traditional interpretations for these placements:")
                retrievedRules.forEach { appendLine("- $it") }
                appendLine()
            }

            appendLine("Astrological factors for this period:")
            signals.forEach { appendLine("- ${signalLine(it)}") }
            appendLine()

            appendLine(
                "Period: ${dateFormat.format(request.window.start)} to " +
                    "${dateFormat.format(request.window.end)}",
            )
            appendLine("Focus: ${request.domain.displayName}")
            appendLine()

            if (request.history.isNotEmpty()) {
                appendLine("Earlier in this conversation:")
                request.history.takeLast(3).forEach { turn ->
                    appendLine("Person: ${turn.question}")
                    appendLine("You: ${turn.answer}")
                }
                appendLine()
            }

            // The question goes last, immediately before the instruction, so it is the most
            // recent thing in context — small models weight the tail of a prompt heavily.
            val question = request.question?.trim()
            if (!question.isNullOrEmpty()) {
                appendLine("The person now asked: \"$question\"")
                appendLine()
                val continuityNote = if (request.history.isNotEmpty()) {
                    " This may be a follow-up to the conversation above — read it in that " +
                        "light rather than as a fresh, unrelated question."
                } else {
                    ""
                }
                appendLine(
                    "Answer their question directly, in 3 to 5 sentences, using only the " +
                        "factors listed above.$continuityNote Do not restate the list. If the " +
                        "factors do not address the question, say so plainly rather than " +
                        "guessing.",
                )
            } else {
                appendLine(task(request))
            }
        }
    }

    /**
     * The instruction block is deliberately restrictive.
     *
     * "Only use the factors listed" is the load-bearing line: without it a small model will
     * happily add plausible-sounding placements that were never in the chart, which would make
     * every reading untraceable and the whole grounding approach pointless.
     */
    private fun systemInstruction(): String = """
        You are writing an astrology reading. Follow these rules exactly:
        - Only discuss the astrological factors listed below. Never mention a planet, sign,
          house, or aspect that does not appear in that list.
        - Do not invent dates, events, or placements.
        - Describe tendencies and themes, not certainties. Never predict deaths, medical
          diagnoses, pregnancies, or legal outcomes.
        - Write in second person, warm and plain. No headings, no bullet points, no emoji.
    """.trimIndent()

    private fun signalLine(signal: AstroSignal): String {
        val exact = signal.exactAt?.let { " (exact ${dateFormat.format(it)})" }.orEmpty()
        return "${signal.description}$exact"
    }

    private fun task(request: ReadingRequest): String {
        val length = when (request.kind) {
            PredictionKind.DAILY -> "2 to 3 sentences"
            PredictionKind.WEEKLY -> "one short paragraph"
            PredictionKind.MONTHLY -> "two short paragraphs"
            else -> "two to three short paragraphs"
        }
        return "Write a ${request.kind.displayName.lowercase()} reading of $length."
    }
}
