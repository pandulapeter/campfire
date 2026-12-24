/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.sync

import com.pandulapeter.campfire.domain.api.sync.DisconnectSyncProviderUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

class SyncControllerDisconnectTest {

    @Test
    fun `a disconnect is shown as running until it is over and a second one meanwhile is ignored`() = runTest {
        val disconnects = Disconnects()
        val controller = syncController(disconnectSyncProvider = disconnects)
        assertFalse(controller.isDisconnecting.value)

        controller.disconnectSyncProvider(isMoving = true)
        runCurrent()
        assertTrue(controller.isDisconnecting.value)
        controller.disconnectSyncProvider()
        runCurrent()

        disconnects.answer.complete(true)
        runCurrent()
        assertFalse(controller.isDisconnecting.value)
        assertEquals(listOf(true), disconnects.calls)
    }

    @Test
    fun `a disconnect that throws is no longer shown as running`() = runTest {
        val disconnects = Disconnects()
        val controller = syncController(disconnectSyncProvider = disconnects)

        controller.disconnectSyncProvider()
        runCurrent()
        disconnects.answer.completeExceptionally(IllegalStateException("Storage refused."))
        runCurrent()

        assertFalse(controller.isDisconnecting.value)
    }

    /** Disconnects only once the test answers, recording whether each was a move. */
    private class Disconnects : DisconnectSyncProviderUseCase {

        val answer = CompletableDeferred<Boolean>()

        val calls = mutableListOf<Boolean>()

        override suspend fun invoke(isMoving: Boolean): Boolean {
            calls += isMoving
            return answer.await()
        }
    }
}
