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

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard

/** The general pasteboard takes any text an app gives it, with no prompt. */
@OptIn(ExperimentalComposeUiApi::class)
actual suspend fun Clipboard.copyText(text: String): Boolean {
    setClipEntry(ClipEntry.withPlainText(text))
    return true
}

actual val isCopyConfirmedBySystem = false
