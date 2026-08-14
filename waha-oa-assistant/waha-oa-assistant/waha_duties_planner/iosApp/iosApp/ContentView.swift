import SwiftUI
import UIKit
import WahaDutiesPlannerShared

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}

    func sizeThatFits(
        _ proposal: ProposedViewSize,
        uiViewController: UIViewController,
        context: Context
    ) -> CGSize? {
        guard let width = proposal.width, let height = proposal.height else {
            return nil
        }
        return CGSize(width: width, height: height)
    }
}

struct ContentView: View {
    var body: some View {
        ZStack {
            Color(red: 16.0 / 255.0, green: 21.0 / 255.0, blue: 18.0 / 255.0)
                .ignoresSafeArea()

            ComposeView()
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .preferredColorScheme(.dark)
    }
}
