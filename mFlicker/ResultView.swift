import SwiftUI
import Charts

/// Overview of one test: the rough assessment, the value, and every single flicker.
struct ResultView: View {
    let result: TestResult
    let assessment: Assessment
    /// All results, for the share button.
    let file: URL

    var body: some View {
        List {
            Section {
                VStack(alignment: .leading, spacing: 8) {
                    Label { Text(assessment.title) } icon: {
                        Image(systemName: assessment.level.symbol).foregroundStyle(assessment.level.color)
                    }
                    .font(.title3.bold())
                    Text(assessment.text)
                }
                .padding(.vertical, 4)
            } footer: {
                Text("A rough comparison with your own earlier tests, not a diagnosis.")
            }
            Section("Value") {
                HStack(alignment: .firstTextBaseline) {
                    Text(verbatim: "\(result.threshold.oneDecimal) Hz")
                        .font(.system(size: 44, weight: .semibold, design: .rounded))
                    Text(verbatim: "± \(result.uncertainty.oneDecimal)").font(.title3).foregroundStyle(.secondary)
                }
                LabeledContent("Reaction time", value: "\(result.reaction) ms")
                LabeledContent("Taps without flicker", value: "\(result.falseTaps)")
                LabeledContent("Clear flickers missed", value: "\(result.missedEasy)")
            }
            if !result.runs.isEmpty {
                Section {
                    chart.frame(height: 210).padding(.vertical, 6)
                } header: { Text("All \(result.runs.count) flickers") } footer: {
                    Text("The line is your value: you see slower flicker below it and no flicker above it.")
                }
            }
        }
        .navigationTitle(result.date.formatted(date: .abbreviated, time: .shortened))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar { ToolbarItem(placement: .topBarTrailing) { ShareLink(item: file) } }
    }

    private var chart: some View {
        let seen = String(localized: "Seen"), notSeen = String(localized: "Not seen")
        let speeds = result.runs.map(\.frequency) + [result.threshold]
        return Chart {
            RuleMark(y: .value("Hz", result.threshold))
                .foregroundStyle(.red).lineStyle(StrokeStyle(lineWidth: 1.5, dash: [5, 4]))
            ForEach(Array(result.runs.enumerated()), id: \.offset) { index, run in
                PointMark(x: .value("Flicker", index + 1), y: .value("Hz", run.frequency))
                    .foregroundStyle(by: .value("Answer", run.seen ? seen : notSeen))
                    .symbol(by: .value("Answer", run.seen ? seen : notSeen))
                    .symbolSize(70)
            }
        }
        .chartForegroundStyleScale([seen: Color.green, notSeen: Color.gray])
        .chartSymbolScale([seen: BasicChartSymbolShape.circle, notSeen: BasicChartSymbolShape.cross])
        .chartXScale(domain: 0.5...(Double(result.runs.count) + 0.5))
        .chartXAxis { AxisMarks(values: .stride(by: 2)) }
        .chartYScale(domain: (speeds.min()! - 2)...(speeds.max()! + 2))
        .chartYAxisLabel("Hz")
    }
}

extension Assessment.Level {
    var color: Color {
        switch self {
        case .none: .gray
        case .green: .green
        case .yellow: .yellow
        case .orange: .orange
        case .red: .red
        }
    }

    var symbol: String { self == .none ? "circle.dotted" : "circle.fill" }
}
