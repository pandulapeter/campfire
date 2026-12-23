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

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

internal actual val IS_CLIPBOARD_REPLACEABLE = false

@Composable
internal actual fun CopyEventsEffect(words: () -> String?) {
    val clipboard = LocalContext.current.getSystemService(ClipboardManager::class.java)
    val currentWords by rememberUpdatedState(words)
    DisposableEffect(clipboard) {
        val listener = ClipboardManager.OnPrimaryClipChangedListener {
            // Read only while the field has the focus: Android tells the user of an app reading what another one copied.
            val copiedWords = currentWords() ?: return@OnPrimaryClipChangedListener
            val copied = clipboard.primaryClip?.takeIf { it.itemCount == 1 }?.getItemAt(0)?.text ?: return@OnPrimaryClipChangedListener
            if (isDrawnOf(words = copiedWords, copied = copied.toString())) clipboard.setPrimaryClip(ClipData.newPlainText(null, copiedWords))
        }
        clipboard.addPrimaryClipChangedListener(listener)
        onDispose { clipboard.removePrimaryClipChangedListener(listener) }
    }
}
