package com.astrolocal.core.vedic

import com.astrolocal.core.model.AstroSignal
import com.astrolocal.core.model.Body
import com.astrolocal.core.model.LifeDomain
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What a user is asking about, resolved from their question. */
enum class ChatIntent(val displayName: String) {
    CAREER("Career"),
    MARRIAGE("Marriage"),
    LOVE("Love"),
    MONEY("Money"),
    HEALTH("Health"),
    EDUCATION("Education"),
    FAMILY("Family"),
    TRAVEL("Travel"),
    TIMING("Timing"),
    DASHA("Dasha"),
    REMEDY("Remedies"),
    CHART_FACT("Chart"),
    GENERAL("General"),

    /** Greetings and pleasantries — answered conversationally, not with chart data. */
    SMALL_TALK("Greeting"),

    /** Clearly outside what a chart can address. */
    OFF_TOPIC("Off topic"),
}

/** A grounded answer: the facts, plus what they were drawn from. */
data class ChatAnswer(
    val intent: ChatIntent,
    val signals: List<AstroSignal>,
    val factualSummary: String,
    val followUps: List<String>,
)

/**
 * Resolves a free-text question into chart facts.
 *
 * This is the layer that makes the chat trustworthy. It never generates prose itself — it
 * decides *what the chart actually says* about the question, and hands those facts to the
 * narrator. That split means an answer can always be traced to a house, a dasha or a
 * placement, and the language model is never left to invent astrology on its own.
 */
object AstroChatEngine {

    /** House meanings, used both to route questions and to explain answers. */
    private val HOUSE_TOPICS: Map<ChatIntent, List<Int>> = mapOf(
        ChatIntent.CAREER to listOf(10, 6, 2, 11),
        ChatIntent.MARRIAGE to listOf(7, 2, 11, 8),
        ChatIntent.LOVE to listOf(5, 7, 11),
        ChatIntent.MONEY to listOf(2, 11, 9, 5),
        ChatIntent.HEALTH to listOf(1, 6, 8, 12),
        ChatIntent.EDUCATION to listOf(4, 5, 9),
        ChatIntent.FAMILY to listOf(2, 4, 3),
        ChatIntent.TRAVEL to listOf(3, 9, 12),
    )

    private val KEYWORDS: List<Pair<ChatIntent, List<String>>> = listOf(
        ChatIntent.MARRIAGE to listOf("marriage", "marry", "wedding", "spouse", "husband", "wife", "shaadi", "vivah"),
        ChatIntent.LOVE to listOf("love", "relationship", "partner", "girlfriend", "boyfriend", "romance", "crush"),
        ChatIntent.CAREER to listOf("career", "job", "work", "business", "promotion", "profession", "office", "startup"),
        ChatIntent.MONEY to listOf("money", "wealth", "finance", "salary", "income", "rich", "debt", "loan", "property"),
        ChatIntent.HEALTH to listOf("health", "illness", "disease", "body", "fitness", "surgery", "anxiety"),
        ChatIntent.EDUCATION to listOf("study", "education", "exam", "college", "degree", "school", "learning"),
        ChatIntent.FAMILY to listOf("family", "mother", "father", "children", "child", "sibling", "home", "parents"),
        ChatIntent.TRAVEL to listOf("travel", "abroad", "foreign", "visa", "relocate", "settle", "migration"),
        ChatIntent.REMEDY to listOf("remedy", "remedies", "upay", "mantra", "gemstone", "puja", "fix", "improve"),
        ChatIntent.DASHA to listOf("dasha", "mahadasha", "antardasha", "period", "phase"),
        ChatIntent.TIMING to listOf("when", "how long", "which year", "what age", "time"),
    )

    private val GREETINGS = setOf(
        "hi", "hii", "hey", "hello", "helo", "yo", "namaste", "namaskar", "hola",
        "good morning", "good evening", "good afternoon", "gm", "ge",
        "thanks", "thank you", "thx", "ty", "ok", "okay", "cool", "nice", "great",
        "how are you", "who are you", "what can you do", "help", "test",
    )

    private val OFF_TOPIC_HINTS = listOf(
        "weather", "cricket", "score", "recipe", "movie", "song", "python", "code",
        "capital of", "translate", "math", "calculate",
    )

