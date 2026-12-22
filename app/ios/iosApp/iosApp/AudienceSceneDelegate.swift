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
import ComposeApp

/// Hands the Kotlin side the scene of a screen connected to the device, which iOS makes once the user has picked it
/// (`ShortcutListingController`'s registration).
final class AudienceSceneDelegate: NSObject, UIWindowSceneDelegate {
    func scene(_ scene: UIScene, willConnectTo session: UISceneSession, options connectionOptions: UIScene.ConnectionOptions) {
        if let windowScene = scene as? UIWindowScene { IosAudienceScreensKt.onAudienceSceneConnected(scene: windowScene) }
    }

    func sceneDidDisconnect(_ scene: UIScene) {
        if let windowScene = scene as? UIWindowScene { IosAudienceScreensKt.onAudienceSceneDisconnected(scene: windowScene) }
    }
}
