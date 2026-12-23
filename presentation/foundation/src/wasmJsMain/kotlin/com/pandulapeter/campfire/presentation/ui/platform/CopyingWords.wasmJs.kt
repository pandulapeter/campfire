/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class, InternalComposeUiApi::class)

package com.pandulapeter.campfire.presentation.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.window.LocalActiveClipEventsTarget
import org.w3c.dom.clipboard.ClipboardEvent
import org.w3c.dom.events.Event
import kotlin.js.ExperimentalWasmJsInterop

@Composable
internal actual fun CopyEventsEffect(words: () -> String?) {
    val target = LocalActiveClipEventsTarget.current
    val currentWords by rememberUpdatedState(words)
    DisposableEffect(target) {
        val listener: (Event) -> Unit = { event ->
            // The field prevents the default only where something was selected in it.
            if (event is ClipboardEvent && event.defaultPrevented) currentWords()?.let { event.clipboardData?.setData("text/plain", it) }
        }
        val element = target()
        COPY_EVENTS.forEach { element?.addEventListener(it, listener) }
        onDispose { COPY_EVENTS.forEach { element?.removeEventListener(it, listener) } }
    }
}

private val COPY_EVENTS = listOf("copy", "cut")
