import Foundation

/// Keeps the results in Documents/results.csv, one readable line per test.
@MainActor
final class ResultStore: ObservableObject {
    @Published private(set) var results: [TestResult] = [] { didSet { compare() } }
    /// From here on the app learns the usual value anew, nil if the user never asked for that.
    @Published private(set) var restart = UserDefaults.standard.object(forKey: "comparisonRestart") as? Date { didSet { compare() } }
    private var assessments: [TestResult.ID: Assessment] = [:]

    private static let header = "date,threshold_hz,uncertainty_hz,reaction_ms,false_taps,missed_easy,repeated,runs"
    let file: URL
    private let format: DateFormatter = {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.dateFormat = "yyyy-MM-dd HH:mm:ss"
        return f
    }()

    init(file: URL = URL.documentsDirectory.appending(path: "results.csv")) {
        self.file = file
        load()
    }

    func add(_ result: TestResult) {
        results.append(result)
        save()
    }

    func delete(_ result: TestResult) {
        results.removeAll { $0.id == result.id }
        save()
    }

    /// Compares this result with the person's usual value on that day.
    func assessment(of result: TestResult) -> Assessment { assessments[result.id] ?? Assessment(of: result, knownDays: 0, usual: nil) }

    /// Only tests from now on count for the comparison. All results stay.
    func restartComparison() {
        let now = Date()
        UserDefaults.standard.set(now, forKey: "comparisonRestart")
        restart = now
    }

    /// The usual value as it stands now and the days behind it, for the hint on the home page.
    var soFar: (days: Int, usual: Double?) { Assessment.soFar(results, restart: restart) }

    private func compare() { assessments = Assessment.all(results, restart: restart) }

    private func load() {
        guard let text = try? String(contentsOf: file, encoding: .utf8) else { return }
        results = text.split(separator: "\n").dropFirst().compactMap { line in
            let c = line.split(separator: ",").map(String.init)
            guard c.count >= 7, let date = format.date(from: c[0]), let hz = Double(c[1]), let uncertainty = Double(c[2]),
                  let reaction = Int(c[3]), let taps = Int(c[4]), let missed = Int(c[5]), let repeated = Int(c[6])
            else { return nil }
            // The first version had no list of runs and wrote the number of runs instead of the missed ones.
            let isOld = c.count == 7
            return TestResult(date: date, threshold: hz, uncertainty: uncertainty, reaction: reaction, falseTaps: taps,
                              missedEasy: isOld ? 0 : missed, repeated: repeated, runs: isOld ? [] : Self.runs(from: c[7]))
        }
    }

    /// Runs are written like "32.0y 45.0n": frequency in Hz, then y for seen or n for not seen.
    private static func text(of runs: [Run]) -> String {
        runs.map { String(format: "%.1f", $0.frequency) + ($0.seen ? "y" : "n") }.joined(separator: " ")
    }

    private static func runs(from text: String) -> [Run] {
        text.split(separator: " ").compactMap { word in
            Double(word.dropLast()).map { Run(frequency: $0, seen: word.last == "y") }
        }
    }

    private func save() {
        let lines = results.map { r in
            [format.string(from: r.date), String(format: "%.2f", r.threshold), String(format: "%.2f", r.uncertainty),
             "\(r.reaction)", "\(r.falseTaps)", "\(r.missedEasy)", "\(r.repeated)", Self.text(of: r.runs)].joined(separator: ",")
        }
        let text = ([Self.header] + lines).joined(separator: "\n") + "\n"
        try? text.write(to: file, atomically: true, encoding: .utf8)
    }
}
