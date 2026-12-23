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
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.awtClipboard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

/** Written through AWT rather than Compose's clipboard, which drops a busy clipboard's refusal ([awtClipboardCopy]). */
@OptIn(ExperimentalComposeUiApi::class)
actual suspend fun Clipboard.copyText(text: String) = awtClipboardCopy {
    val selection = StringSelection(text)
    (awtClipboard ?: Toolkit.getDefaultToolkit().systemClipboard).setContents(selection, selection)
}

/**
 * Whether [write] put its text on the system clipboard. The clipboard is busy while another application holds it open
 * (on Windows, any that reads or writes it), which AWT says with an `IllegalStateException`: it is written once more a
 * moment later, as it is read ([awtClipboardText]), and a second refusal is a copy not made.
 */
internal suspend fun awtClipboardCopy(write: () -> Unit): Boolean = withContext(Dispatchers.IO) {
    try {
        write()
        true
    } catch (_: IllegalStateException) {
        delay(BUSY_CLIPBOARD_RETRY_MILLIS)
        try {
            write()
            true
        } catch (exception: IllegalStateException) {
            println("Could not copy to the clipboard: ${exception.message}")
            false
        }
    }
}

actual val isCopyConfirmedBySystem = false
