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

import androidx.compose.ui.platform.Clipboard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.await
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.Promise

/**
 * `navigator.clipboard.writeText`, which a browser refuses for a page not in focus or without the permission, and which
 * an insecure context or an old browser lacks: each is a copy not made.
 */
actual suspend fun Clipboard.copyText(text: String): Boolean = try {
    writeClipboardText(text).await<JsAny?>()
    true
} catch (exception: CancellationException) {
    throw exception
} catch (exception: Throwable) {
    println("Could not copy to the clipboard: ${exception.message}")
    false
}

private fun writeClipboardText(text: String): Promise<JsAny?> = js(
    "navigator.clipboard && navigator.clipboard.writeText ? navigator.clipboard.writeText(text) : Promise.reject(new Error('No clipboard'))"
)

actual val isCopyConfirmedBySystem = false
