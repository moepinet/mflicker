import SwiftUI

/// The black screen with the dot. It sets the brightness and gives it back afterwards.
struct TestScreen: View {
    /// Shows the fixed sequence for a camera. Nothing but the dot is on the screen then.
    var isLightCheck = false
    let usual: Double?
    let robot: Double?
    let onEnd: (TestSession.Outcome?) -> Void

    @Environment(\.scenePhase) private var phase
    @State private var previousBrightness: CGFloat?
    @State private var finished = 0

    var body: some View {
        ZStack(alignment: .topTrailing) {
            FlickerView(isLightCheck: isLightCheck, usual: usual, robot: robot, onProgress: { finished = $0 }, onOutcome: { end($0) }).ignoresSafeArea()
            if !isLightCheck {
                Button { end(nil) } label: {
                    Image(systemName: "xmark").foregroundStyle(.gray.opacity(0.5)).padding(20)
                }
                .accessibilityLabel("Cancel")
            }
        }
        .overlay(alignment: .bottom) {
            Text("\(finished) of \(Estimator.runsPerTest)")
                .font(.footnote).monospacedDigit().foregroundStyle(.gray.opacity(0.5)).padding(.bottom, 12)
                .allowsHitTesting(false).opacity(isLightCheck ? 0 : 1)
        }
        .background(.black)
        .statusBarHidden()
        .persistentSystemOverlays(.hidden)
        .onAppear {
            previousBrightness = screen?.brightness
            screen?.brightness = 1
            UIApplication.shared.isIdleTimerDisabled = true
        }
        .onDisappear { restore() }
        .onChange(of: phase) { _, new in if new != .active { end(nil) } }
    }

    private var screen: UIScreen? {
        UIApplication.shared.connectedScenes.compactMap { ($0 as? UIWindowScene)?.screen }.first
    }

    private func restore() {
        if let previousBrightness { screen?.brightness = previousBrightness }
        previousBrightness = nil
        UIApplication.shared.isIdleTimerDisabled = false
    }

    private func end(_ outcome: TestSession.Outcome?) {
        restore()
        onEnd(outcome)
    }
}
