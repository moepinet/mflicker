package net.moepi.mflicker

import java.util.Locale
import kotlin.math.abs

/**
 * A rough reading of one result. It compares with the person's own earlier results only.
 * The limits are reasoned guesses, they are not taken from a study.
 */
class Assessment(result: TestResult, earlier: List<TestResult>) {
    /** The colors only say how far the value is below the usual one. */
    enum class Level { NONE, GREEN, YELLOW, ORANGE, RED }

    val level: Level
    /** Hz above (+) or below (-) the usual value, null without a comparison. */
    val difference: Double?
    val title: String
    val text: String

    init {
        val known = earlier.filter { it.isReliable && it.date > result.date.minusDays(90) }
        if (!result.isReliable || known.size < RESULTS_NEEDED) {
            level = Level.NONE
            difference = null
            if (result.isReliable) {
                title = "No comparison yet"
                text = "Test ${known.size + 1} of $RESULTS_NEEDED. The app first learns what is usual for you. Best do these tests on days when you feel well."
            } else {
                title = "Not reliable"
                text = "The answers do not fit together. Repeat the test once in a quiet moment."
            }
        } else {
            val usual = usualValue(known)
            val d = result.threshold - usual
            level = when {
                d <= -RED_FROM -> Level.RED
                d <= -ORANGE_FROM -> Level.ORANGE
                d <= -YELLOW_FROM -> Level.YELLOW
                else -> Level.GREEN
            }
            difference = d
            title = "%.1f Hz %s your usual value".format(Locale.ROOT, abs(d), if (d < 0) "below" else "above")
            text = "Your usual value is %.1f Hz.".format(Locale.ROOT, usual)
        }
    }

    companion object {
        const val RESULTS_NEEDED = 5
        /** Differences in Hz to the person's usual value, from which the next color starts. */
        const val YELLOW_FROM = 2.0
        const val ORANGE_FROM = 3.0
        const val RED_FROM = 4.0

        /** The value that a quarter of the tests exceed. Bad days pull it down much less than the mean. */
        fun usualValue(results: List<TestResult>): Double {
            val sorted = results.map { it.threshold }.sorted()
            val position = 0.75 * (sorted.size - 1)
            val i = position.toInt()
            val rest = position - i
            return if (i + 1 < sorted.size) sorted[i] * (1 - rest) + sorted[i + 1] * rest else sorted[i]
        }
    }
}
