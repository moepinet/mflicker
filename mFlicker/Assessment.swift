import Foundation

/// A rough reading of one result. It compares with the person's own earlier results only.
/// The limits are reasoned guesses, they are not taken from a study.
struct Assessment: Equatable {
    enum Level { case none, usual, watch, conspicuous }

    static let resultsNeeded = 5
    /// Difference in Hz to the person's usual good value.
    static let slightlyLower = 2.5
    static let clearlyLower = 4.0

    let level: Level
    let title: String
    let text: String

    init(of result: TestResult, earlier: [TestResult]) {
        guard result.isReliable else {
            level = .watch
            title = "Not reliable"
            text = "The answers do not fit together. Repeat the test once in a quiet moment."
            return
        }
        let known = earlier.filter { $0.isReliable && result.date.timeIntervalSince($0.date) < 90 * 86_400 }
        guard known.count >= Self.resultsNeeded else {
            level = .none
            title = "No comparison yet"
            text = "Test \(known.count + 1) of \(Self.resultsNeeded). The app first learns what is usual for you. Best do these tests on days when you feel well."
            return
        }
        let difference = result.threshold - Self.usualValue(of: known)
        let distance = String(format: "%.1f Hz", abs(difference))
        if difference <= -Self.clearlyLower {
            level = .conspicuous
            title = "Clearly lower than usual"
            text = "\(distance) below your usual value. Repeat the test once. The app cannot tell the reason, and a number does not replace a doctor."
        } else if difference <= -Self.slightlyLower {
            level = .watch
            title = "A bit lower than usual"
            text = "\(distance) below your usual value. Being tired or a different room light can do that. Repeat the test later."
        } else {
            level = .usual
            title = "Usual for you"
            text = "Close to your usual value. If you feel unwell, trust that and not the number."
        }
    }

    /// The value that a quarter of the tests exceed. Bad days pull it down much less than the mean.
    static func usualValue(of results: [TestResult]) -> Double {
        let sorted = results.map(\.threshold).sorted()
        let position = 0.75 * Double(sorted.count - 1)
        let i = Int(position), rest = position - Double(i)
        return i + 1 < sorted.count ? sorted[i] * (1 - rest) + sorted[i + 1] * rest : sorted[i]
    }
}
