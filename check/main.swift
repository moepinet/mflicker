// Checks the two calculations of the app without a phone:
//   cd ../mFlicker && swiftc -O Stimulus.swift Estimator.swift TestResult.swift Assessment.swift ../check/main.swift -o /tmp/check && /tmp/check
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

print("\nAssessment after 10 earlier tests, own value 40 Hz that varies by 1.2 Hz from day to day (4000 each)")
print("  today    usual   a bit lower   clearly lower   not reliable")
for drop in [0.0, 2, 3, 4, 5, 7] {
    var count: [String: Int] = [:]
    for _ in 0..<4000 {
        let now = Date()
        let earlier = (1...10).map { test(truth: 40 + 1.2 * normal(), width: 1.2, date: now.addingTimeInterval(-86_400 * Double($0))) }
        let today = test(truth: 40 - drop + (drop == 0 ? 1.2 * normal() : 0), width: 1.2, date: now)
        count[Assessment(of: today, earlier: earlier).title, default: 0] += 1
    }
    let share = ["Usual for you", "A bit lower than usual", "Clearly lower than usual", "Not reliable"].map { Double(count[$0] ?? 0) / 40 }
    print(String(format: "  -%.0f Hz  %5.1f %%  %8.1f %%  %11.1f %%  %11.1f %%", drop, share[0], share[1], share[2], share[3]))
}
