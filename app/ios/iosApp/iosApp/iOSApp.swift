/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
import SwiftUI
import ComposeApp

@main
struct iOSApp: App {
    @Environment(\.scenePhase) private var scenePhase
    @UIApplicationDelegateAdaptor(QuickActionsAppDelegate.self) private var quickActionsAppDelegate

    init() {
        // The share extension's word that a share is waiting, for an app that stays active while it is made: the other
        // half of an iPad's Split View. Everywhere else the app comes to the front afterwards, which drains it anyway.
        // Named after the App Group, as the extension names it (ShareInboxWriter.notificationName), so a debug build and
        // the store app never hear each other's shares.
        if let name = (Bundle.main.object(forInfoDictionaryKey: "CampfireAppGroup") as? String).map({ "\($0).share-inbox" }) {
            CFNotificationCenterAddObserver(
                CFNotificationCenterGetDarwinNotifyCenter(),
                nil,
                { _, _, _, _, _ in
                    // An app left a moment ago hears it too, before it is suspended, and iOS ends one suspended in the middle
                    // of a coordinated read, as the share's files are read; there the share waits for the app to come back.
                    if UIApplication.shared.applicationState == .active { IosShareInboxKt.drainShareInbox() }
                },
                name as CFString,
                nil,
                .deliverImmediately
            )
        }
        // A link the launch names (-CampfireOpenLink campfire://…), taken as if iOS had opened it: how CI's start of the
        // release build follows each app link, since a simulator's `simctl openurl` first asks "Open in Campfire?", which
        // nothing there can answer. Only a developer's tools (Xcode, simctl, devicectl) start the app with arguments.
        if let link = UserDefaults.standard.string(forKey: "CampfireOpenLink"), let url = URL(string: link) {
            IosFileImportKt.openUrl(url: url)
        }
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                // Everything iOS hands the app arrives here: a ChordPro file opened with Campfire, whether it was
                // already running or was launched by the open itself, a shared song or setlist's link (the Universal
                // Link too, which SwiftUI hands to this rather than to an onContinueUserActivity, never added beside
                // it, since the link would then be imported twice), and the redirect back from the sync service's
                // consent page. Which is which is decided on the Kotlin side.
                .onOpenURL { url in IosFileImportKt.openUrl(url: url) }
        }
        // A file that arrives from AirDrop or Mail is a copy iOS leaves in Documents/Inbox, which the Files app
        // shows next to the library. The ones that were read are deleted as they are read; this is for the rest.
        // Coming to the front - a cold launch's first phase too - is when what the share extension saved is imported.
        .onChange(of: scenePhase) { phase in
            if phase == .background {
                IosFileImportKt.cleanImportInbox()
            } else if phase == .active {
                IosShareInboxKt.drainShareInbox()
            }
        }
    }
}
