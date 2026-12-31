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

package com.pandulapeter.campfire.presentation.ui

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny

/**
 * Gives [canvas] the page's focus unless something on the page has it already. A page just loaded has none, and Compose hears
 * only the keys its canvas gets, so a song opened by its address or loaded again would leave a pedal unheard until
 * something on it is pressed.
 */
internal fun focusAppCanvas(canvas: JsAny?): Unit = js(
    """{
        if (canvas && (!document.activeElement || document.activeElement === document.body)) canvas.focus({ preventScroll: true });
    }"""
)
