import SwiftUI
import Charts

struct HomeView: View {
    @EnvironmentObject private var store: ResultStore
    @State private var isTesting = false
    @State private var showsAbout = false
    @State private var showsSending = false
    @State private var showsGuide = false
    @AppStorage("guideWasRead") private var guideWasRead = false
    @State private var message: String?
    @State private var path: [Date] = []

    /// "-robot 39" as a launch argument lets an invented observer with a threshold of 39 Hz do the test.
    private let robot = UserDefaults.standard.string(forKey: "robot").flatMap(Double.init)

    var body: some View {
        NavigationStack(path: $path) {
            List {
                Section {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Look at the red dot. It is steady at first. **Tap anywhere as soon as you see it flicker.** If you see no flicker, do nothing.")
                        Text("\(Estimator.runsPerTest) flickers, a bit more than a minute. Always use the same screen, the same room light, and about 40 cm of distance. Turn off Night Shift, True Tone, and Auto-Brightness.")
                            .font(.footnote).foregroundStyle(.secondary)
                        Text("Flickering light can trigger seizures in people who are sensitive to it. Stop if anything feels odd.")
                            .font(.footnote).foregroundStyle(.secondary)
                    }
                    .padding(.vertical, 4)
                    Button { message = nil; isTesting = true } label: {
                        Text("Start").font(.headline).frame(maxWidth: .infinity).padding(.vertical, 6)
                    }
                    .buttonStyle(.borderedProminent).tint(.red)
                    .listRowSeparator(.hidden)
                    Button("Instructions", systemImage: "questionmark.circle") { showsGuide = true }
                }
                if let message {
                    Section { Label(message, systemImage: "exclamationmark.triangle").foregroundStyle(.orange) }
                }
                if let firstEstimate { Section { Label(firstEstimate, systemImage: "calendar") } }
                if store.results.count >= 2 {
                    Section("Course") { chart.frame(height: 170).padding(.vertical, 6) }
                }
                if !store.results.isEmpty {
                    Section("All tests") {
                        ForEach(store.results.reversed()) { result in
                            NavigationLink(value: result.id) { ResultRow(result: result, assessment: store.assessment(of: result)) }
                                .swipeActions { Button("Delete", role: .destructive) { store.delete(result) } }
                        }
                    }
                    Section {
                        ShareLink("Share all results …", item: store.file)
                        Button("Send results to the developer …", systemImage: "envelope") { showsSending = true }
                    } footer: { Text("AirDrop and other ways to share. The mail to the developer is optional, and you send it yourself.") }
                }
            }
            .navigationTitle("mFlicker")
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button { showsAbout = true } label: { Image(systemName: "info.circle") }.accessibilityLabel("About and privacy")
                }
                if !store.results.isEmpty {
                    ToolbarItem(placement: .topBarTrailing) { ShareLink(item: store.file) }
                }
            }
            .sheet(isPresented: $showsAbout) { AboutView() }
            .sheet(isPresented: $showsGuide) { GuideView(isFirstStart: !guideWasRead) { guideWasRead = true; showsGuide = false } }
            .sheet(isPresented: $showsSending) { SendResultsView(file: store.file, count: store.results.count) }
            .navigationDestination(for: Date.self) { id in
                if let result = store.results.first(where: { $0.id == id }) {
                    ResultView(result: result, assessment: store.assessment(of: result), file: store.file)
                }
            }
        }
        .fullScreenCover(isPresented: $isTesting) {
            TestScreen(usual: store.results.last?.threshold, robot: robot) { outcome in
                isTesting = false
                switch outcome {
                case .finished(let result): store.add(result); path = [result.id]
                case .failed(let text): message = text
                case nil: break
                }
            }
        }
        .onAppear { if UserDefaults.standard.bool(forKey: "autostart") { isTesting = true } else if !guideWasRead { showsGuide = true } }
    }

    /// The usual value from the first day on, with the days that are missing for a reliable one. Nil once there are enough.
    private var firstEstimate: String? {
        let (days, usual) = store.soFar
        guard !store.results.isEmpty, days < Assessment.daysNeeded else { return nil }
        let missing = String(localized: "For a reliable estimate, \(Assessment.daysNeeded - days) more days with tests are missing.")
        return usual.map { String(localized: "Your usual value so far is \($0.oneDecimal) Hz.") + " " + missing } ?? missing
    }

    private var chart: some View {
        let values = store.results.map(\.threshold)
        return Chart(store.results) { result in
            LineMark(x: .value("Date", result.date), y: .value("Hz", result.threshold))
                .foregroundStyle(.gray.opacity(0.5))
            PointMark(x: .value("Date", result.date), y: .value("Hz", result.threshold))
                .foregroundStyle(store.assessment(of: result).level.color)
        }
        .chartYScale(domain: ((values.min() ?? 30) - 3)...((values.max() ?? 45) + 3))
        .chartYAxisLabel("Hz")
    }
}

private struct ResultRow: View {
    let result: TestResult
    let assessment: Assessment

    var body: some View {
        HStack {
            Image(systemName: assessment.level.symbol).foregroundStyle(assessment.level.color)
            Text(result.date, format: .dateTime.day().month().hour().minute())
            Spacer()
            if let difference = assessment.difference {
                Text(difference.formatted(.number.precision(.fractionLength(1)).sign(strategy: .always()))).monospacedDigit().foregroundStyle(.secondary)
            }
            Text(verbatim: "\(result.threshold.oneDecimal) Hz").monospacedDigit().font(.headline)
        }
    }
}
