import SwiftUI

@main
struct iOSApp: App {
    init() {
        AudioSessionBridge.activate()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}