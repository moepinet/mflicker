import SwiftUI
import Charts

/// Overview of one test: the rough assessment, the value, and every single flicker.
struct ResultView: View {
    let result: TestResult
    let assessment: Assessment

    var body: some View {
        List {
            Section {
                VStack(alignment: .leading, spacing: 8) {
                    Label(assessment.title, systemImage: assessment.level.symbol)
                        .font(.title3.bold()).foregroundStyle(assessment.level.color)
                    Text(assessment.text)
                }
                .padding(.vertical, 4)
            } footer: {
                Text("A rough comparison with your own earlier tests, not a diagnosis.")
            }
            Section("Value") {
                HStack(alignment: .firstTextBaseline) {
                    Text(String(format: "%.1f Hz", result.threshold))
                        .font(.system(size: 44, weight: .semibold, design: .rounded))
                    Text(String(format: "± %.1f", result.uncertainty)).font(.title3).foregroundStyle(.secondary)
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
    }

    private var chart: some View {
        let speeds = result.runs.map(\.frequency) + [result.threshold]
        return Chart {
            RuleMark(y: .value("Hz", result.threshold))
                .foregroundStyle(.red).lineStyle(StrokeStyle(lineWidth: 1.5, dash: [5, 4]))
            ForEach(Array(result.runs.enumerated()), id: \.offset) { index, run in
                PointMark(x: .value("Flicker", index + 1), y: .value("Hz", run.frequency))
                    .foregroundStyle(by: .value("Answer", run.seen ? "Seen" : "Not seen"))
                    .symbol(by: .value("Answer", run.seen ? "Seen" : "Not seen"))
                    .symbolSize(70)
            }
        }
        .chartForegroundStyleScale(["Seen": Color.green, "Not seen": Color.gray])
        .chartSymbolScale(["Seen": BasicChartSymbolShape.circle, "Not seen": BasicChartSymbolShape.cross])
        .chartXScale(domain: 0.5...(Double(result.runs.count) + 0.5))
        .chartXAxis { AxisMarks(values: .stride(by: 2)) }
        .chartYScale(domain: (speeds.min()! - 2)...(speeds.max()! + 2))
        .chartYAxisLabel("Hz")
    }
}

extension Assessment.Level {
    var color: Color {
        switch self {
        case .none: .secondary
        case .usual: .green
        case .watch: .orange
        case .conspicuous: .red
        }
    }

    var symbol: String {
        switch self {
        case .none: "hourglass"
        case .usual: "checkmark.circle"
        case .watch: "exclamationmark.circle"
        case .conspicuous: "exclamationmark.triangle"
        }
    }
}
