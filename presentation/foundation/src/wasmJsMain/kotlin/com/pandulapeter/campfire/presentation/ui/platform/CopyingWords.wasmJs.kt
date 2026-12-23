/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.presentation.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.browser.document
import org.w3c.dom.clipboard.ClipboardEvent
import org.w3c.dom.events.Event
import kotlin.js.ExperimentalWasmJsInterop

internal actual val IS_CLIPBOARD_REPLACEABLE = true

/**
 * Listens on the document, which an event reaches after the hidden element Compose mirrors the focused field into, where
 * the field has answered it by then: that element is another one for every field focused, and not there yet as one is composed.
 */
@Composable
internal actual fun CopyEventsEffect(words: () -> String?) {
    val currentWords by rememberUpdatedState(words)
    DisposableEffect(Unit) {
        val listener: (Event) -> Unit = { event ->
            // The field prevents the default only where something was selected in it.
            if (event is ClipboardEvent && event.defaultPrevented) currentWords()?.let { event.clipboardData?.setData("text/plain", it) }
        }
        COPY_EVENTS.forEach { document.addEventListener(it, listener) }
        onDispose { COPY_EVENTS.forEach { document.removeEventListener(it, listener) } }
    }
}

private val COPY_EVENTS = listOf("copy", "cut")
