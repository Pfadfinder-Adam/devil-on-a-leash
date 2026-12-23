// The app around the Safari extension. iOS gives extensions only inside an app.
// Takes: nothing. Gives: how to turn the extension on, and a way to Instagram in Safari. It makes no connection itself.
// Proved by: uitest/TurnOnTests.swift follows the same steps. Not inside: the locks (the extension).
import SwiftUI

@main
struct DOLApp: App {
    var body: some Scene { WindowGroup { Steps() } }
}

struct Steps: View {
    private let steps = [
        "Delete the Instagram app. DOL cannot hold it back.",
        "Open Settings > Apps > Safari > Extensions > Devil on a Leash.",
        "Turn on Allow Extension. Set instagram.com to Allow.",
        "Use Instagram in Safari. Do not save it to the Home Screen as a web app: extensions do not run there.",
    ]

    var body: some View {
        NavigationStack {
            List {
                Section("Turn it on") {
                    ForEach(Array(steps.enumerated()), id: \.offset) { index, step in Text("\(index + 1). \(step)") }
                }
                Section {
                    Link("Open Instagram in Safari", destination: URL(string: "https://www.instagram.com/")!)
                } footer: {
                    Text("Not made by, approved by or connected with Instagram or Meta. Meta can limit or close an account that is used with a tool like this.")
                }
            }
            .navigationTitle("Devil on a Leash")
        }
    }
}
