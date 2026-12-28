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

import kotlinx.coroutines.await
import kotlinx.coroutines.test.runTest
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.Promise
import kotlin.test.Test
import kotlin.test.assertEquals

/** An error the page really throws with nothing to catch it, over the listener the web build installs. */
@OptIn(ExperimentalWasmJsInterop::class)
class ProcessErrorWatchTest {

    @Test
    fun `an uncaught error is noted only while the watch is on and until it is forgotten`() = runTest {
        installProcessLog()
        ProcessErrorWatch.forget()
        val seen = listOf(false, true).map { isOn ->
            ProcessErrorWatch.isOn = isOn
            throwUncaught().await<JsAny?>()
            ProcessErrorWatch.hasSeenError
        }
        ProcessErrorWatch.isOn = false
        assertEquals(listOf(false, true), seen)
        assertEquals(true, ProcessErrorWatch.hasSeenError)
        ProcessErrorWatch.forget()
        assertEquals(false, ProcessErrorWatch.hasSeenError)
    }
}

/** Throws from a timer and resolves once the event is over, the test runner's own `onerror` out of the way meanwhile. */
@OptIn(ExperimentalWasmJsInterop::class)
private fun throwUncaught(): Promise<JsAny?> = js(
    """new Promise((resolve) => {
        const onError = window.onerror;
        window.onerror = null;
        setTimeout(() => { throw new Error('Nothing catches this.'); }, 0);
        setTimeout(() => { window.onerror = onError; resolve(null); }, 20);
    })""",
)
