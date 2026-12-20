/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.implementation

import com.pandulapeter.campfire.metronome.api.model.SessionRequest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class HeldPauseImplTest {

    @Test
    fun `a press with no holder listening is dropped and never played to one that comes later`() = runTest(UnconfinedTestDispatcher()) {
        val heldPause = HeldPauseImpl()
        heldPause.request(SessionRequest.PLAY)
        val heard = mutableListOf<SessionRequest>()
        backgroundScope.launch { heldPause.sessionRequests.collect { heard += it } }
        assertEquals(emptyList(), heard, "A Play pressed while no screen held a pause started the backing on a later screen.")
        heldPause.request(SessionRequest.PAUSE)
        assertEquals(listOf(SessionRequest.PAUSE), heard)
    }

    @Test
    fun `presses made while the holder is busy with one collapse into the latest`() = runTest(UnconfinedTestDispatcher()) {
        val heldPause = HeldPauseImpl()
        val heard = mutableListOf<SessionRequest>()
        val busy = CompletableDeferred<Unit>()
        backgroundScope.launch {
            heldPause.sessionRequests.collect {
                heard += it
                if (heard.size == 1) busy.await()
            }
        }
        heldPause.request(SessionRequest.PLAY)
        heldPause.request(SessionRequest.PAUSE)
        heldPause.request(SessionRequest.STOP)
        busy.complete(Unit)
        assertEquals(listOf(SessionRequest.PLAY, SessionRequest.STOP), heard)
    }
}
