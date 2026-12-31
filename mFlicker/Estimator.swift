import Foundation

/// One flicker and the answer to it.
struct Run: Equatable {
    let frequency: Double
    let seen: Bool
}

/// Estimates the threshold from all answers so far and chooses the next frequency.
///
/// It keeps a weight for every possible threshold. Each answer lowers the weights that do not fit to it.
/// The next flicker is shown at the current estimate, because an answer there says the most.
struct Estimator {
    /// Every test has exactly this many flickers.
    static let runsPerTest = 14
    /// Every fourth flicker is this much slower than the estimate. It should be easy to see and shows
    /// whether the person still pays attention.
    static let easyDistance = 6.0

    private static let candidates = Array(stride(from: 20.0, through: 58.0, by: 0.25))

    private(set) var runs: [Run] = []
    private var weights = [Double](repeating: 1, count: candidates.count)
    private let start: Double

    /// `start` is the frequency of the first flicker. It should be easy to see.
    init(start: Double = 32) {
        self.start = min(38, max(28, start))
    }

    /// Chance that a person with this threshold sees a flicker, including slips of 2 to 3 percent.
    static func chance(at frequency: Double, threshold: Double) -> Double {
        0.02 + 0.95 / (1 + exp(1.4 * (frequency - threshold)))
    }

    var isFinished: Bool { runs.count >= Self.runsPerTest }

    var nextFrequency: Double {
        guard !runs.isEmpty else { return start }
        let isEasy = runs.count % 4 == 3
        let wanted = isEasy ? estimate - Self.easyDistance : estimate
        let rounded = (wanted * 2).rounded() / 2
        return min(Stimulus.highest, max(Stimulus.lowest, rounded))
    }

    mutating func record(seen: Bool) {
        let run = Run(frequency: nextFrequency, seen: seen)
        for (i, threshold) in Self.candidates.enumerated() {
            let p = Self.chance(at: run.frequency, threshold: threshold)
            weights[i] *= seen ? p : 1 - p
        }
        runs.append(run)
    }

    /// Weighted mean of all possible thresholds in Hz.
    var estimate: Double {
        zip(Self.candidates, weights).reduce(0) { $0 + $1.0 * $1.1 } / weights.reduce(0, +)
    }

    /// How far the true value may lie from the estimate, in Hz (one standard deviation).
    var uncertainty: Double {
        let mean = estimate
        let sum = zip(Self.candidates, weights).reduce(0) { $0 + ($1.0 - mean) * ($1.0 - mean) * $1.1 }
        return (sum / weights.reduce(0, +)).squareRoot()
    }

    /// Flickers that were missed although they were at least 4 Hz slower than the threshold.
    var missedEasy: Int { runs.filter { !$0.seen && $0.frequency < estimate - 4 }.count }
}
