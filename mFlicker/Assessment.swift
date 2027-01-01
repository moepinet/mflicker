import Foundation

/// A rough reading of one result. It compares with the person's own results from earlier days only.
/// The limits are reasoned guesses, they are not taken from a study.
struct Assessment: Equatable {
    /// The colors only say how far the value is below the usual one.
    enum Level { case none, green, yellow, orange, red }

    /// Days with a reliable test before there is a comparison, and how many days back they may be.
    static let daysNeeded = 5, daysKept = 90
    /// Differences in Hz to the person's usual value, from which the next color starts.
    static let yellowFrom = 2.0, orangeFrom = 3.0, redFrom = 4.0

    let level: Level
    /// Hz above (+) or below (-) the usual value, nil without a comparison.
    let difference: Double?
    let title: String
    let text: String

    /// `usual` is nil as long as fewer than `daysNeeded` days are known.
    init(of result: TestResult, knownDays: Int, usual: Double?) {
        guard result.isReliable, let usual else {
            level = .none
            difference = nil
            if result.isReliable {
                title = String(localized: "Not enough days with tests yet")
                text = String(localized: "Day \(knownDays + 1) of \(Self.daysNeeded). The app first learns what is usual for you. Best do these tests on days when you feel well.")
            } else {
                title = String(localized: "Not reliable")
                text = String(localized: "The answers do not fit together. Repeat the test once in a quiet moment.")
            }
            return
        }
        let d = result.threshold - usual
        level = d <= -Self.redFrom ? .red : d <= -Self.orangeFrom ? .orange : d <= -Self.yellowFrom ? .yellow : .green
        difference = d
        title = d < 0 ? String(localized: "\(abs(d).oneDecimal) Hz below your usual value") : String(localized: "\(d.oneDecimal) Hz above your usual value")
        text = String(localized: "Your usual value is \(usual.oneDecimal) Hz.")
    }

    /// Compares every result with the days before it. The usual value is the one that a quarter of these days exceed.
    ///
    /// Each day counts once, with its middle value, however many tests it has. A day far below the usual value does not count:
    /// otherwise a long bad phase would lower the usual value and hide itself.
    /// After a `restart` only later tests count. Earlier results keep the comparison they had.
    static func all(_ results: [TestResult], restart: Date? = nil, calendar: Calendar = .current) -> [TestResult.ID: Assessment] {
        var all: [TestResult.ID: Assessment] = [:]
        for part in Dictionary(grouping: results, by: { test in restart.map { test.date >= $0 } ?? true }).values {
            var known: [(day: Date, value: Double)] = []
            for (day, tests) in Dictionary(grouping: part, by: { calendar.startOfDay(for: $0.date) }).sorted(by: { $0.key < $1.key }) {
                let oldest = calendar.date(byAdding: .day, value: -daysKept, to: day) ?? day
                known.removeAll { $0.day < oldest }
                let usual = known.count < daysNeeded ? nil : quantile(0.75, of: known.map(\.value))
                for test in tests { all[test.id] = Assessment(of: test, knownDays: known.count, usual: usual) }
                let reliable = tests.filter(\.isReliable).map(\.threshold)
                if reliable.isEmpty { continue }
                let value = quantile(0.5, of: reliable)
                if let usual, value <= usual - orangeFrom { continue }
                known.append((day, value))
            }
        }
        return all
    }

    /// Days that count for a comparison from tomorrow on. Below `daysNeeded` the app is still learning.
    static func daysKnown(_ results: [TestResult], restart: Date? = nil, now: Date = Date(), calendar: Calendar = .current) -> Int {
        let oldest = calendar.date(byAdding: .day, value: -daysKept, to: calendar.startOfDay(for: now)) ?? now
        return Set(results.filter { $0.isReliable && $0.date >= max(oldest, restart ?? oldest) }.map { calendar.startOfDay(for: $0.date) }).count
    }

    /// The value that the share `q` of the values stays below, 0.5 for the middle one.
    private static func quantile(_ q: Double, of values: [Double]) -> Double {
        let sorted = values.sorted(), position = q * Double(sorted.count - 1)
        let i = Int(position), rest = position - Double(i)
        return i + 1 < sorted.count ? sorted[i] * (1 - rest) + sorted[i + 1] * rest : sorted[i]
    }
}

extension Double {
    /// For the screen, with the decimal sign of the phone: 45.2 or 45,2. The file results.csv always has a point.
    var oneDecimal: String { formatted(.number.precision(.fractionLength(1))) }
}
