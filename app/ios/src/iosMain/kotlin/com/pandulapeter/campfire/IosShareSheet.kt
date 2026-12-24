/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSBundle
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIView
import platform.UIKit.UIViewAutoresizingFlexibleHeight
import platform.UIKit.UIViewAutoresizingFlexibleWidth
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController

/**
 * Presents the system's share sheet for [item], calling [onFinished] once it is done with it, or never where UIKit
 * tears it down without a word.
 */
@OptIn(ExperimentalForeignApi::class)
internal fun UIViewController.presentShareSheet(item: Any, onFinished: () -> Unit) {
    val controller = UIActivityViewController(activityItems = listOf(item), applicationActivities = null)
    // Campfire's own share extension takes every file an export makes, and would only queue it for re-import as a batch
    // of songs that are all already there, or a link to be imported back into the library it came from. iOS 27 shows an
    // extension named here all the same.
    NSBundle.mainBundle.bundleIdentifier?.let { controller.excludedActivityTypes = listOf("$it$SHARE_EXTENSION_SUFFIX") }
    // An iPad presents this as a popover, which needs something to point at. The menu the share was chosen from is
    // Compose's and out of reach from here, so the popover stands in the middle of the view with no arrow rather than
    // pointing at the view's corner, which is where a source rectangle left at zero is.
    val popover = controller.popoverPresentationController
    popover?.let {
        val bounds = view.bounds
        it.sourceView = view
        it.sourceRect = bounds.useContents { CGRectMake(origin.x + size.width / 2, origin.y + size.height / 2, 0.0, 0.0) }
        it.permittedArrowDirections = 0uL
    }
    controller.completionWithItemsHandler = { _, _, _, _ -> onFinished() }
    presentViewController(controller, animated = true) { popover?.containerView?.takeTouchesOutside() }
}

/**
 * Puts a view behind a popover, in the container it is presented in and goes away with. UIKit passes the tap that closes
 * a popover on to the view below, trusting a gesture recognizer of its own to keep that view's from acting on it, which
 * Compose's does not give way to: the control under the finger would be pressed too.
 */
@OptIn(ExperimentalForeignApi::class)
private fun UIView.takeTouchesOutside() = insertSubview(
    view = UIView(frame = bounds).apply { autoresizingMask = UIViewAutoresizingFlexibleWidth or UIViewAutoresizingFlexibleHeight },
    atIndex = 0,
)

/**
 * The share extension's bundle id is the app's with this appended (`project.pbxproj`), and an extension's activity type
 * is its bundle id.
 */
private const val SHARE_EXTENSION_SUFFIX = ".ShareExtension"
