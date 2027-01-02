// Checks the two calculations of the app without a phone:
//   cd ../mFlicker && swiftc -O Stimulus.swift Estimator.swift TestResult.swift Assessment.swift LightCheck.swift ../check/main.swift -o /tmp/check && /tmp/check
import Foundation

/// Amplitude of the light at `f` Hz, relative to the mean, for pictures that stand still for 1/120 s.
func amplitude(of f: Double, playing frequency: Double, strength: (Double) -> Double, seconds: Double) -> Double {
    let perFrame = 40, n = Int(seconds * Stimulus.frameRate)
    var re = 0.0, im = 0.0
    for i in 0..<n {
        let t = Double(i) / Stimulus.frameRate
        let v = Stimulus.level(time: t, frequency: frequency, strength: strength(t)) / Stimulus.mean - 1
        for k in 0..<perFrame {
            let w = 2 * Double.pi * f * (t + (Double(k) + 0.5) / Double(perFrame) / Stimulus.frameRate)
            re += v * cos(w); im += v * sin(w)
        }
    }
    return 2 * (re * re + im * im).squareRoot() / Double(n * perFrame)
}

print("Light that reaches the eye while the flicker runs (share of the mean brightness)")
print("   shown      at f   mirror (120-f)   strongest below 20 Hz")
for f in [25.0, 30, 35, 38.5, 39, 39.1, 42, 45, 50, 53] {
    let at = amplitude(of: f, playing: f, strength: { _ in 1 }, seconds: 10)
    let mirror = amplitude(of: 120 - f, playing: f, strength: { _ in 1 }, seconds: 10)
    let low = stride(from: 1.0, through: 20, by: 0.1).map { amplitude(of: $0, playing: f, strength: { _ in 1 }, seconds: 10) }.max()!
    print(String(format: "%6.1f Hz   %5.3f   %5.3f at %4.1f    %7.5f", f, at, mirror, 120 - f, low))
}
print("\nStrongest slow part (1 to 20 Hz) caused by the start and the end of one flicker of 1.8 s")
for f in [30.0, 39, 45] {
    let soft = stride(from: 1.0, through: 20, by: 0.25).map { amplitude(of: $0, playing: f, strength: Stimulus.envelope, seconds: Stimulus.duration) }.max()!
    let hard = stride(from: 1.0, through: 20, by: 0.25).map { amplitude(of: $0, playing: f, strength: { _ in 1 }, seconds: 1.79) }.max()!
    print(String(format: "%6.1f Hz   with fades %7.5f   sudden %7.5f", f, soft, hard))
}

/// One test with an invented observer. `width` says how much the answers scatter around the threshold.
func test(truth: Double, width: Double, slips: Double = 0.02, date: Date = Date()) -> TestResult {
    var e = Estimator()
    while !e.isFinished {
        let p = 1 / (1 + exp((e.nextFrequency - truth) / width * 1.7))
        e.record(seen: Double.random(in: 0..<1) < slips + (1 - 2 * slips) * p)
    }
    return TestResult(date: date, threshold: e.estimate, uncertainty: e.uncertainty, reaction: 500, falseTaps: 0,
                      missedEasy: e.missedEasy, repeated: 0, runs: e.runs)
}

func normal() -> Double {
    (-2 * log(Double.random(in: 1e-12..<1))).squareRoot() * cos(2 * Double.pi * Double.random(in: 0..<1))
}

print("\nTests with invented observers (\(Estimator.runsPerTest) flickers each, 4000 tests per line)")
print("  true Hz   answers scatter   result   scatter of result   stated uncertainty   not reliable")
for truth in [28.0, 32, 36, 39, 42, 46] {
    for width in [0.7, 1.5] {
        let all = (0..<4000).map { _ in test(truth: truth, width: width) }
        let m = all.map(\.threshold).reduce(0, +) / 4000
        let sd = (all.reduce(0) { $0 + ($1.threshold - m) * ($1.threshold - m) } / 3999).squareRoot()
        let stated = all.map(\.uncertainty).reduce(0, +) / 4000
        print(String(format: "%8.1f %14.1f %11.2f %14.2f %18.2f %18.1f %%", truth, width, m, sd, stated, Double(all.filter { !$0.isReliable }.count) / 40))
    }
}

