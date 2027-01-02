package net.moepi.mflicker

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * A rough reading of one result. It compares with the person's own results from earlier days only.
 * The limits are reasoned guesses, they are not taken from a study.
 *
 * [knownDays] is the number of earlier days that count, [usual] is null without any. With fewer than [DAYS_NEEDED] days there
 * is a difference, but no color.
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
                knownDays < DAYS_NEEDED -> Level.NONE
                d <= -RED_FROM -> Level.RED
                d <= -ORANGE_FROM -> Level.ORANGE
                d <= -YELLOW_FROM -> Level.YELLOW
                else -> Level.GREEN
            }
            difference = d
        }
    }

    companion object {
        /** Days with a reliable test before the usual value is good enough for colors, and how many days back they may be. */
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
         * This starts only with [DAYS_NEEDED] days, so that one high value at the beginning cannot keep all others out.
         * After a [restart] only later tests count. Earlier results keep the comparison they had.
         */
        fun all(results: List<TestResult>, restart: LocalDateTime? = null): Map<LocalDateTime, Assessment> =
            results.groupBy { restart == null || it.date >= restart }.values.map { compare(it).first }.fold(emptyMap()) { a, b -> a + b }

        /** The usual value as it stands now, today included, and the days behind it. Below [DAYS_NEEDED] it is a first estimate. */
        fun soFar(results: List<TestResult>, restart: LocalDateTime? = null, today: LocalDate = LocalDate.now()): Pair<Int, Double?> {
            val known = compare(results.filter { restart == null || it.date >= restart }).second.filter { it.first >= today.minusDays(DAYS_KEPT.toLong()) }
            return known.size to usualValue(known)
        }

        private fun compare(results: List<TestResult>): Pair<Map<LocalDateTime, Assessment>, List<Pair<LocalDate, Double>>> {
            val all = mutableMapOf<LocalDateTime, Assessment>()
            val known = mutableListOf<Pair<LocalDate, Double>>()
            for ((day, tests) in results.groupBy { it.date.toLocalDate() }.toSortedMap()) {
                known.removeAll { it.first < day.minusDays(DAYS_KEPT.toLong()) }
                val usual = usualValue(known)
                for (test in tests) all[test.date] = Assessment(test, known.size, usual)
                val reliable = tests.filter { it.isReliable }.map { it.threshold }
                if (reliable.isEmpty()) continue
                val value = quantile(0.5, reliable)
                if (usual == null || known.size < DAYS_NEEDED || value > usual - ORANGE_FROM) known += day to value
            }
            return all to known
        }

        private fun usualValue(known: List<Pair<LocalDate, Double>>) = if (known.isEmpty()) null else quantile(0.75, known.map { it.second })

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
