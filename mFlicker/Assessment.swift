import Foundation

/// A rough reading of one result. It compares with the person's own results from earlier days only.
/// The limits are reasoned guesses, they are not taken from a study.
struct Assessment: Equatable {
    /// The colors only say how far the value is below the usual one.
    enum Level { case none, green, yellow, orange, red }

    /// Days with a reliable test before the usual value is good enough for colors, and how many days back they may be.
    static let daysNeeded = 5, daysKept = 90
    /// Differences in Hz to the person's usual value, from which the next color starts.
    static let yellowFrom = 2.0, orangeFrom = 3.0, redFrom = 4.0

    let level: Level
    /// Hz above (+) or below (-) the usual value, nil without a comparison.
    let difference: Double?
    let title: String
    let text: String

    /// `usual` is nil if no earlier day is known. With fewer than `daysNeeded` days there is a difference, but no color.
    init(of result: TestResult, knownDays: Int, usual: Double?) {
        guard result.isReliable, let usual else {
            level = .none
            difference = nil
            if result.isReliable {
                title = String(localized: "No comparison yet")
                text = String(localized: "The app compares a test with the days before it. It starts with the next day on which you do a test. Best do the first tests on days when you feel well.")
            } else {
                title = String(localized: "Not reliable")
                text = String(localized: "The answers do not fit together. Repeat the test once in a quiet moment.")
            }
            return
        }
        let d = result.threshold - usual
        let isEnough = knownDays >= Self.daysNeeded
        level = !isEnough ? .none : d <= -Self.redFrom ? .red : d <= -Self.orangeFrom ? .orange : d <= -Self.yellowFrom ? .yellow : .green
        difference = d
        title = d < 0 ? String(localized: "\(abs(d).oneDecimal) Hz below your usual value") : String(localized: "\(d.oneDecimal) Hz above your usual value")
        text = isEnough ? String(localized: "Your usual value is \(usual.oneDecimal) Hz.")
            : String(localized: "Your usual value so far is \(usual.oneDecimal) Hz, from \(knownDays) of \(Self.daysNeeded) days. There is no color yet, because this estimate is not reliable enough.")
    }

    /// Compares every result with the days before it. The usual value is the one that a quarter of these days exceed.
    ///
    /// Each day counts once, with its middle value, however many tests it has. A day far below the usual value does not count:
    /// otherwise a long bad phase would lower the usual value and hide itself.
    /// This starts only with `daysNeeded` days, so that one high value at the beginning cannot keep all others out.
    /// After a `restart` only later tests count. Earlier results keep the comparison they had.
    static func all(_ results: [TestResult], restart: Date? = nil, calendar: Calendar = .current) -> [TestResult.ID: Assessment] {
        let parts = Dictionary(grouping: results) { test in restart.map { test.date >= $0 } ?? true }
        return parts.values.reduce(into: [:]) { $0.merge(compare($1, calendar).all) { first, _ in first } }
    }

    /// The usual value as it stands now, today included, and the number of days behind it. Below `daysNeeded` it is a first estimate.
    static func soFar(_ results: [TestResult], restart: Date? = nil, now: Date = Date(), calendar: Calendar = .current) -> (days: Int, usual: Double?) {
        let oldest = calendar.date(byAdding: .day, value: -daysKept, to: calendar.startOfDay(for: now)) ?? now
        let known = compare(results.filter { test in restart.map { test.date >= $0 } ?? true }, calendar).known.filter { $0.day >= oldest }
        return (known.count, usualValue(known))
    }

    private typealias Day = (day: Date, value: Double)

    private static func compare(_ results: [TestResult], _ calendar: Calendar) -> (all: [TestResult.ID: Assessment], known: [Day]) {
        var all: [TestResult.ID: Assessment] = [:], known: [Day] = []
        for (day, tests) in Dictionary(grouping: results, by: { calendar.startOfDay(for: $0.date) }).sorted(by: { $0.key < $1.key }) {
            let oldest = calendar.date(byAdding: .day, value: -daysKept, to: day) ?? day
            known.removeAll { $0.day < oldest }
            let usual = usualValue(known)
            for test in tests { all[test.id] = Assessment(of: test, knownDays: known.count, usual: usual) }
            let reliable = tests.filter(\.isReliable).map(\.threshold)
            if reliable.isEmpty { continue }
            let value = quantile(0.5, of: reliable)
            if known.count >= daysNeeded, let usual, value <= usual - orangeFrom { continue }
            known.append((day, value))
        }
        return (all, known)
    }

    private static func usualValue(_ known: [Day]) -> Double? { known.isEmpty ? nil : quantile(0.75, of: known.map(\.value)) }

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
