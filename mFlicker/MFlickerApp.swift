import SwiftUI

@main
struct MFlickerApp: App {
    @StateObject private var store = ResultStore()

    var body: some Scene {
        WindowGroup {
            HomeView().environmentObject(store).preferredColorScheme(.dark)
        }
    }
}
