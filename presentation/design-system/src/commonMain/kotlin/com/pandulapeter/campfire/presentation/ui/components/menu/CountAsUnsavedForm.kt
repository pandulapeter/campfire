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
 * Counts the form that calls it in as holding something unsaved ([OverlayState.hasUnsavedForm]) while it [isChanged], so that
 * an app link asks before closing it. Not for a sheet that writes each pick as it is made, which loses nothing.
 */
@Composable
fun CountAsUnsavedForm(isChanged: Boolean) {
    val overlayState = LocalOverlayState.current
    if (isChanged) {
        DisposableEffect(overlayState) {
            overlayState.onFormChanged()
            onDispose { overlayState.onFormSettled() }
        }
    }
}
