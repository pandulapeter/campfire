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

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowInsetsCompat

/**
 * Hides the status bar while typing in a short window: the landscape keyboard leaves about 150 dp, where a 48 dp status band
 * as well as a 64 dp title row cannot fit three text lines.
 */
@Composable
actual fun CompactKeyboardEffect(isEnabled: Boolean) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: LocalActivity.current?.window
    DisposableEffect(window, isEnabled) {
        val show = window?.takeIf { isEnabled }?.hideSystemBars(WindowInsetsCompat.Type.statusBars())
        onDispose { show?.invoke() }
    }
}
