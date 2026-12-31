import Foundation

/// One finished test.
struct TestResult: Identifiable, Equatable {
    var id: Date { date }
    let date: Date
    /// Frequency in Hz that is seen half of the time.
    let threshold: Double
    /// One standard deviation in Hz.
    let uncertainty: Double
    /// Median time from the start of the flicker to the tap, in milliseconds.
    let reaction: Int
    /// Taps while the dot was steady.
    let falseTaps: Int
    /// Slow flickers that were missed although they are easy to see.
    let missedEasy: Int
    /// Runs that were repeated because the display missed a picture.
    let repeated: Int
    let runs: [Run]

    var isReliable: Bool { falseTaps < 4 && missedEasy < 2 && uncertainty < 1.5 }
}
