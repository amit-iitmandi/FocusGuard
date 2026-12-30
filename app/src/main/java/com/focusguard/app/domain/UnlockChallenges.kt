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
    private val typingPhrasesL1 = listOf(
        "I choose to break my focus intentionally.",
        "My time is worth protecting today.",
        "I am stepping away for a conscious reason.",
        "One short pause before scrolling again."
    )

    private val typingPhrasesL2 = listOf(
        "I acknowledge I am trading deep focus for a five minute break right now.",
        "Pause and ask whether opening this app actually improves my afternoon.",
        "Small distractions compound fast, so I am entering this app deliberately."
    )

    private val typingPhrasesL3 = listOf(
        "This is my third unlock today, and I consciously accept the cost to my focus and momentum.",
        "I am choosing to bypass my own boundary again rather than finishing what matters most today."
    )

    fun generate(
        type: ChallengeType,
        seed: Int = Random.nextInt(),
        difficulty: Int = 1
    ): UnlockChallenge {
        val level = difficulty.coerceIn(1, 3)
        val resolved = when (type) {
            ChallengeType.MIXED, ChallengeType.NONE -> {
                val options = listOf(ChallengeType.MATH, ChallengeType.SEQUENCE, ChallengeType.TYPING)
                options[Math.floorMod(seed, options.size)]
            }
            else -> type
        }

        val rng = Random(seed.toLong() * 31L + level * 13L + 7L)
        return when (resolved) {
            ChallengeType.MATH -> generateMath(rng, level)
            ChallengeType.SEQUENCE -> generateSequence(rng, level)
            else -> {
                val pool = when (level) {
                    1 -> typingPhrasesL1
                    2 -> typingPhrasesL2
                    else -> typingPhrasesL3
                }
                UnlockChallenge.TypingChallenge(
                    phrase = pool[Math.floorMod(seed, pool.size)]
                )
            }
        }
    }

    private fun generateMath(rng: Random, level: Int): UnlockChallenge.MathChallenge {
        return when (level) {
            1 -> when (rng.nextInt(3)) {
                0 -> {
                    val a = rng.nextInt(12, 20)
                    val b = rng.nextInt(3, 7)
                    val c = rng.nextInt(7, 25)
                    UnlockChallenge.MathChallenge("$a × $b + $c", a * b + c)
                }
                1 -> {
                    val a = rng.nextInt(11, 20)
                    val b = rng.nextInt(4, 8)
                    val c = rng.nextInt(5, 19)
                    UnlockChallenge.MathChallenge("$a × $b − $c", a * b - c)
                }
                else -> {
                    val a = rng.nextInt(110, 210)
                    val b = rng.nextInt(35, 79)
                    val c = rng.nextInt(12, 39)
                    UnlockChallenge.MathChallenge("$a − $b + $c", a - b + c)
                }
            }
            2 -> {
                val a = rng.nextInt(14, 28)
                val b = rng.nextInt(6, 12)
                val c = rng.nextInt(18, 54)
                if (rng.nextBoolean()) {
                    UnlockChallenge.MathChallenge("$a × $b + $c", a * b + c)
                } else {
                    UnlockChallenge.MathChallenge("$a × $b − $c", a * b - c)
                }
            }
            else -> {
                val a = rng.nextInt(13, 24)
                val b = rng.nextInt(7, 13)
                val c = rng.nextInt(4, 9)
                val d = rng.nextInt(11, 29)
                if (rng.nextBoolean()) {
                    UnlockChallenge.MathChallenge("$a × $b + $c × $d", a * b + c * d)
                } else {
                    val x = rng.nextInt(18, 34)
                    val y = rng.nextInt(8, 15)
                    val z = rng.nextInt(25, 85)
                    UnlockChallenge.MathChallenge("$x × $y − $z", x * y - z)
                }
            }
        }
    }

    private fun generateSequence(rng: Random, level: Int): UnlockChallenge.SequenceChallenge {
        val count = when (level) {
            1 -> 6
            2 -> 8
            else -> 9
        }
        val maxVal = when (level) {
            1 -> 99
            2 -> 149
            else -> 299
        }
        val picked = mutableSetOf<Int>()
        while (picked.size < count) {
            picked.add(rng.nextInt(10, maxVal))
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
