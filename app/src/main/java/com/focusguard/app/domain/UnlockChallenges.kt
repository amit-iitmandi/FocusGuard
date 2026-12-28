package com.focusguard.app.domain

import kotlin.random.Random

enum class ChallengeType(val key: String, val label: String, val description: String) {
    MIXED("MIXED", "Surprise mix", "Rotates between math, numbers, and typing"),
    MATH("MATH", "Math problem", "Solve a quick two-step arithmetic equation"),
    SEQUENCE("SEQUENCE", "Number order", "Tap 6 shuffled numbers from smallest to largest"),
    TYPING("TYPING", "Typing pledge", "Type a short mindful sentence word-for-word"),
    NONE("NONE", "Breathing pause only", "Use the countdown delay instead of a puzzle");

    companion object {
        fun fromKey(key: String?): ChallengeType = entries.firstOrNull { it.key == key } ?: MIXED
    }
}

sealed class UnlockChallenge {
    abstract val promptTitle: String
    abstract val promptSubtitle: String

    data class MathChallenge(
        val expression: String,
        val answer: Int
    ) : UnlockChallenge() {
        override val promptTitle = "Solve to continue"
        override val promptSubtitle = "A quick mental pause before stepping away."
    }

    data class SequenceChallenge(
        val numbers: List<Int>
    ) : UnlockChallenge() {
        val sorted: List<Int> = numbers.sorted()
        override val promptTitle = "Order from smallest to largest"
        override val promptSubtitle = "Tap each number in ascending order."
    }

    data class TypingChallenge(
        val phrase: String
    ) : UnlockChallenge() {
        override val promptTitle = "Type to confirm"
        override val promptSubtitle = "Make this decision deliberately, not on autopilot."
    }
}

object UnlockChallenges {
    private val typingPhrases = listOf(
        "I choose to break my focus intentionally.",
        "My time is worth protecting today.",
        "I am stepping away for a conscious reason.",
        "One short pause before scrolling again."
    )

    fun generate(type: ChallengeType, seed: Int = Random.nextInt()): UnlockChallenge {
        val resolved = when (type) {
            ChallengeType.MIXED, ChallengeType.NONE -> {
                val options = listOf(ChallengeType.MATH, ChallengeType.SEQUENCE, ChallengeType.TYPING)
                options[Math.floorMod(seed, options.size)]
            }
            else -> type
        }

        val rng = Random(seed.toLong() * 31L + 7L)
        return when (resolved) {
            ChallengeType.MATH -> generateMath(rng)
            ChallengeType.SEQUENCE -> generateSequence(rng)
            else -> UnlockChallenge.TypingChallenge(
                phrase = typingPhrases[Math.floorMod(seed, typingPhrases.size)]
            )
        }
    }

    private fun generateMath(rng: Random): UnlockChallenge.MathChallenge {
        return when (rng.nextInt(3)) {
            0 -> {
                val a = rng.nextInt(12, 24)
                val b = rng.nextInt(3, 8)
                val c = rng.nextInt(7, 29)
                UnlockChallenge.MathChallenge("$a × $b + $c", a * b + c)
            }
            1 -> {
                val a = rng.nextInt(11, 22)
                val b = rng.nextInt(4, 9)
                val c = rng.nextInt(5, 21)
                UnlockChallenge.MathChallenge("$a × $b − $c", a * b - c)
            }
            else -> {
                val a = rng.nextInt(110, 240)
                val b = rng.nextInt(35, 89)
                val c = rng.nextInt(12, 48)
                UnlockChallenge.MathChallenge("$a − $b + $c", a - b + c)
            }
        }
    }

    private fun generateSequence(rng: Random): UnlockChallenge.SequenceChallenge {
        val picked = mutableSetOf<Int>()
        while (picked.size < 6) {
            picked.add(rng.nextInt(10, 99))
        }
        return UnlockChallenge.SequenceChallenge(picked.toList().shuffled(rng))
    }

    fun verifyMath(challenge: UnlockChallenge.MathChallenge, rawInput: String): Boolean =
        rawInput.trim().toIntOrNull() == challenge.answer

    fun verifyTyping(challenge: UnlockChallenge.TypingChallenge, rawInput: String): Boolean {
        val normExpected = challenge.phrase.trim().replace(Regex("\\s+"), " ").lowercase()
        val normActual = rawInput.trim().replace(Regex("\\s+"), " ").lowercase()
        return normExpected == normActual
    }

    fun isSequenceTapCorrect(
        challenge: UnlockChallenge.SequenceChallenge,
        nextIndex: Int,
        tappedNumber: Int
    ): Boolean = nextIndex in challenge.sorted.indices && challenge.sorted[nextIndex] == tappedNumber
}
