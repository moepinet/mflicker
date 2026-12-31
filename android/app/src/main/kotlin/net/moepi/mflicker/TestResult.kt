package net.moepi.mflicker

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One finished test. */
data class TestResult(
    /** Local time of the phone. */
    val date: LocalDateTime,
    /** Frequency in Hz that is seen half of the time. */
    val threshold: Double,
    /** One standard deviation in Hz. */
    val uncertainty: Double,
    /** Median time from the start of the flicker to the tap, in milliseconds. */
    val reaction: Int,
    /** Taps while the dot was steady. */
    val falseTaps: Int,
    /** Slow flickers that were missed although they are easy to see. */
    val missedEasy: Int,
    /** Runs that were repeated because the display missed a picture. */
    val repeated: Int,
    val runs: List<Run>,
) {
    val isReliable get() = falseTaps < 4 && missedEasy < 2 && uncertainty < 1.5
}

/** The file results.csv: one readable line per test, the same format as in the iPhone app. */
object ResultFile {
    const val HEADER = "date,threshold_hz,uncertainty_hz,reaction_ms,false_taps,missed_easy,repeated,runs"
    private val format = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)

    fun write(results: List<TestResult>): String = (listOf(HEADER) + results.map { r ->
        listOf(r.date.format(format), "%.2f".format(Locale.ROOT, r.threshold), "%.2f".format(Locale.ROOT, r.uncertainty),
            r.reaction, r.falseTaps, r.missedEasy, r.repeated,
            r.runs.joinToString(" ") { "%.1f".format(Locale.ROOT, it.frequency) + if (it.seen) "y" else "n" }).joinToString(",")
    }).joinToString("\n", postfix = "\n")

    /** Runs are written like "32.0y 45.0n": frequency in Hz, then y for seen or n for not seen. */
    fun read(text: String): List<TestResult> = text.lines().drop(1).filter { it.isNotBlank() }.mapNotNull { line ->
        runCatching {
            val c = line.split(",")
            TestResult(LocalDateTime.parse(c[0], format), c[1].toDouble(), c[2].toDouble(), c[3].toInt(), c[4].toInt(),
                c[5].toInt(), c[6].toInt(),
                c[7].split(" ").filter { it.isNotEmpty() }.map { Run(it.dropLast(1).toDouble(), it.last() == 'y') })
        }.getOrNull()
    }
}
