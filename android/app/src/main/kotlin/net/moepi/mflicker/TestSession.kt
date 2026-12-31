package net.moepi.mflicker

import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Runs one test. It knows nothing about the screen: the view asks for the brightness of each picture and reports taps and
 * missed pictures. All times are seconds on the clock of the display.
 *
 * [usual] is the person's last value. The first flicker is slower than that and easy to see.
 * [robot] is the threshold of an invented observer, only for trying out the app without a person.
 */
class TestSession(now: Double, usual: Double?, private val robot: Double?, private val random: Random = Random.Default) {
    sealed interface Outcome {
        data class Finished(val result: TestResult) : Outcome
        data class Failed(val message: String) : Outcome
    }

    var onOutcome: (Outcome) -> Unit = {}
    /** Called with the number of finished flickers. */
    var onProgress: (Int) -> Unit = {}

    private val estimator = Estimator(usual?.let { it - 7 } ?: 32.0)
    private var frequency = estimator.nextFrequency
    private var onset = 0.0
    private var tapTime: Double? = null
    private var missedPicture = false
    private val reactions = mutableListOf<Double>()
    private var falseTaps = 0
    private var repeated = 0
    private var isOver = false
    private var robotTap: Double? = null

    init { planTrial(now + COUNTDOWN) }

    /** Brightness of the dot from 0 to 1 in linear light for the picture that appears at [time]. */
    fun level(time: Double): Double {
        advance(time)
        val t = time - onset
        var strength = Stimulus.envelope(t)
        tapTime?.let { tap ->
            val gone = (time - tap) / FADE_AFTER_TAP
            strength *= if (gone <= 0) 1.0 else if (gone >= 1) 0.0 else 0.5 + 0.5 * cos(PI * gone)
        }
        return if (strength == 0.0) Stimulus.MEAN else Stimulus.level(t, frequency, strength)
    }

    fun tap(time: Double) {
        if (isOver || tapTime != null) return
        if (time < onset + SHORTEST_REACTION) {
            // The very first seconds are for finding the dot: a tap there is no mistake.
            if (estimator.runs.isNotEmpty() || time > onset - 1) falseTaps++
            if (falseTaps > FALSE_TAPS_ALLOWED) fail("Too many taps while the dot was steady. Tap only when you see it flicker.")
            else planTrial(time)
        } else {
            tapTime = time
        }
    }

    /** The display showed a picture twice at this time. That is visible as a jerk, so the run does not count. */
    fun pictureMissed(time: Double) {
        if (time > onset - 0.05 && time < onset + Stimulus.DURATION) missedPicture = true
    }

    private fun advance(time: Double) {
        if (isOver) return
        robotTap?.let { if (time >= it) { robotTap = null; tap(it) } }
        // After a tap the run stays open a little longer, so that a missed picture can still be reported.
        val end = tapTime?.let { it + 0.3 } ?: (onset + Stimulus.DURATION + ANSWER_TIME)
        if (time >= end) closeTrial(time)
    }

    private fun closeTrial(time: Double) {
        if (missedPicture) {
            repeated++
            return if (repeated > REPEATS_ALLOWED) fail("The display misses too many pictures. Close other apps, let the phone cool down, and try again.")
            else planTrial(time)
        }
        tapTime?.let { reactions += it - onset }
        estimator.record(tapTime != null)
        onProgress(estimator.runs.size)
        if (!estimator.isFinished) return planTrial(time)
        if (estimator.estimate < Stimulus.LOWEST) return fail("No value: even slow flicker was missed. Check the brightness and try once more.")
        if (estimator.estimate > Stimulus.HIGHEST) return fail("No value: flicker was seen at every speed. Tap only when you are sure, and try once more.")
        val median = reactions.sorted().let { if (it.isEmpty()) 0.0 else it[it.size / 2] }
        end(Outcome.Finished(TestResult(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS), estimator.estimate, estimator.uncertainty,
            (median * 1000).roundToInt(), falseTaps, estimator.missedEasy, repeated, estimator.runs.toList())))
    }

    /**
     * The flicker starts after a random wait. The wait is mostly short and sometimes long, and having waited does not make
     * a start more likely. So the start cannot be guessed.
     */
    private fun planTrial(after: Double) {
        onset = after + 1.5 + min(4.5, -1.6 * ln(random.nextDouble(0.0001, 1.0)))
        frequency = estimator.nextFrequency
        tapTime = null
        missedPicture = false
        robotTap = robot?.let {
            if (random.nextDouble() < 1 / (1 + exp((frequency - it) * 1.7))) onset + random.nextDouble(0.35, 0.7) else null
        }
    }

    private fun fail(message: String) = end(Outcome.Failed(message))

    private fun end(outcome: Outcome) {
        isOver = true
        onOutcome(outcome)
    }

    companion object {
        /** Time after the start of a flicker in which a tap cannot be an answer to it yet. */
        const val SHORTEST_REACTION = 0.15
        /** Time after the end of a flicker in which a tap still counts. */
        const val ANSWER_TIME = 1.0
        const val FADE_AFTER_TAP = 0.20
        const val COUNTDOWN = 3.0
        const val FALSE_TAPS_ALLOWED = 12
        const val REPEATS_ALLOWED = 15
    }
}
