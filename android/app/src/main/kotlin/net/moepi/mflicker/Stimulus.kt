package net.moepi.mflicker

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * What the red dot shows: a sine wave in linear light, sampled once per display frame. Same numbers as in the iPhone app.
 *
 * On and off switching could only show 60, 40, 30 ... Hz on a 120 Hz display. A sampled sine can show every frequency
 * below 60 Hz. Its mirror image lies at 120 Hz minus that frequency, for example at 81 Hz for 39 Hz, which is too fast
 * for the eye.
 */
object Stimulus {
    const val FRAME_RATE = 120.0
    /** Brightness of the steady dot, as a share of full red. The flicker swings around it. */
    const val MEAN = 0.5
    /** Modulation depth that reaches the eye. It is the same at every frequency. */
    const val DEPTH = 0.70
    /** Fade in and fade out of the flicker. A sudden start would be visible by itself. */
    const val RAMP = 0.30
    /** Length of the flicker including both fades. */
    const val DURATION = 1.80
    /** Lowest and highest frequency in Hz that the test uses. */
    const val LOWEST = 25.0
    const val HIGHEST = 53.0

    /** Each picture stands still for 1/120 s. That weakens a sine wave by this factor. */
    fun holdLoss(frequency: Double): Double {
        val x = PI * frequency / FRAME_RATE
        return sin(x) / x
    }

    /** Strength of the flicker from 0 to 1, [time] seconds after its start. */
    fun envelope(time: Double): Double {
        if (time <= 0 || time >= DURATION) return 0.0
        val edge = min(time, DURATION - time)
        return if (edge >= RAMP) 1.0 else 0.5 - 0.5 * cos(PI * edge / RAMP)
    }

    /** Brightness from 0 to 1 in linear light, [time] seconds after the start of the flicker. */
    fun level(time: Double, frequency: Double, strength: Double): Double {
        val swing = min(1.0, DEPTH / holdLoss(frequency))
        return MEAN * (1 + swing * strength * sin(2 * PI * frequency * time))
    }
}
