/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
import UIKit
import SwiftUI
import WidgetKit
import ComposeApp

struct ComposeView: UIViewControllerRepresentable {

    @Binding var isSongFullscreen: Bool

    func makeUIViewController(context: Context) -> UIViewController {
        ShortcutListingController(onSongFullscreenChanged: { isSongFullscreen = $0 })
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

/// Hosts the Compose UI, filling it, to list the app's shortcuts in the Command-hold overlay of an iPad with a
/// keyboard. `keyCommands` is a category property UIKit reads from the responder chain, which Kotlin cannot override,
/// so this is Swift. The commands are only listed, never performed (`listedKeyCommands` on the Kotlin side): Compose
/// hears every key itself, so nothing can perform their action, and UIKit then delivers the press as it would without
/// them.
final class ShortcutListingController: UIViewController {

    private var listedCommands: [UIKeyCommand] = []
    private let onSongFullscreenChanged: (Bool) -> Void

    init(onSongFullscreenChanged: @escaping (Bool) -> Void) {
        self.onSongFullscreenChanged = onSongFullscreenChanged
        super.init(nibName: nil, bundle: nil)
    }

    required init?(coder: NSCoder) {
        fatalError("Only created in code")
    }

    override var keyCommands: [UIKeyCommand]? { listedCommands }

    override func viewDidLoad() {
        super.viewDidLoad()
        let continuedImportTasks: ContinuedImportTasks?
        if #available(iOS 26.0, *) {
            continuedImportTasks = ContinuedImportTaskScheduler()
        } else {
            continuedImportTasks = nil
        }
        let content = CampfireViewControllerKt.CampfireViewController(
            continuedImportTasks: continuedImportTasks,
            onKeyCommandsChanged: { [weak self] commands in self?.listedCommands = commands },
            onSongFullscreenChanged: { [weak self] in self?.onSongFullscreenChanged($0.boolValue) },
            // WidgetKit has no Objective-C API, so the Kotlin side that writes the widgets' snapshot asks through this.
            reloadWidgetTimelines: { WidgetCenter.shared.reloadAllTimelines() },
            // Which widgets are placed, so that covers are made only for them; nil where WidgetKit cannot say.
            readPlacedWidgetKinds: { answer in
                WidgetCenter.shared.getCurrentConfigurations { result in
                    answer((try? result.get())?.map(\.kind))
                }
            }
        )
        addChild(content)
        content.view.frame = view.bounds
        content.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(content.view)
        content.didMove(toParent: self)
        if #available(iOS 27.0, *) { registerAudienceScreen() }
    }

    /// `UISceneAccessoryRegistration`, which a stored property cannot name below iOS 27.
    private var audienceScreen: NSObject?

    /// Registers for the scene of a connected screen. Until it is enabled, which the Kotlin side does once the user picks
    /// the screen, this only tells of the screen (below) and leaves it mirroring the device.
    @available(iOS 27.0, *)
    private func registerAudienceScreen() {
        let configuration = UISceneConfiguration(name: nil, sessionRole: .windowExternalDisplayNonInteractive)
        configuration.delegateClass = AudienceSceneDelegate.self
        let registration = registerSceneAccessory(.externalNonInteractive(sceneConfiguration: configuration))
        audienceScreen = registration
        IosAudienceScreensKt.onAudienceScreenRegistered(askForScene: { registration.isEnabled = $0.boolValue })
    }

    /// UIKit runs this again whenever something read here changes, the availability included.
    @available(iOS 26.0, *)
    override func updateProperties() {
        super.updateProperties()
        if #available(iOS 27.0, *), let registration = audienceScreen as? UISceneAccessoryRegistration {
            IosAudienceScreensKt.onAudienceScreenAvailable(isAvailable: registration.isAvailable)
        }
    }

    // What the Compose controller says of the status bar, the home indicator, and the edge gestures is still its own.
    override var childForStatusBarStyle: UIViewController? { children.first }
    override var childForStatusBarHidden: UIViewController? { children.first }
    override var childForHomeIndicatorAutoHidden: UIViewController? { children.first }
    override var childForScreenEdgesDeferringSystemGestures: UIViewController? { children.first }

    override func canPerformAction(_ action: Selector, withSender sender: Any?) -> Bool {
        action == Self.listedAction ? false : super.canPerformAction(action, withSender: sender)
    }

    private static let listedAction = Selector(("campfireListedShortcut:"))
}

struct ContentView: View {

    @State private var isSongFullscreen = false

    var body: some View {
        ComposeView(isSongFullscreen: $isSongFullscreen)
            .ignoresSafeArea() // The shared Compose scaffold applies the system bar insets itself.
            .statusBarHidden(isSongFullscreen)
            .homeIndicatorHidden(isSongFullscreen)
    }
}

private extension View {

    /// Hides the home indicator until the screen is touched, and has the home gesture ask for a second swipe, so that a hand
    /// turning pages at the bottom edge does not leave the app. Before iOS 16 SwiftUI cannot, and the indicator stays.
    @ViewBuilder
    func homeIndicatorHidden(_ isHidden: Bool) -> some View {
        if #available(iOS 16.0, *) {
            persistentSystemOverlays(isHidden ? .hidden : .automatic).defersSystemGestures(on: isHidden ? .bottom : [])
        } else {
            self
        }
    }
}
