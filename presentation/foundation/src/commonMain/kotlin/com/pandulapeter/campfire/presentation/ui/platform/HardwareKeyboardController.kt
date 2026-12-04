/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController

/**
 * The keyboard controller the app's text fields hide the on-screen keyboard with, which hides nothing on a device typed on
 * with a real keyboard: there is none on screen, and on the web hiding it takes the browser's focus off the field, which
 * still looks focused and hears no key. Provided at the app's root and again in every sheet, since Compose provides its own
 * afresh in every layer it opens.
 */
@Composable
fun rememberKeyboardController(): SoftwareKeyboardController? {
    val controller = LocalSoftwareKeyboardController.current
    return if (isDesktopPlatform) remember(controller) { controller?.let(::HardwareKeyboardController) } else controller
}

/** A [SoftwareKeyboardController] that only ever shows the keyboard, which starts the typing in a field. */
internal class HardwareKeyboardController(private val controller: SoftwareKeyboardController) : SoftwareKeyboardController {

    override fun show() = controller.show()

    override fun hide() = Unit
}
