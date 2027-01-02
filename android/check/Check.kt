// Checks the calculations of the Android app without a phone, against the same numbers as check/main.swift:
//   cd android && kotlinc app/src/main/kotlin/net/moepi/mflicker/{Stimulus,Estimator,TestResult,Assessment,TestSession}.kt check/Check.kt \
//     -include-runtime -d /tmp/check.jar && java -jar /tmp/check.jar [frequencies and answers, for example 32.0y 45.0n ...]
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.*
import kotlin.random.Random
import net.moepi.mflicker.*

fun normal() = sqrt(-2 * ln(Random.nextDouble(1e-12, 1.0))) * cos(2 * PI * Random.nextDouble())

/** One test with an invented observer. [width] says how much the answers scatter around the threshold. */
fun test(truth: Double, width: Double, date: LocalDateTime = LocalDateTime.now()): TestResult {
    val e = Estimator()
    while (!e.isFinished) e.record(Random.nextDouble() < 0.02 + 0.96 / (1 + exp((e.nextFrequency - truth) / width * 1.7)))
    return TestResult(date, e.estimate, e.uncertainty, 500, 0, e.missedEasy, 0, e.runs.toList())
}

fun main(args: Array<String>) {
    if (args.isNotEmpty()) {   // the answers of a real test: the app must choose the same frequencies again
        val e = Estimator(args[0].dropLast(1).toDouble())
        for (a in args) { check(e.nextFrequency == a.dropLast(1).toDouble()) { "${e.nextFrequency} instead of $a" }; e.record(a.last() == 'y') }
        return println("%.2f Hz, uncertainty %.2f Hz".format(e.estimate, e.uncertainty))
    }
    println("Tests with invented observers (4000 per line)\n  true Hz   scatter of answers   result   scatter of result   stated uncertainty")
    for (truth in listOf(28.0, 32.0, 36.0, 39.0, 42.0, 46.0)) for (width in listOf(0.7, 1.5)) {
        val all = List(4000) { test(truth, width) }
        val m = all.map { it.threshold }.average()
        println("%8.1f %17.1f %13.2f %14.2f %18.2f".format(truth, width, m, sqrt(all.sumOf { (it.threshold - m).pow(2) } / 3999), all.map { it.uncertainty }.average()))
    }
    println("\nAssessment after 10 earlier days, own value 40 Hz that varies by 1.2 Hz (4000 each)\n  today     green    yellow    orange       red   no color")
    for (drop in listOf(0, 2, 3, 4, 5, 7)) {
        val now = LocalDateTime.now()
        val count = List(4000) {
            val earlier = List(10) { test(40 + 1.2 * normal(), 1.2, now.minusDays(it + 1L)) }
            val today = test(40.0 - drop + if (drop == 0) 1.2 * normal() else 0.0, 1.2, now)
            Assessment.all(earlier + today).getValue(now).level
        }.groupingBy { it }.eachCount()
        println("  -$drop Hz " + with(Assessment.Level.entries) { drop(1) + first() }.joinToString("") { "%8.1f %%".format((count[it] ?: 0) / 40.0) })
    }
    // The same fixed example as in check/main.swift.
    fun at(day: Int, hour: Int, hz: Double, falseTaps: Int = 0) =
        TestResult(LocalDateTime.of(2027, 3, 1, hour, 0).plusDays(day - 1L), hz, 0.6, 500, falseTaps, 0, 0, emptyList())
    val example = listOf(at(1, 8, 41.0), at(1, 12, 43.0), at(1, 18, 42.5), at(2, 8, 42.0), at(2, 18, 41.0), at(3, 8, 43.0), at(3, 9, 30.0, 5), at(4, 8, 40.5), at(5, 8, 42.0),
        at(6, 8, 38.0), at(6, 18, 39.0), at(7, 8, 41.0), at(8, 8, 42.0), at(8, 18, 42.0), at(95, 8, 42.0))
    fun line(restart: LocalDateTime?) = Assessment.all(example, restart).let { all -> example.joinToString(" ") { r -> all.getValue(r.date).difference?.let { "%.3f".format(Locale.ROOT, it) } ?: "-" } }
    check(line(null) == "- - - -0.500 -1.500 0.750 - -2.250 -0.625 -4.500 -3.500 -1.500 -0.375 -0.375 0.000") { line(null) }
    check(line(at(8, 12, 0.0).date) == "- - - -0.500 -1.500 0.750 - -2.250 -0.625 -4.500 -3.500 -1.500 -0.375 - 0.000") { line(at(8, 12, 0.0).date) }
    fun soFar(tests: List<TestResult>, day: Int, restart: LocalDateTime? = null) = Assessment.soFar(tests, restart, at(day, 8, 0.0).date.toLocalDate())
    check(soFar(example.take(3), 1) == 1 to 42.5 && soFar(example.take(9), 5) == 5 to 42.5)
    check(soFar(example.take(14), 9, at(8, 12, 0.0).date) == 1 to 42.0 && soFar(emptyList(), 1) == 0 to null)
    val colors = Assessment.all(example)   // colors only for days 6 to 8, with at least 5 days before them
    check(example.withIndex().all { (i, r) -> (colors.getValue(r.date).level != Assessment.Level.NONE) == (i in 9..13) })
    println("\nFixed example: as expected")
    // Whole tests on a clock of 120 pictures per second, with a robot as observer and one missed picture.
    val ends = List(300) {
        var outcome: TestSession.Outcome? = null
        val s = TestSession(0.0, null, 39.0); s.onOutcome = { outcome = it }
        var n = 0
        while (outcome == null) { val t = n++ / 120.0; val l = s.level(t); check(l in 0.0..1.0); if (n == 3000) s.pictureMissed(t) }
        outcome to n / 120.0
    }
    val done = ends.mapNotNull { (it.first as? TestSession.Outcome.Finished)?.result }
    println("\nWhole tests with a robot at 39 Hz: ${done.size} of 300 finished, mean %.2f Hz, %.0f s per test, %d with a repeated run".format(
        done.map { it.threshold }.average(), ends.map { it.second }.average(), done.count { it.repeated > 0 }))
    check(ResultFile.read(ResultFile.write(done)).zip(done).all { (a, b) -> a.date == b.date && abs(a.threshold - b.threshold) < 0.006 && a.runs == b.runs })
    println("results.csv: written and read back without loss")
}
