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

    @Test
    fun `an error thrown once the browser took the graphics is not noted and leaves an earlier note`() = runTest {
        installProcessLog()
        ProcessErrorWatch.forget()
        ProcessErrorWatch.isOn = true
        val canvas = addCanvas()
        val seen = listOf(true, false, true).map { isLost ->
            setGraphicsLost(canvas, isLost)
            throwUncaught().await<JsAny?>()
            ProcessErrorWatch.hasSeenError
        }
        removeCanvas(canvas)
        ProcessErrorWatch.isOn = false
        ProcessErrorWatch.forget()
        assertEquals(listOf(false, true, true), seen)
    }
}

/** A canvas where the app's is looked for, saying of its graphics what it is told to: the tests' browser may have none to lose. */
@OptIn(ExperimentalWasmJsInterop::class)
private fun addCanvas(): JsAny = js(
    """{
        const canvas = document.createElement('canvas');
        canvas.getContext = () => ({ isContextLost: () => canvas.isLost });
        document.body.prepend(canvas);
        return canvas;
    }""",
)

@OptIn(ExperimentalWasmJsInterop::class)
private fun setGraphicsLost(canvas: JsAny, isLost: Boolean): Unit = js("{ canvas.isLost = isLost; }")

@OptIn(ExperimentalWasmJsInterop::class)
private fun removeCanvas(canvas: JsAny): Unit = js("canvas.remove()")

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
