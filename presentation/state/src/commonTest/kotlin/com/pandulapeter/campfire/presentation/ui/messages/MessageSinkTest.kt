/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.messages

import com.pandulapeter.campfire.data.model.OutOfSpaceException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MessageSinkTest {

    @Test
    fun `two identical messages in a row are two messages`() = runTest {
        val sink = MessageSink(backgroundScope)
        sink.sendMessage(Message.OperationFailed)
        sink.sendMessage(Message.OperationFailed)
        assertEquals(listOf(0, 1), sink.messageQueue.value.map { it.index })
    }

    @Test
    fun `a shown message leaves the queue and only that one`() = runTest {
        val sink = MessageSink(backgroundScope)
        sink.sendMessage(Message.OperationFailed)
        sink.sendMessage(Message.ExportFailed)
        sink.onMessageShown(sink.messageQueue.value.first())
        assertEquals(listOf(IndexedValue(1, Message.ExportFailed)), sink.messageQueue.value)
    }

    @Test
    fun `a library change that fails becomes a message`() = runTest {
        val sink = MessageSink(this)
        sink.launchLibraryChange("test") { throw IllegalStateException("The disk is full.") }.join()
        assertEquals(listOf<Message>(Message.OperationFailed), sink.messageQueue.value.map { it.value })
    }

    @Test
    fun `a library change refused for space says the device is full`() = runTest {
        val sink = MessageSink(this)
        sink.launchLibraryChange("test") { throw IllegalStateException("Could not write.", OutOfSpaceException()) }.join()
        assertEquals(listOf<Message>(Message.StorageFull), sink.messageQueue.value.map { it.value })
    }

    @Test
    fun `a library change answers whether it was done`() = runTest {
        val sink = MessageSink(this)
        assertEquals(true, sink.launchLibraryChange("test") {}.await())
        assertEquals(false, sink.launchLibraryChange("test") { throw OutOfSpaceException() }.await())
    }

    @Test
    fun `a library change that ends cancelled answers that it was not done`() = runTest {
        val isDone = MessageSink(this).launchLibraryChange("test") { throw CancellationException("Cancelled.") }
        runCurrent()
        assertTrue(isDone.isCompleted)
        assertEquals(false, isDone.await())
    }

    @Test
    fun `a library change goes on once its owner is gone`() = runTest {
        val owner = CoroutineScope(coroutineContext + Job())
        val storage = CompletableDeferred<Unit>()
        var isWritten = false
        val change = MessageSink(owner).launchLibraryChange("test") {
            storage.await()
            isWritten = true
        }
        runCurrent()
        owner.cancel()
        storage.complete(Unit)
        change.join()
        assertTrue(isWritten)
    }
}
