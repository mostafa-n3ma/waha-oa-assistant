import UIKit
import SwiftUI
import Shared

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Self.Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Self.Context) {}
}

struct ContentView: View {
    var body: some View {
        ComposeView()
            .ignoresSafeArea()
            .onOpenURL(perform: importPdf)
    }

    private func importPdf(_ url: URL) {
        guard url.pathExtension.lowercased() == "pdf" else {
            IncomingPdfBridge.shared.reject(message: "Waha OA can only import PDF files.")
            return
        }

        let hasSecurityAccess = url.startAccessingSecurityScopedResource()
        defer {
            if hasSecurityAccess {
                url.stopAccessingSecurityScopedResource()
            }
        }

        do {
            let data = try Data(contentsOf: url, options: .mappedIfSafe)
            IncomingPdfBridge.shared.receive(fileName: url.lastPathComponent, data: data)
        } catch {
            IncomingPdfBridge.shared.reject(
                message: "The shared PDF could not be opened: \(error.localizedDescription)"
            )
        }
    }
}
