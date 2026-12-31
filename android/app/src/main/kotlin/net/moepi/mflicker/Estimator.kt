package net.moepi.mflicker

import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sqrt

/** One flicker and the answer to it. */
data class Run(val frequency: Double, val seen: Boolean)

/**
 * Estimates the threshold from all answers so far and chooses the next frequency.
 *
 * It keeps a weight for every possible threshold. Each answer lowers the weights that do not fit to it.
 * The next flicker is shown at the current estimate, because an answer there says the most.
 * [start] is the frequency of the first flicker. It should be easy to see.
 */
class Estimator(start: Double = 32.0) {
    private val start = start.coerceIn(28.0, 38.0)
    private val answers = mutableListOf<Run>()
    private val weights = DoubleArray(CANDIDATES.size) { 1.0 }

    val runs: List<Run> get() = answers
    val isFinished get() = answers.size >= RUNS_PER_TEST

    val nextFrequency: Double
        get() {
            if (answers.isEmpty()) return start
            val isEasy = answers.size % 4 == 3
            val wanted = if (isEasy) estimate - EASY_DISTANCE else estimate
            return (floor(wanted * 2 + 0.5) / 2).coerceIn(Stimulus.LOWEST, Stimulus.HIGHEST)
        }

    fun record(seen: Boolean) {
        val run = Run(nextFrequency, seen)
        for (i in CANDIDATES.indices) {
            val p = chance(run.frequency, CANDIDATES[i])
            weights[i] *= if (seen) p else 1 - p
        }
        answers += run
    }

    /** Weighted mean of all possible thresholds in Hz. */
    val estimate: Double get() = CANDIDATES.indices.sumOf { CANDIDATES[it] * weights[it] } / weights.sum()

    /** How far the true value may lie from the estimate, in Hz (one standard deviation). */
    val uncertainty: Double
        get() {
            val mean = estimate
            return sqrt(CANDIDATES.indices.sumOf { (CANDIDATES[it] - mean) * (CANDIDATES[it] - mean) * weights[it] } / weights.sum())
        }

    /** Flickers that were missed although they were at least 4 Hz slower than the threshold. */
    val missedEasy: Int get() = estimate.let { e -> answers.count { !it.seen && it.frequency < e - 4 } }

    companion object {
        /** Every test has exactly this many flickers. */
        const val RUNS_PER_TEST = 14
        /** Every fourth flicker is this much slower than the estimate. It should be easy to see and shows whether the
         * person still pays attention. */
        const val EASY_DISTANCE = 6.0
        private val CANDIDATES = DoubleArray(153) { 20 + 0.25 * it }   // 20 to 58 Hz

        /** Chance that a person with this threshold sees a flicker, including slips of 2 to 3 percent. */
        fun chance(frequency: Double, threshold: Double) = 0.02 + 0.95 / (1 + exp(1.4 * (frequency - threshold)))
    }
}
