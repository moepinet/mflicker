import SwiftUI

@main
struct MFlickerApp: App {
    @StateObject private var store = ResultStore()

    init() { _ = Mail.appID }   // made once, at the first start

    var body: some Scene {
        WindowGroup {
            HomeView().environmentObject(store).preferredColorScheme(.dark)
        }
    }
}
