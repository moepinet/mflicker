import SwiftUI

/// What the test measures, how to do it, and what happens to the results (nothing leaves the phone).
struct AboutView: View {
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                Section("What it measures") {
                    Text("A light that flickers fast enough looks steady. The frequency at which this happens is called the critical flicker frequency. It differs from person to person, and for one person it changes a little from day to day, for example when they are tired.")
                    Text("mFlicker finds this frequency for you: a red dot starts to flicker at a random moment, and you tap when you see it. After \(Estimator.runsPerTest) flickers you get a value in Hz.")
                }
                Section("How to get useful values") {
                    Text("Always use the same phone, the same room light, and about 40 cm of distance. Turn off Night Shift, True Tone, and Auto-Brightness.")
                    Text("Compare only your own values from the same phone. The numbers are not comparable with those of other people or of devices in a clinic.")
                    Text("After \(Assessment.resultsNeeded) reliable tests, the app compares each new value with your usual one: the value that a quarter of your reliable tests of the last 90 days exceed.")
                }
                Section {
                    color(.green, "less than 2 Hz below your usual value")
                    color(.yellow, "2 to 3 Hz below")
                    color(.orange, "3 to 4 Hz below")
                    color(.red, "4 Hz or more below")
                    color(.none, "no comparison yet, or not reliable")
                } header: { Text("Colors") } footer: { Text("These limits are reasoned guesses, not taken from a study.") }
                Section("Warning") {
                    Label("Flickering light can trigger seizures in people who are sensitive to it. Do not use the app if this could apply to you, and stop if anything feels odd.", systemImage: "exclamationmark.triangle")
                    Text("mFlicker is not a medical device. It does not diagnose anything, and it does not replace a doctor.")
                }
                Section("Privacy") {
                    Label("mFlicker collects no data on its own.", systemImage: "lock.fill").font(.headline)
                    Text("There is no account, no advertising, no analytics, and no tracking. The app never connects to the internet and sends nothing by itself.")
                    Text("Your results are stored only on this phone, in the file results.csv. You find it in the Files app under On My iPhone › mFlicker. It is also part of your own iPhone backup, if you make one. It goes to someone else only if you send it yourself: with the share button to whoever you choose, or as a mail to the developer. The mail is optional, and the app shows before what is in it.")
                    Text("Swipe a test to the left to delete it. If you delete the app, all results are deleted as well.")
                }
                Section {
                    LabeledContent("Version", value: Mail.version)
                    LabeledContent("Developer", value: "Stephan Günther")
                }
            }
            .navigationTitle("About mFlicker")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } } }
        }
    }

    private func color(_ level: Assessment.Level, _ meaning: LocalizedStringKey) -> some View {
        Label { Text(meaning) } icon: { Image(systemName: level.symbol).foregroundStyle(level.color) }
    }
}
