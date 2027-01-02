import Foundation

/// A fixed sequence for a camera or a light sensor in front of the display, to see what light really comes out.
/// First steady steps of brightness, then a few seconds of flicker at several frequencies. check/light.py reads the film.
enum LightCheck {
    /// Brightness steps in linear light, as a share of full red. They show how the camera turns light into numbers.
    static let steps = [1.0, 0, 0.1, 0.2, 0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 0.9, 1.0, 0]
    static let frequencies = [25.0, 30, 35, 39, 42, 45, 50, 53]
    /// Seconds for each step, for each frequency, and for the steady light after each frequency.
    static let stepLength = 0.5, flickerLength = 3.0, pause = 0.5
    static let length = Double(steps.count) * stepLength + pause + Double(frequencies.count) * (flickerLength + pause)

    /// Brightness from 0 to 1 in linear light, `time` seconds after the start. Nil before the start and after the end.
    static func level(time: Double) -> Double? {
        guard time >= 0, time < length else { return nil }
        let stepsEnd = Double(steps.count) * stepLength
        if time < stepsEnd { return steps[Int(time / stepLength)] }
        let inFlicker = time - stepsEnd - pause
        guard inFlicker >= 0 else { return Stimulus.mean }
        let i = Int(inFlicker / (flickerLength + pause)), t = inFlicker - Double(i) * (flickerLength + pause)
        return t < flickerLength ? Stimulus.level(time: t, frequency: frequencies[i], strength: 1) : Stimulus.mean
    }
}
