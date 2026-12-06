import UIKit
import SwiftUI
import Shared

struct ComposeView: UIViewControllerRepresentable {
    let passwordResetLinks: PasswordResetLinks

    func makeUIViewController(context: Self.Context) -> UIViewController {
        MainViewControllerKt.MainViewController(passwordResetLinks: passwordResetLinks)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Self.Context) {}
}

struct ContentView: View {
    let passwordResetLinks: PasswordResetLinks

    var body: some View {
        ComposeView(passwordResetLinks: passwordResetLinks)
            .ignoresSafeArea()
    }
}
