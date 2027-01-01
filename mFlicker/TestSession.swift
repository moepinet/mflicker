import Foundation

/// Runs one test. It knows nothing about the screen: the view asks for the brightness of each picture
/// and reports taps and missed pictures. All times are seconds on the clock of the display.
@MainActor
final class TestSession {
    enum Outcome {
        case finished(TestResult)
        case failed(String)
    }

    /// Time after the start of a flicker in which a tap cannot be an answer to it yet.
    static let shortestReaction = 0.15
    /// Time after the end of a flicker in which a tap still counts.
    static let answerTime = 1.0
    static let fadeAfterTap = 0.20
    static let countdown = 3.0
    static let falseTapsAllowed = 12
    static let repeatsAllowed = 15

    var onOutcome: ((Outcome) -> Void)?
    /// Called with the number of finished flickers.
    var onProgress: ((Int) -> Void)?

    private var estimator: Estimator
    private var frequency: Double
    private var onset = 0.0
    private var tapTime: Double?
    private var missedPicture = false
    private var reactions: [Double] = []
    private var falseTaps = 0
    private var repeated = 0
    private var isOver = false
    /// Frequency threshold of an invented observer, only for trying out the app without a person.
    private let robot: Double?
    private var robotTap: Double?

    /// `usual` is the person's last value. The first flicker is slower than that and easy to see.
    init(now: Double, usual: Double? = nil, robot: Double? = nil) {
        self.robot = robot
        estimator = Estimator(start: usual.map { $0 - 7 } ?? 32)
        frequency = estimator.nextFrequency
        planTrial(after: now + Self.countdown)
    }

    /// Brightness of the dot from 0 to 1 in linear light for the picture that appears at `time`.
    func level(at time: Double) -> Double {
        advance(to: time)
        let t = time - onset
        var strength = Stimulus.envelope(t)
        if let tap = tapTime {
            let gone = (time - tap) / Self.fadeAfterTap
            strength *= gone <= 0 ? 1 : gone >= 1 ? 0 : 0.5 + 0.5 * cos(Double.pi * gone)
        }
        return strength == 0 ? Stimulus.mean : Stimulus.level(time: t, frequency: frequency, strength: strength)
    }

    func tap(at time: Double) {
        guard !isOver, tapTime == nil else { return }
        if time < onset + Self.shortestReaction {
            // The very first seconds are for finding the dot: a tap there is no mistake.
            if !estimator.runs.isEmpty || time > onset - 1 { falseTaps += 1 }
            if falseTaps > Self.falseTapsAllowed {
                end(.failed(String(localized: "Too many taps while the dot was steady. Tap only when you see it flicker.")))
            } else {
                planTrial(after: time)
            }
        } else {
            tapTime = time
        }
    }

    /// The display showed a picture twice at this time. That is visible as a jerk, so the run does not count.
    func pictureMissed(at time: Double) {
        if time > onset - 0.05, time < onset + Stimulus.duration { missedPicture = true }
    }

    private func advance(to time: Double) {
        guard !isOver else { return }
        if let robotTap, time >= robotTap { self.robotTap = nil; tap(at: robotTap) }
        // After a tap the run stays open a little longer, so that a missed picture can still be reported.
        let end = tapTime.map { $0 + 0.3 } ?? onset + Stimulus.duration + Self.answerTime
        if time >= end { closeTrial(at: time) }
    }

    private func closeTrial(at time: Double) {
        if missedPicture {
            repeated += 1
            if repeated > Self.repeatsAllowed {
                return end(.failed(String(localized: "The display misses too many pictures. Close other apps, let the phone cool down, and try again.")))
            }
            return planTrial(after: time)
        }
        if let tapTime { reactions.append(tapTime - onset) }
        estimator.record(seen: tapTime != nil)
        onProgress?(estimator.runs.count)
        guard estimator.isFinished else { return planTrial(after: time) }
        if estimator.estimate < Stimulus.lowest {
            return end(.failed(String(localized: "No value: even slow flicker was missed. Check the brightness and try once more.")))
        }
        if estimator.estimate > Stimulus.highest {
            return end(.failed(String(localized: "No value: flicker was seen at every speed. Tap only when you are sure, and try once more.")))
        }
        let sorted = reactions.sorted()
        end(.finished(TestResult(date: Date(), threshold: estimator.estimate, uncertainty: estimator.uncertainty,
                                 reaction: sorted.isEmpty ? 0 : Int((sorted[sorted.count / 2] * 1000).rounded()),
                                 falseTaps: falseTaps, missedEasy: estimator.missedEasy, repeated: repeated,
                                 runs: estimator.runs)))
    }

    /// The flicker starts after a random wait. The wait is mostly short and sometimes long, and having
    /// waited does not make a start more likely. So the start cannot be guessed.
    private func planTrial(after time: Double) {
        let wait = 1.5 + min(4.5, -1.6 * log(Double.random(in: 0.0001..<1)))
        onset = time + wait
        frequency = estimator.nextFrequency
        tapTime = nil
        missedPicture = false
        if let robot {
            let sees = Double.random(in: 0..<1) < 1 / (1 + exp((frequency - robot) * 1.7))
            robotTap = sees ? onset + Double.random(in: 0.35..<0.7) : nil
        }
    }

    private func end(_ outcome: Outcome) {
        isOver = true
        onOutcome?(outcome)
    }
}
