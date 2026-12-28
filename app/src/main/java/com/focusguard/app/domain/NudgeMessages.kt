package com.focusguard.app.domain

enum class NudgeTone(val key: String, val label: String, val description: String) {
    WITTY("WITTY", "Witty & playful", "Light humor without guilt-tripping"),
    GENTLE("GENTLE", "Gentle & calm", "Warm, mindful pauses"),
    DIRECT("DIRECT", "Direct coach", "Crisp accountability nudges"),
    MIXED("MIXED", "Surprise mix", "Rotates across all built-in tones"),
    CUSTOM("CUSTOM", "Custom message", "Write your own personal reminder");

    companion object {
        fun fromKey(key: String?): NudgeTone = entries.firstOrNull { it.key == key } ?: WITTY
    }
}

data class NudgeMessage(
    val title: String,
    val body: String
)

object NudgeMessages {
    private val gentleLines = listOf(
        "A quiet pause — you've been on {app} for {time}. Is this still how you want to spend your hour?",
        "Still with {app} after {time}. Your eyes and tomorrow's self will thank you for a blink.",
        "{time} straight on {app}. Take a sip of water, stretch, and come back on purpose.",
        "Checking in softly: that's {time} on {app} in one sitting. Ready to look up for a minute?"
    )

    private val wittyLines = listOf(
        "Plot twist: there's no prize at the bottom of the feed. ({time} on {app} so far.)",
        "Breaking news: {app} has survived without you before. It's been {time} — check on real life?",
        "Even the algorithm is impressed. That's {time} uninterrupted on {app}.",
        "Your thumb just ran a marathon on {app} ({time}). Maybe give it a water break?",
        "Gentle spoiler: the next video on {app} is probably just like the last one. ({time} in.)"
    )

    private val directLines = listOf(
        "{time} straight on {app}. Remember what you actually opened your phone to do.",
        "Momentum check: {time} spent on {app}. Close it now and win the next 30 minutes.",
        "Your attention is expensive. Don't spend another minute on {app} on autopilot.",
        "That's {time} on {app}. Decide consciously: keep going, or get back to what matters?"
    )

    private val gentleTitles = listOf("A quiet check-in", "Time check", "Take a breath")
    private val wittyTitles = listOf("Friendly reality check", "Plot twist", "Hey there, scroller")
    private val directTitles = listOf("Focus check", "Momentum check", "Stay intentional")

    fun formatTemplate(template: String, appLabel: String, durationLabel: String): String =
        template
            .replace("{app}", appLabel)
            .replace("{time}", durationLabel)
            .trim()

    fun buildCheckIn(
        tone: NudgeTone,
        customTemplate: String,
        appLabel: String,
        minutes: Int,
        seed: Int = 0
    ): NudgeMessage {
        val durationLabel = BlockingRules.formatDurationMinutes(minutes)

        if (tone == NudgeTone.CUSTOM && customTemplate.isNotBlank()) {
            return NudgeMessage(
                title = "Note from yourself · $durationLabel",
                body = formatTemplate(customTemplate, appLabel, durationLabel)
            )
        }

        val resolvedTone = if (tone == NudgeTone.MIXED || tone == NudgeTone.CUSTOM) {
            listOf(NudgeTone.WITTY, NudgeTone.GENTLE, NudgeTone.DIRECT)[Math.floorMod(seed, 3)]
        } else {
            tone
        }

        val (titles, lines) = when (resolvedTone) {
            NudgeTone.GENTLE -> gentleTitles to gentleLines
            NudgeTone.WITTY -> wittyTitles to wittyLines
            else -> directTitles to directLines
        }

        val title = titles[Math.floorMod(seed, titles.size)]
        val body = formatTemplate(lines[Math.floorMod(seed, lines.size)], appLabel, durationLabel)
        return NudgeMessage(title = title, body = body)
    }

    fun buildOverlayQuote(
        tone: NudgeTone,
        customTemplate: String,
        appLabel: String,
        durationLabel: String = "today",
        seed: Int = 0
    ): String {
        if (tone == NudgeTone.CUSTOM && customTemplate.isNotBlank()) {
            return formatTemplate(customTemplate, appLabel, durationLabel)
        }
        val pool = when (tone) {
            NudgeTone.GENTLE -> listOf(
                "Take a quiet breath. You set this boundary to protect your attention.",
                "Step away for a moment — real life is waiting right outside the screen."
            )
            NudgeTone.WITTY -> listOf(
                "The feed will still be there tomorrow. Your free time won't.",
                "Zero trophies awarded for extra scrolling. Go do something awesome."
            )
            NudgeTone.DIRECT -> listOf(
                "Protect your focus. You chose this boundary when your mind was clear.",
                "Close this now — future you will be glad you did."
            )
            else -> listOf(
                "Take a quiet breath. You set this boundary to protect your attention.",
                "The feed will still be there tomorrow. Your free time won't.",
                "Protect your focus. You chose this boundary when your mind was clear."
            )
        }
        return pool[Math.floorMod(seed, pool.size)]
    }

    fun sampleForTone(tone: NudgeTone, customTemplate: String): String =
        buildCheckIn(tone, customTemplate, appLabel = "YouTube", minutes = 20, seed = 0).body
}
