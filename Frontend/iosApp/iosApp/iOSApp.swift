import SwiftUI
import Shared

@main
struct iOSApp: App {
    private let passwordResetLinks = PasswordResetLinks()

    init() {
        MainViewControllerKt.initializeKoin()
    }

    var body: some Scene {
        WindowGroup {
            ContentView(passwordResetLinks: passwordResetLinks)
                .onOpenURL { url in
                    passwordResetLinks.open(url: url.absoluteString)
                }
        }
    }
}
