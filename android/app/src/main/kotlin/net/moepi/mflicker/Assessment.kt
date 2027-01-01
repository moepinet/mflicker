package net.moepi.mflicker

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
    /** How many earlier tests count for the comparison. */
    val known: Int

    init {
        val before = earlier.filter { it.isReliable && it.date > result.date.minusDays(90) }
        known = before.size
        if (!result.isReliable || known < RESULTS_NEEDED) {
            level = Level.NONE
            difference = null
        } else {
            val usual = usualValue(before)
            val d = result.threshold - usual
            level = when {
                d <= -RED_FROM -> Level.RED
                d <= -ORANGE_FROM -> Level.ORANGE
                d <= -YELLOW_FROM -> Level.YELLOW
                else -> Level.GREEN
            }
            difference = d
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
