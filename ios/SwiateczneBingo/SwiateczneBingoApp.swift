import SwiftUI

@main
struct SwiateczneBingoApp: App {
    @StateObject private var model = BingoModel()
    @Environment(\.scenePhase) private var scena

    var body: some Scene {
        WindowGroup {
            Aplikacja()
                .environmentObject(model)
                .environment(\.locale, Locale(identifier: "pl_PL"))
                .preferredColorScheme(.dark)
                .tint(.zloto)
                // Odświeżamy tylko wtedy, gdy aplikacja jest na ekranie.
                .task(id: scena) {
                    if scena == .active { await model.odswiezaj() }
                }
        }
    }
}
