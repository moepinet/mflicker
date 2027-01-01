package net.moepi.mflicker

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * A rough reading of one result. It compares with the person's own results from earlier days only.
 * The limits are reasoned guesses, they are not taken from a study.
 *
 * [knownDays] is the number of earlier days that count. [usual] is null as long as they are fewer than [DAYS_NEEDED].
 */
class Assessment(result: TestResult, val knownDays: Int, usual: Double?) {
    /** The colors only say how far the value is below the usual one. */
    enum class Level { NONE, GREEN, YELLOW, ORANGE, RED }

    val level: Level
    /** Hz above (+) or below (-) the usual value, null without a comparison. */
    val difference: Double?

    init {
        if (!result.isReliable || usual == null) {
            level = Level.NONE
            difference = null
        } else {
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
        /** Days with a reliable test before there is a comparison, and how many days back they may be. */
        const val DAYS_NEEDED = 5
        const val DAYS_KEPT = 90
        /** Differences in Hz to the person's usual value, from which the next color starts. */
        const val YELLOW_FROM = 2.0
        const val ORANGE_FROM = 3.0
        const val RED_FROM = 4.0

        /**
         * Compares every result with the days before it. The usual value is the one that a quarter of these days exceed.
         *
         * Each day counts once, with its middle value, however many tests it has. A day far below the usual value does not
         * count: otherwise a long bad phase would lower the usual value and hide itself.
         * After a [restart] only later tests count. Earlier results keep the comparison they had.
         */
        fun all(results: List<TestResult>, restart: LocalDateTime? = null): Map<LocalDateTime, Assessment> = buildMap {
            for (part in results.groupBy { restart == null || it.date >= restart }.values) {
                val known = mutableListOf<Pair<LocalDate, Double>>()
                for ((day, tests) in part.groupBy { it.date.toLocalDate() }.toSortedMap()) {
                    known.removeAll { it.first < day.minusDays(DAYS_KEPT.toLong()) }
                    val usual = if (known.size < DAYS_NEEDED) null else quantile(0.75, known.map { it.second })
                    for (test in tests) put(test.date, Assessment(test, known.size, usual))
                    val reliable = tests.filter { it.isReliable }.map { it.threshold }
                    if (reliable.isEmpty()) continue
                    val value = quantile(0.5, reliable)
                    if (usual == null || value > usual - ORANGE_FROM) known += day to value
                }
            }
        }

        /** Days that count for a comparison from tomorrow on. Below [DAYS_NEEDED] the app is still learning. */
        fun daysKnown(results: List<TestResult>, restart: LocalDateTime? = null, today: LocalDate = LocalDate.now()) = results
            .filter { it.isReliable && it.date.toLocalDate() >= today.minusDays(DAYS_KEPT.toLong()) && (restart == null || it.date >= restart) }
            .distinctBy { it.date.toLocalDate() }.size

        /** The value that the share [q] of the values stays below, 0.5 for the middle one. */
        private fun quantile(q: Double, values: List<Double>): Double {
            val sorted = values.sorted()
            val position = q * (sorted.size - 1)
            val i = position.toInt()
            val rest = position - i
            return if (i + 1 < sorted.size) sorted[i] * (1 - rest) + sorted[i + 1] * rest else sorted[i]
        }
    }
}
