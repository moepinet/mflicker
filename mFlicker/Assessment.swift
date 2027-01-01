import Foundation

/// A rough reading of one result. It compares with the person's own earlier results only.
/// The limits are reasoned guesses, they are not taken from a study.
struct Assessment: Equatable {
    /// The colors only say how far the value is below the usual one.
    enum Level { case none, green, yellow, orange, red }

    static let resultsNeeded = 5
    /// Differences in Hz to the person's usual value, from which the next color starts.
    static let yellowFrom = 2.0, orangeFrom = 3.0, redFrom = 4.0

    let level: Level
    /// Hz above (+) or below (-) the usual value, nil without a comparison.
    let difference: Double?
    let title: String
    let text: String

    init(of result: TestResult, earlier: [TestResult]) {
        let known = earlier.filter { $0.isReliable && result.date.timeIntervalSince($0.date) < 90 * 86_400 }
        guard result.isReliable, known.count >= Self.resultsNeeded else {
            level = .none
            difference = nil
            if result.isReliable {
                title = String(localized: "No comparison yet")
                text = String(localized: "Test \(known.count + 1) of \(Self.resultsNeeded). The app first learns what is usual for you. Best do these tests on days when you feel well.")
            } else {
                title = String(localized: "Not reliable")
                text = String(localized: "The answers do not fit together. Repeat the test once in a quiet moment.")
            }
            return
        }
        let usual = Self.usualValue(of: known), d = result.threshold - usual
        level = d <= -Self.redFrom ? .red : d <= -Self.orangeFrom ? .orange : d <= -Self.yellowFrom ? .yellow : .green
        difference = d
        title = d < 0 ? String(localized: "\(abs(d).oneDecimal) Hz below your usual value") : String(localized: "\(d.oneDecimal) Hz above your usual value")
        text = String(localized: "Your usual value is \(usual.oneDecimal) Hz.")
    }

    /// The value that a quarter of the tests exceed. Bad days pull it down much less than the mean.
    static func usualValue(of results: [TestResult]) -> Double {
        let sorted = results.map(\.threshold).sorted()
        let position = 0.75 * Double(sorted.count - 1)
        let i = Int(position), rest = position - Double(i)
        return i + 1 < sorted.count ? sorted[i] * (1 - rest) + sorted[i + 1] * rest : sorted[i]
    }
}

extension Double {
    /// For the screen, with the decimal sign of the phone: 45.2 or 45,2. The file results.csv always has a point.
    var oneDecimal: String { formatted(.number.precision(.fractionLength(1))) }
}
