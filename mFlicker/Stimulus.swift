import Foundation

/// What the red dot shows: a sine wave in linear light, sampled once per display frame.
///
/// On and off switching could only show 60, 40, 30 ... Hz on a 120 Hz display. A sampled sine can show
/// every frequency below 60 Hz. Its mirror image lies at 120 Hz minus that frequency, for example at
/// 81 Hz for 39 Hz, which is too fast for the eye.
enum Stimulus {
    static let frameRate = 120.0
    /// Brightness of the steady dot, as a share of full red. The flicker swings around it.
    static let mean = 0.5
    /// Modulation depth that reaches the eye. It is the same at every frequency.
    static let depth = 0.70
    /// Fade in and fade out of the flicker. A sudden start would be visible by itself.
    static let ramp = 0.30
    /// Length of the flicker including both fades.
    static let duration = 1.80
    /// Lowest and highest frequency in Hz that the test uses.
    static let lowest = 25.0
    static let highest = 53.0

    /// Each picture stands still for 1/120 s. That weakens a sine wave by this factor.
    static func holdLoss(_ frequency: Double) -> Double {
        let x = Double.pi * frequency / frameRate
        return sin(x) / x
    }

    /// Strength of the flicker from 0 to 1, `time` seconds after its start.
    static func envelope(_ time: Double) -> Double {
        guard time > 0, time < duration else { return 0 }
        let edge = min(time, duration - time)
        return edge >= ramp ? 1 : 0.5 - 0.5 * cos(Double.pi * edge / ramp)
    }

    /// Brightness from 0 to 1 in linear light, `time` seconds after the start of the flicker.
    static func level(time: Double, frequency: Double, strength: Double) -> Double {
        let swing = min(1, depth / holdLoss(frequency))
        return mean * (1 + swing * strength * sin(2 * Double.pi * frequency * time))
    }
}
