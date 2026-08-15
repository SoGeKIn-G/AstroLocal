package com.astrolocal.core.llm

import com.astrolocal.core.model.LifeDomain
import com.astrolocal.core.model.PredictionKind
import com.astrolocal.core.model.ReadingRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** Produces reading text from a request. */
interface Narrator {
    val id: String
    fun narrate(request: ReadingRequest): Flow<String>
}

/**
 * Retrieval over the bundled corpus of classical interpretation rules.
 *
 * Grounding the model in retrieved rule text keeps output traceable to a tradition rather
 * than to the model's own priors about astrology, which are a blur of whatever was on the
 * internet.
 */
interface RuleIndex {
    suspend fun lookup(signalCodes: List<String>, limit: Int = 5): List<String>
}

object EmptyRuleIndex : RuleIndex {
    override suspend fun lookup(signalCodes: List<String>, limit: Int): List<String> = emptyList()
}

/**
 * Reading generation without a model.
 *
 * This is not a stopgap — it is what most users will actually see, because a 0.5GB model
 * download is a big ask and many devices cannot spare the RAM. So it is written to read like
 * prose rather than like a data dump: it opens on the strongest factor, connects the rest
 * with varied joins, and closes on something actionable.
 *
 * Text is emitted a few words at a time so the UI streams identically whether or not a model
 * is doing the work.
 */
class TemplateNarrator : Narrator {

    override val id: String = "template-v2"

    // Signals arrive as complete, capitalised sentences ("Jupiter Mahadasha is running"), so
    // every connective has to sit *before* a full clause. Templates of the form
    // "the main influence is {s}" produce "is Jupiter Mahadasha is running", and for the same
    // reason nothing here lowercases a signal — they all begin with a proper noun.
    private val openers = mapOf(
        LifeDomain.GENERAL to "The clearest signal right now:",
        LifeDomain.CAREER to "For work and money, start here:",
        LifeDomain.RELATIONSHIPS to "In matters of the heart:",
        LifeDomain.HEALTH to "For wellbeing, what stands out:",
        LifeDomain.FAMILY to "Around home and family:",
        LifeDomain.SPIRITUAL to "On the inner side of things:",
    )

    private val joins = listOf(
        "Running alongside that,",
        "Supporting it,",
        "Also in play,",
        "Adding to the picture,",
    )

    private val closers = mapOf(
        LifeDomain.GENERAL to "Take the day as it comes rather than forcing a decision.",
        LifeDomain.CAREER to "Steady, visible effort will read better than a bold move today.",
        LifeDomain.RELATIONSHIPS to "Say the thing plainly; ambiguity is what costs you here.",
        LifeDomain.HEALTH to "Rest is not wasted time in a period like this.",
        LifeDomain.FAMILY to "A small gesture at home goes further than a grand one.",
        LifeDomain.SPIRITUAL to "Give the quiet an hour and it will give something back.",
    )

    override fun narrate(request: ReadingRequest): Flow<String> = flow {
        val signals = request.rankedSignals.take(if (request.kind == PredictionKind.DAILY) 3 else 5)

        if (signals.isEmpty()) {
            emitStreaming(
                "Nothing stands out strongly in this period. Quiet stretches are normal — " +
                    "the chart is not always making a point.",
            )
            return@flow
        }

        val text = buildString {
            append(openers[request.domain] ?: openers.getValue(LifeDomain.GENERAL))
            append(' ')
            append(signals.first().description.trimEnd('.'))
            append(". ")

            signals.drop(1).forEachIndexed { index, signal ->
                append(joins[index % joins.size])
                append(' ')
                append(signal.description.trimEnd('.'))
                append(". ")
            }

            append(closers[request.domain] ?: closers.getValue(LifeDomain.GENERAL))
        }

        emitStreaming(text)
    }

    /** Streams in word groups so the reading appears progressively, like model output. */
    private suspend fun kotlinx.coroutines.flow.FlowCollector<String>.emitStreaming(text: String) {
        val words = text.split(' ')
        val builder = StringBuilder()
        words.forEachIndexed { index, word ->
            builder.append(word)
            if (index < words.lastIndex) builder.append(' ')
            if (index % 3 == 0 || index == words.lastIndex) {
                emit(builder.toString())
                delay(28)
            }
        }
    }
}

/**
 * Reading generation backed by the on-device model.
 *
 * Emits cumulative text rather than individual tokens so the UI can bind it straight to a
 * Text composable without accumulating state itself.
 */
class LlmNarrator(
    private val model: LanguageModel,
    private val promptBuilder: PromptBuilder = PromptBuilder(),
    private val ruleIndex: RuleIndex = EmptyRuleIndex,
) : Narrator {

    override val id: String get() = model.spec.id

    override fun narrate(request: ReadingRequest): Flow<String> = flow {
        val rules = ruleIndex.lookup(request.rankedSignals.map { it.code })
        val prompt = promptBuilder.build(request, rules)

        val accumulated = StringBuilder()
        emitAll(
            model.generate(prompt).map { token ->
                accumulated.append(token)
                // Models sometimes emit their own turn markers as literal text; showing
                // "<end_of_turn>" to a user reads as a bug.
                accumulated.toString().stripTurnMarkers()
            },
        )
    }
}

/**
 * Uses the on-device model when one is installed and healthy, and the template narrator
 * otherwise.
 *
 * The fallback is inside the flow rather than only at selection time: a model can be present
 * but fail to load on a low-memory device, and the user should get a reading either way
 * instead of an error.
 */
class AdaptiveNarrator(
    private val llm: LlmNarrator,
    private val template: TemplateNarrator,
    private val isModelReady: () -> Boolean,
) : Narrator {

    override val id: String get() = if (isModelReady()) llm.id else template.id

    override fun narrate(request: ReadingRequest): Flow<String> = flow {
        if (!isModelReady()) {
            emitAll(template.narrate(request))
            return@flow
        }
        emitAll(
            llm.narrate(request).catch {
                // Inference failed mid-stream; restart cleanly from the template so the
                // user never sees a half-written sentence stop dead.
                emitAll(template.narrate(request))
            },
        )
    }
}

/**
 * Removes chat turn markers a model may echo into its own output.
 *
 * Different families use different tokens, and a build that was converted without a stop
 * token configured will happily print them. Stripping is cheap insurance against showing
 * scaffolding to a user.
 */
private fun String.stripTurnMarkers(): String = this
    .replace("<end_of_turn>", "")
    .replace("<start_of_turn>model", "")
    .replace("<start_of_turn>user", "")
    .replace("<start_of_turn>", "")
    .replace("<|im_end|>", "")
    .replace("<|im_start|>assistant", "")
    .replace("<|im_start|>user", "")
    .replace("<eos>", "")
    .replace("<bos>", "")
    .trimStart()