    fun classify(question: String): ChatIntent {
        val text = question.lowercase(Locale.ROOT).trim().trim('!', '?', '.', ',')

        // Greetings must be caught before anything else. Routing "hi" through the chart
        // engine produced a dasha lecture in response to a wave, which is the fastest way to
        // make a chat assistant feel broken.
        if (text in GREETINGS || (text.length <= 12 && GREETINGS.any { text.startsWith(it) })) {
            return ChatIntent.SMALL_TALK
        }
        if (OFF_TOPIC_HINTS.any { text.contains(it) }) return ChatIntent.OFF_TOPIC
        // Specific life areas win over the generic "when" of a timing question, because
        // "when will I marry" is a marriage question first and a timing question second.
        KEYWORDS.filter { it.first != ChatIntent.TIMING }
            .firstOrNull { (_, words) -> words.any { text.contains(it) } }
            ?.let { return it.first }

        if (KEYWORDS.first { it.first == ChatIntent.TIMING }.second.any { text.contains(it) }) {
            return ChatIntent.TIMING
        }
        if (listOf("lagna", "ascendant", "rashi", "nakshatra", "sign", "planet", "house")
                .any { text.contains(it) }
        ) {
            return ChatIntent.CHART_FACT
        }
        return ChatIntent.GENERAL
    }

    fun answer(
        question: String,
        analysis: KundliAnalysis,
        at: Instant = Instant.now(),
    ): ChatAnswer {
        val intent = classify(question)

        // Conversational turns are answered directly. They carry no signals, which is also
        // what tells the caller to skip the narrator entirely.
        if (intent == ChatIntent.SMALL_TALK || intent == ChatIntent.OFF_TOPIC) {
            return ChatAnswer(
                intent = intent,
                signals = emptyList(),
                factualSummary = conversationalReply(intent, question, analysis),
                followUps = followUps(ChatIntent.GENERAL),
            )
        }

        val signals = mutableListOf<AstroSignal>()
        val facts = mutableListOf<String>()

        // The running dasha frames every answer — in Jyotish, "what" is read through "when".
        //
        // But it is only the *headline* when the question is actually about timing. Giving it
        // top weight for everything meant the prompt led with the same dasha line whatever was
        // asked, and the model dutifully wrote near-identical answers. For topic questions it
        // drops below the houses that actually govern the topic.
        val dashaLeads = intent == ChatIntent.TIMING ||
            intent == ChatIntent.DASHA ||
            intent == ChatIntent.GENERAL

        analysis.currentDasha.take(2).forEachIndexed { index, period ->
            val ends = DateTimeFormatter.ofPattern("MMMM yyyy")
                .withZone(ZoneId.systemDefault())
                .format(period.end)
            facts += "${period.lord.displayName} ${period.level.displayName} is running until $ends"
            signals += AstroSignal(
                code = "chat.dasha.${period.level.name.lowercase()}",
                description = "${period.lord.displayName} ${period.level.displayName} runs until $ends",
                weight = (if (dashaLeads) 1.0 else 0.55) - index * 0.1,
                bodies = listOf(period.lord),
            )
        }

        HOUSE_TOPICS[intent]?.let { houses ->
            houses.forEach { house ->
                val occupants = analysis.chart.bodiesInHouse(house)
                val lord = houseLord(analysis, house)

                if (occupants.isNotEmpty()) {
                    val names = occupants.joinToString(", ") { it.body.displayName }
                    facts += "$names occupies your ${ordinal(house)} house"
                    signals += AstroSignal(
                        code = "chat.house.$house.occupants",
                        description = "$names occupies the ${ordinal(house)} house " +
                            "(${houseMeaning(house)})",
                        // Earlier houses in the topic list are the more direct significators,
                        // so the first one listed leads the answer.
                        weight = 0.95 - houses.indexOf(house) * 0.06,
                        bodies = occupants.map { it.body },
                        domains = setOf(domainFor(intent)),
                    )
                }

                lord?.let { (lordBody, lordHouse, dignity) ->
                    facts += "${lordBody.displayName}, lord of your ${ordinal(house)}, " +
                        "sits in the ${ordinal(lordHouse)} and is ${dignity.displayName.lowercase()}"
                    signals += AstroSignal(
                        code = "chat.house.$house.lord",
                        description = "${lordBody.displayName} rules the ${ordinal(house)} house " +
                            "(${houseMeaning(house)}) and is placed in the ${ordinal(lordHouse)}, " +
                            "${dignity.displayName.lowercase()}",
                        weight = 0.9 - houses.indexOf(house) * 0.06,
                        bodies = listOf(lordBody),
                        domains = setOf(domainFor(intent)),
                    )
                }
            }
        }

        // Relevant yogas and doshas, filtered to the topic rather than dumped wholesale.
        analysis.yogas.take(3).forEach { yoga ->
            signals += AstroSignal(
                code = "chat.yoga.${yoga.name.lowercase().replace(' ', '_')}",
                description = "${yoga.name}: ${yoga.description}",
                weight = yoga.strength * 0.7,
                bodies = yoga.involvedBodies,
            )
        }

        if (intent == ChatIntent.MARRIAGE || intent == ChatIntent.LOVE) {
            analysis.doshas.firstOrNull { it.name == "Mangal Dosha" }?.let { dosha ->
                facts += if (dosha.present) {
                    "Mangal Dosha is present (${dosha.severity.name.lowercase()})"
                } else {
                    "No Mangal Dosha"
                }
                signals += AstroSignal(
                    code = "chat.dosha.mangal",
                    description = dosha.description,
                    weight = 0.75,
                    domains = setOf(LifeDomain.RELATIONSHIPS),
                )
            }
        }

        if (intent == ChatIntent.REMEDY) {
            remedies(analysis).forEach { signals += it }
        }

        analysis.birthNakshatra?.let { nakshatra ->
            signals += AstroSignal(
                code = "chat.nakshatra",
                description = "Moon is in ${nakshatra.nakshatra.displayName} nakshatra, " +
                    "ruled by ${nakshatra.nakshatra.vimshottariLord.displayName}",
                weight = 0.5,
                bodies = listOf(Body.MOON),
            )
        }

        return ChatAnswer(
            intent = intent,
            signals = signals.sortedByDescending { it.weight },
            factualSummary = facts.joinToString(". "),
            followUps = followUps(intent),
        )
    }

