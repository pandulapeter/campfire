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

package com.pandulapeter.campfire.tuner.implementation

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.await
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.js.Promise
import kotlin.test.Test
import kotlin.test.assertFalse

/**
 * The reference tone on a real `AudioContext`, which headless Chrome runs only when launched without its autoplay policy
 * (`gradle/karma.config.d/audio.js`). The context suspended under a tone stands in for the browser taking the audio,
 * which no page can ask for.
 */
class WebToneOutputTest {

    private val output = WebToneOutput()
    private val loss = CompletableDeferred<Unit>()

    private fun play() = output.play(render = { sampleRate -> ToneSynthesizer.loopOf(440f, sampleRate) }, onLost = { loss.complete(Unit) })

    @Test
    fun `a tone whose audio the browser takes is lost`() = runTest {
        play()
        awaitRunning()
        suspendContext().await<JsAny?>()
        withContext(Dispatchers.Default) { withTimeout(TIMEOUT_MILLIS) { loss.await() } }
        output.stop()
    }

    @Test
    fun `a tone stopped before its context is suspended is not lost`() = runTest {
        play()
        awaitRunning()
        output.stop()
        suspendContext().await<JsAny?>()
        withContext(Dispatchers.Default) { delay(SETTLING_MILLIS) }
        assertFalse(loss.isCompleted)
    }

    @Test
    fun `a tone started while its idle context is still being suspended plays`() = runTest {
        play()
        awaitRunning()
        output.stop()
        suspendContext()
        play()
        withContext(Dispatchers.Default) { delay(SETTLING_MILLIS) }
        assertFalse(loss.isCompleted)
        awaitRunning()
        output.stop()
    }

    private suspend fun awaitRunning() = withContext(Dispatchers.Default) {
        withTimeout(TIMEOUT_MILLIS) { while (!isContextRunning()) delay(10) }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 2_000L
        const val SETTLING_MILLIS = 200L
    }
}

private fun isContextRunning(): Boolean = js("window.__campfireTuner.context.state === 'running'")

private fun suspendContext(): Promise<JsAny?> = js("window.__campfireTuner.context.suspend()")
