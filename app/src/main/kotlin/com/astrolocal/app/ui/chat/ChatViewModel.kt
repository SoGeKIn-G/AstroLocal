package com.astrolocal.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.astrolocal.app.domain.AstroRepository
import com.astrolocal.core.data.ProfileRepository
import com.astrolocal.core.llm.MediaPipeLanguageModel
import com.astrolocal.core.llm.Narrator
import com.astrolocal.core.model.AstroSignal
import com.astrolocal.core.model.ConversationTurn
import com.astrolocal.core.model.PredictionKind
import com.astrolocal.core.model.ReadingRequest
import com.astrolocal.core.model.TimeWindow
import com.astrolocal.core.model.Zodiac
import com.astrolocal.core.vedic.AstroChatEngine
import com.astrolocal.core.vedic.ChatIntent
import com.astrolocal.core.vedic.KundliAnalysis
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

data class ChatMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val signals: List<AstroSignal> = emptyList(),
    val streaming: Boolean = false,
)

data class ChatState(
    val messages: List<ChatMessage> = emptyList(),
    val input: String = "",
    val suggestions: List<String> = emptyList(),
    val ready: Boolean = false,
    val usingOnDeviceModel: Boolean = false,
    val thinking: Boolean = false,
)

/**
 * The conversational surface.
 *
 * Answers are produced in two stages that stay separate on purpose: the chat engine decides
 * what the chart actually says about the question, and the narrator turns those facts into
 * sentences. Because the engine runs on real computed positions, an answer can always be
 * traced back to a house, a dasha or a placement — which is what stops the chat from being
 * a fortune-cookie generator.
 */
@HiltViewModel
class ChatViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val astroRepository: AstroRepository,
    private val narrator: Narrator,
    private val languageModel: MediaPipeLanguageModel,
) : ViewModel() {

    private val _state = MutableStateFlow(ChatState())
    val state: StateFlow<ChatState> = _state.asStateFlow()

    private var analysis: KundliAnalysis? = null
    private var nextId = 0L

    /** In-flight answer, so a second tap replaces the first instead of racing it. */
    private var answerJob: kotlinx.coroutines.Job? = null

    /** Recent turns, so a follow-up question has something to attach to. */
    private val history = mutableListOf<ConversationTurn>()

    init {
        viewModelScope.launch {
            profileRepository.observePrimary().collect { profile ->
                if (profile == null) {
                    _state.update { it.copy(ready = false) }
                    return@collect
                }
                val result = astroRepository.analyze(profile)
                analysis = result.analysis

                _state.update {
                    it.copy(
                        ready = true,
                        usingOnDeviceModel = languageModel.isAvailable(),
                        suggestions = listOf(
                            "Tell me about my career",
                            "When will I marry?",
                            "What are my strongest yogas?",
                            "Which remedies suit me?",
                        ),
                        messages = if (it.messages.isEmpty()) {
                            listOf(greeting(profile.name, result.analysis))
                        } else {
                            it.messages
                        },
                    )
                }
            }
        }
    }

    private fun greeting(name: String, analysis: KundliAnalysis): ChatMessage {
        val lagna = analysis.ascendantSign?.displayName
        val moon = analysis.moonSign?.displayName
        val dasha = analysis.currentDasha.firstOrNull()?.lord?.displayName

        val opening = buildString {
            append("Namaste ${name.substringBefore(' ')}. ")
            if (lagna != null) append("I have your $lagna lagna chart open")
            if (moon != null) append("${if (lagna != null) ", with" else "I have your chart open, with"} the Moon in $moon")
            append(". ")
            if (dasha != null) append("You're running $dasha Mahadasha. ")
            append("Ask me anything about it.")
        }

        return ChatMessage(id = nextId++, fromUser = false, text = opening)
    }

    fun onInputChange(value: String) = _state.update { it.copy(input = value) }

    fun send(text: String = _state.value.input) {
        val question = text.trim()
        val current = analysis ?: return
        if (question.isEmpty()) return
        answerJob?.cancel()

        _state.update {
            it.copy(
                input = "",
                thinking = true,
                messages = it.messages + ChatMessage(nextId++, fromUser = true, text = question),
            )
        }

        answerJob = viewModelScope.launch {
            val answer = AstroChatEngine.answer(question, current)

            // Greetings and off-topic questions come back with no signals. Sending those
            // through the narrator would dress a "hello" up as a reading, so they are
            // delivered verbatim instead.
            if (answer.signals.isEmpty()) {
                history += ConversationTurn(question, answer.factualSummary)
                while (history.size > 4) history.removeAt(0)

                _state.update {
                    it.copy(
                        thinking = false,
                        suggestions = answer.followUps,
                        messages = it.messages + ChatMessage(
                            id = nextId++,
                            fromUser = false,
                            text = answer.factualSummary,
                        ),
                    )
                }
                return@launch
            }

            val now = Instant.now()
            val request = ReadingRequest(
                kind = requestKind(answer.intent),
                zodiac = Zodiac.SIDEREAL,
                domain = domainOf(answer.intent),
                window = TimeWindow(now, now.plus(Duration.ofDays(365))),
                signals = answer.signals.take(6),
                question = question,
                history = history.toList(),
            )

            val messageId = nextId++
            _state.update {
                it.copy(
                    messages = it.messages + ChatMessage(
                        id = messageId,
                        fromUser = false,
                        text = "",
                        signals = request.signals,
                        streaming = true,
                    ),
                    suggestions = answer.followUps,
                )
            }

            narrator.narrate(request).collect { partial ->
                _state.update { state ->
                    state.copy(
                        messages = state.messages.map { message ->
                            if (message.id == messageId) message.copy(text = partial) else message
                        },
                    )
                }
            }

            val finalText = _state.value.messages.firstOrNull { it.id == messageId }?.text.orEmpty()
            if (finalText.isNotBlank()) {
                history += ConversationTurn(question, finalText)
                // Keep the window small: this list is re-sent on every turn, and stale
                // exchanges from minutes ago add tokens without adding relevance.
                while (history.size > 4) history.removeAt(0)
            }

            _state.update { state ->
                state.copy(
                    thinking = false,
                    messages = state.messages.map { message ->
                        if (message.id == messageId) message.copy(streaming = false) else message
                    },
                )
            }
        }
    }

    private fun requestKind(intent: ChatIntent) = when (intent) {
        ChatIntent.TIMING, ChatIntent.DASHA -> PredictionKind.DASHA
        ChatIntent.MARRIAGE, ChatIntent.LOVE -> PredictionKind.COMPATIBILITY
        else -> PredictionKind.NATAL
    }

    private fun domainOf(intent: ChatIntent) = when (intent) {
        ChatIntent.CAREER, ChatIntent.MONEY, ChatIntent.EDUCATION ->
            com.astrolocal.core.model.LifeDomain.CAREER
        ChatIntent.MARRIAGE, ChatIntent.LOVE ->
            com.astrolocal.core.model.LifeDomain.RELATIONSHIPS
        ChatIntent.HEALTH -> com.astrolocal.core.model.LifeDomain.HEALTH
        ChatIntent.FAMILY -> com.astrolocal.core.model.LifeDomain.FAMILY
        ChatIntent.REMEDY -> com.astrolocal.core.model.LifeDomain.SPIRITUAL
        else -> com.astrolocal.core.model.LifeDomain.GENERAL
    }
}
