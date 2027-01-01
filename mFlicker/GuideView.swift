import SwiftUI

/// What to do, how often, and what the colors mean. Shown at the first start, and again with the button on the first page.
struct GuideView: View {
    /// At the first start, the page closes only with the button, so that nobody misses the warning.
    let isFirstStart: Bool
    let onDone: () -> Void

    var body: some View {
        NavigationStack {
            List {
                Section("Before you start") {
                    Label("Flickering light can trigger seizures in people who are sensitive to it. Do not use the app if this could apply to you, and stop if anything feels odd.", systemImage: "exclamationmark.triangle.fill")
                        .foregroundStyle(.orange)
                }
                Section("Get ready") {
                    Label("Sit down in a quiet place, always with about the same light in the room. Wear your glasses if you need them.", systemImage: "chair")
                    Label("Hold the phone about 40 cm away. That is about the length of your forearm and hand.", systemImage: "ruler")
                    Label("Turn off Low Power Mode, Night Shift, True Tone, and Auto-Brightness. The app sets the brightness itself.", systemImage: "sun.max")
                }
                Section("The test") {
                    Label("Look at the red dot. It is steady at first.", systemImage: "eye")
                    Label { Text("**Tap anywhere as soon as you see it flicker.**") } icon: { Image(systemName: "hand.tap") }
                    Label("If you see no flicker, do nothing. That is normal: some flickers are too fast for everyone.", systemImage: "hand.raised")
                    Label("There are \(Estimator.runsPerTest) flickers. It takes a bit more than a minute.", systemImage: "timer")
                }
                Section {
                    Label("**First week:** once a day, on days when you feel as usual. After \(Assessment.daysNeeded) days with reliable tests, the app knows your usual value.", systemImage: "1.circle")
                    Label("**After that:** once a day, or at least once a week, best at about the same time of day.", systemImage: "2.circle")
                    Label("More than one test a day is fine. Take a break in between, because tired eyes change the value.", systemImage: "pause.circle")
                    Label("If a test was not reliable, repeat it once in a quiet moment.", systemImage: "arrow.counterclockwise")
                } header: { Text("How often") } footer: { Text("These are practical suggestions, not medical advice.") }
                Section("What the result means") {
                    Label("The result is a frequency in Hz. Above it, flickering light looks steady to you. Compare it only with your own values from this phone.", systemImage: "waveform.path")
                    Label("The color shows how far you are below your usual value: green is close to it, red is far below.", systemImage: "circle.lefthalf.filled")
                    Label("One low value alone says little. Being tired is enough to lower it. Repeat the test later.", systemImage: "chart.xyaxis.line")
                }
                Section {
                    Label("mFlicker is not a medical device. If you feel unwell, get medical help, whatever the app shows.", systemImage: "cross.case")
                }
                Section {
                    Button(action: onDone) {
                        Text(isFirstStart ? "I have read this" : "Done").font(.headline).frame(maxWidth: .infinity).padding(.vertical, 6)
                    }
                    .buttonStyle(.borderedProminent).tint(.red)
                    .listRowBackground(Color.clear).listRowInsets(EdgeInsets())
                }
            }
            .navigationTitle(isFirstStart ? "Welcome to mFlicker" : "Instructions")
            .navigationBarTitleDisplayMode(.inline)
        }
        .interactiveDismissDisabled(isFirstStart)
    }
}