    /**
     * A short, human reply for greetings and off-topic questions.
     *
     * Deliberately mentions one real detail from the chart so the answer still feels
     * personal, then points at what this assistant can actually do.
     */
    private fun conversationalReply(
        intent: ChatIntent,
        question: String,
        analysis: KundliAnalysis,
    ): String {
        val text = question.lowercase(Locale.ROOT).trim().trim('!', '?', '.', ',')

        if (intent == ChatIntent.OFF_TOPIC) {
            return "That one is outside what a birth chart can tell us — I can only read " +
                "what your chart actually shows. Ask me about career, marriage, health, " +
                "your running dasha, or remedies."
        }

        val lagna = analysis.ascendantSign?.displayName
        val dasha = analysis.currentDasha.firstOrNull()?.lord?.displayName
        val nakshatra = analysis.birthNakshatra?.nakshatra?.displayName

        return when {
            text.startsWith("thank") || text in setOf("thx", "ty") ->
                "Anytime. Ask whenever something is on your mind."

            text.contains("who are you") ->
                "I read your birth chart. Every answer I give comes from your actual " +
                    "planetary positions — computed on this phone, never sent anywhere."

            text.contains("what can you do") || text == "help" ->
                "I can look at your career, marriage and relationships, health, money, " +
                    "running dasha periods, yogas in your chart, and traditional remedies. " +
                    "Ask in plain language."

            text.contains("how are you") ->
                "Working through your chart, as always. " +
                    (dasha?.let { "You're in $it Mahadasha right now. " } ?: "") +
                    "What would you like to look at?"

            else -> buildString {
                append("Namaste. ")
                when {
                    lagna != null && dasha != null ->
                        append("Your $lagna lagna chart is open and $dasha Mahadasha is running. ")
                    nakshatra != null ->
                        append("Your Moon sits in $nakshatra. ")
                }
                append("What would you like to know — career, marriage, health, or timing?")
            }
        }
    }