print("\nAssessment after 10 earlier days, own value 40 Hz that varies by 1.2 Hz from day to day (4000 each)")
print("  today     green    yellow    orange       red   no color")
for drop in [0.0, 2, 3, 4, 5, 7] {
    var count: [Assessment.Level: Int] = [:]
    for _ in 0..<4000 {
        let now = Date()
        let earlier = (1...10).map { test(truth: 40 + 1.2 * normal(), width: 1.2, date: now.addingTimeInterval(-86_400 * Double($0))) }
        let today = test(truth: 40 - drop + (drop == 0 ? 1.2 * normal() : 0), width: 1.2, date: now)
        count[Assessment.all(earlier + [today])[today.id]!.level, default: 0] += 1
    }
    let share = [Assessment.Level.green, .yellow, .orange, .red, .none].map { Double(count[$0] ?? 0) / 40 }
    print(String(format: "  -%.0f Hz %7.1f %% %7.1f %% %7.1f %% %7.1f %% %7.1f %%", drop, share[0], share[1], share[2], share[3], share[4]))
}

// A fixed example. android/check/Check.kt has the same one, and both apps must give these numbers.
let first = Calendar.current.date(from: DateComponents(year: 2027, month: 3, day: 1))!
func at(_ day: Int, _ hour: Int, _ hz: Double, falseTaps: Int = 0) -> TestResult {
    let date = Calendar.current.date(byAdding: DateComponents(day: day - 1, hour: hour), to: first)!
    return TestResult(date: date, threshold: hz, uncertainty: 0.6, reaction: 500, falseTaps: falseTaps, missedEasy: 0, repeated: 0, runs: [])
}
let example = [at(1, 8, 41), at(1, 12, 43), at(1, 18, 42.5), at(2, 8, 42), at(2, 18, 41), at(3, 8, 43), at(3, 9, 30, falseTaps: 5), at(4, 8, 40.5), at(5, 8, 42),
               at(6, 8, 38), at(6, 18, 39), at(7, 8, 41), at(8, 8, 42), at(8, 18, 42), at(95, 8, 42)]
func line(_ restart: Date?) -> String {
    let all = Assessment.all(example, restart: restart)
    return example.map { all[$0.id]!.difference.map { String(format: "%.3f", $0) } ?? "-" }.joined(separator: " ")
}
let plain = line(nil), restarted = line(at(8, 12, 0).date)
precondition(plain == "- - - -0.500 -1.500 0.750 - -2.250 -0.625 -4.500 -3.500 -1.500 -0.375 -0.375 0.000", plain)
precondition(restarted == "- - - -0.500 -1.500 0.750 - -2.250 -0.625 -4.500 -3.500 -1.500 -0.375 - 0.000", restarted)
precondition(Assessment.soFar(Array(example.prefix(3)), now: at(1, 20, 0).date) == (1, 42.5) && Assessment.soFar(Array(example.prefix(9)), now: at(5, 20, 0).date) == (5, 42.5))
precondition(Assessment.soFar(Array(example.prefix(14)), restart: at(8, 12, 0).date, now: at(9, 8, 0).date) == (1, 42) && Assessment.soFar([]) == (0, nil))
let colors = Assessment.all(example)   // colors only for days 6 to 8, with at least 5 days before them
precondition(example.enumerated().allSatisfy { (colors[$1.id]!.level != .none) == (9...13).contains($0) })
print("\nFixed example: as expected")

// The sequence for the camera. check/light.py has the same steps and frequencies.
precondition(LightCheck.length == 35 && LightCheck.level(time: -0.1) == nil && LightCheck.level(time: 35) == nil)
precondition(LightCheck.level(time: 0.2) == 1 && LightCheck.level(time: 0.7) == 0 && LightCheck.level(time: 3.2) == 0.5 && LightCheck.level(time: 6.7) == 0.5)
precondition(LightCheck.level(time: 7.01)! == Stimulus.level(time: 7.01 - 7, frequency: 25, strength: 1) && LightCheck.level(time: 34.7) == 0.5)
let sequence = (0..<4200).map { LightCheck.level(time: Double($0) / 120)! }
precondition(sequence.allSatisfy { (0...1).contains($0) })
print("Light check: as expected, 35 s, brightness always between 0 and 1")

print("\nA bad phase: 20 days at 40 Hz, then 30 days at 36 Hz with one test each (1000 each)")
var lasts = 0.0, seen = 0.0
for _ in 0..<1000 {
    let days = (0..<50).map { test(truth: ($0 < 20 ? 40 : 36) + 1.2 * normal(), width: 1.2, date: Calendar.current.date(byAdding: .day, value: $0, to: first)!) }
    let all = Assessment.all(days), d = days.suffix(5).compactMap { r in all[r.id]!.difference.map { r.threshold - $0 } }
    lasts += d.reduce(0, +) / Double(max(d.count, 1)) / 1000
    seen += Double(days.suffix(5).filter { all[$0.id]!.level == .orange || all[$0.id]!.level == .red }.count) / 5000
}
print(String(format: "  usual value at the end %.1f Hz, orange or red on %.0f %% of the last 5 days", lasts, 100 * seen))
