/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.menu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

/**
 * Counts what calls it in as an overlay ([OverlayState.isAnyMenuOpen]) for as long as it is composed: a sheet or a
 * viewer a screen hosts itself rather than as a dialog of the view model's. That is what keeps Escape on the desktop and
 * the browser's back button from going back from the screen behind it, leaving the key to the sheet, which closes itself.
 */
@Composable
fun CountAsOverlay() {
    val overlayState = LocalOverlayState.current
    DisposableEffect(overlayState) {
        overlayState.onMenuOpened()
        onDispose { overlayState.onMenuClosed() }
    }
}
