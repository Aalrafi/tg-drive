import SwiftUI

// TG Drive for iPhone — Phase 1 shell.
// Navigation mirrors the Android app: Home / Cloud / Media / Menu.
// Real TDLib sign-in and drive features arrive in later phases;
// this shell exists so the GitHub Actions macOS build can prove
// the project compiles before any feature work is layered on.

@main
struct TGDriveApp: App {
    var body: some Scene {
        WindowGroup {
            RootView()
        }
    }
}

struct RootView: View {
    var body: some View {
        TabView {
            PlaceholderScreen(title: "Home")
                .tabItem { Label("Home", systemImage: "house") }
            PlaceholderScreen(title: "Cloud")
                .tabItem { Label("Cloud", systemImage: "cloud") }
            PlaceholderScreen(title: "Media")
                .tabItem { Label("Media", systemImage: "photo.on.rectangle") }
            PlaceholderScreen(title: "Menu")
                .tabItem { Label("Menu", systemImage: "line.3.horizontal") }
        }
    }
}

struct PlaceholderScreen: View {
    let title: String

    var body: some View {
        NavigationStack {
            VStack(spacing: 12) {
                Image(systemName: "externaldrive.badge.icloud")
                    .font(.largeTitle)
                Text("TG Drive for iPhone")
                    .font(.headline)
                Text("Sign-in arrives in Phase 2.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
            .navigationTitle(title)
        }
    }
}