    /**
     * Classical remedies for the weakest graha in the chart.
     *
     * Kept to the traditional, low-cost recommendations — a mantra, a day, a charity — and
     * never anything that requires paying someone.
     */
    private fun remedies(analysis: KundliAnalysis): List<AstroSignal> {
        val weakest = analysis.grahas
            .filter { it.dignity == DignityState.DEBILITATED || it.dignity == DignityState.ENEMY }
            .minByOrNull { it.dignity.score }
            ?: return emptyList()

        val (mantra, day, charity) = when (weakest.body) {
            Body.SUN -> Triple("Om Suryaya Namah", "Sunday", "wheat or jaggery")
            Body.MOON -> Triple("Om Chandraya Namah", "Monday", "rice or milk")
            Body.MARS -> Triple("Om Mangalaya Namah", "Tuesday", "red lentils")
            Body.MERCURY -> Triple("Om Budhaya Namah", "Wednesday", "green gram")
            Body.JUPITER -> Triple("Om Gurave Namah", "Thursday", "turmeric or books")
            Body.VENUS -> Triple("Om Shukraya Namah", "Friday", "white cloth or curd")
            Body.SATURN -> Triple("Om Shanaye Namah", "Saturday", "black sesame or iron")
            Body.RAHU -> Triple("Om Rahave Namah", "Saturday", "blankets")
            Body.KETU -> Triple("Om Ketave Namah", "Tuesday", "blankets to the needy")
            else -> return emptyList()
        }

        return listOf(
            AstroSignal(
                code = "chat.remedy.${weakest.body.name.lowercase()}",
                description = "${weakest.body.displayName} is the weakest graha " +
                    "(${weakest.dignity.displayName.lowercase()}). Traditional remedies: chant " +
                    "$mantra, observe $day, and donate $charity",
                weight = 0.9,
                bodies = listOf(weakest.body),
            ),
        )
    }

    private fun houseLord(
        analysis: KundliAnalysis,
        house: Int,
    ): Triple<Body, Int, DignityState>? {
        val ascendant = analysis.ascendantSign ?: return null
        val sign = com.astrolocal.core.model.ZodiacSign.entries[(ascendant.index + house - 1) % 12]
        val lord = sign.ruler
        val placement = analysis.grahas.firstOrNull { it.body == lord } ?: return null
        val lordHouse = placement.house ?: return null
        return Triple(lord, lordHouse, placement.dignity)
    }

    private fun domainFor(intent: ChatIntent): LifeDomain = when (intent) {
        ChatIntent.CAREER, ChatIntent.MONEY, ChatIntent.EDUCATION -> LifeDomain.CAREER
        ChatIntent.MARRIAGE, ChatIntent.LOVE -> LifeDomain.RELATIONSHIPS
        ChatIntent.HEALTH -> LifeDomain.HEALTH
        ChatIntent.FAMILY -> LifeDomain.FAMILY
        ChatIntent.REMEDY -> LifeDomain.SPIRITUAL
        else -> LifeDomain.GENERAL
    }

    fun houseMeaning(house: Int): String = when (house) {
        1 -> "self, body, vitality"
        2 -> "wealth, speech, family"
        3 -> "courage, siblings, effort"
        4 -> "home, mother, comfort"
        5 -> "children, romance, intellect"
        6 -> "work, debts, health"
        7 -> "marriage, partnership"
        8 -> "transformation, longevity"
        9 -> "fortune, dharma, father"
        10 -> "career, status, action"
        11 -> "gains, networks, fulfilment"
        else -> "loss, expenditure, foreign lands"
    }

    private fun followUps(intent: ChatIntent): List<String> = when (intent) {
        ChatIntent.MARRIAGE -> listOf(
            "When is marriage most likely?",
            "What is my spouse like?",
            "Do I have Mangal Dosha?",
        )
        ChatIntent.CAREER -> listOf(
            "Which field suits me?",
            "Will I start a business?",
            "When will my career change?",
        )
        ChatIntent.MONEY -> listOf(
            "Will I buy property?",
            "How are my finances this year?",
            "Which dasha brings gains?",
        )
        ChatIntent.HEALTH -> listOf("What should I watch out for?", "Which remedies help?")
        ChatIntent.DASHA, ChatIntent.TIMING -> listOf(
            "What does this dasha bring?",
            "What comes after this period?",
        )
        ChatIntent.REMEDY -> listOf("Which gemstone suits me?", "Which day should I fast?")
        else -> listOf(
            "Tell me about my career",
            "When will I marry?",
            "What are my strongest yogas?",
        )
    }

    private fun ordinal(n: Int): String {
        val suffix = when {
            n % 100 in 11..13 -> "th"
            n % 10 == 1 -> "st"
            n % 10 == 2 -> "nd"
            n % 10 == 3 -> "rd"
            else -> "th"
        }
        return "$n$suffix"
    }
}
