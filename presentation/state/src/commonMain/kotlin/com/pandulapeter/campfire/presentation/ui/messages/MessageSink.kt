/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.messages

import com.pandulapeter.campfire.data.model.isOutOfSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The snackbar's queue, and the one way the library's writes are launched, which turns a failed one into a message. */
class MessageSink(
    scope: CoroutineScope,
) {

    /**
     * Messages waiting for the snackbar, oldest first, each with a number of its own so that two identical results in
     * a row are still two messages. Held here rather than by the screen that shows them: Android recreates that screen
     * whenever it recreates its activity, and a message it had already taken would go with it unshown. A message
     * leaves the queue once it has been shown, see [onMessageShown].
     */
    private val _messageQueue = MutableStateFlow(emptyList<IndexedValue<Message>>())
    val messageQueue: StateFlow<List<IndexedValue<Message>>> = _messageQueue.asStateFlow()
    private var messageCount = 0

    /** [scope]'s dispatcher without its end, which is the view model's: what is launched here is cancelled by nobody. */
    private val writeScope = CoroutineScope(scope.coroutineContext + SupervisorJob())

    /** How many of the writes launched here are not over yet, see [awaitWrites]. */
    private val writesUnderWay = MutableStateFlow(0)

    fun sendMessage(message: Message) {
        val indexedMessage = IndexedValue(messageCount++, message)
        _messageQueue.update { it + indexedMessage }
    }

    /** [message] unless it is waiting or on screen already, for a result repeated faster than messages leave, as a run of saves is. */
    fun sendMessageOnce(message: Message) {
        if (messageQueue.value.none { it.value == message }) sendMessage(message)
    }

    /** Takes back every message that [isOutdated], waiting or on screen: what it says is no longer so, or its action's place is gone. */
    fun withdraw(isOutdated: (Message) -> Boolean) = _messageQueue.update { queue -> queue.filterNot { isOutdated(it.value) } }

    /** [fallback] for a write that failed with [exception], unless the device ran out of room, which is said instead. */
    fun sendFailure(exception: Throwable, fallback: Message) = sendMessage(if (exception.isOutOfSpace()) Message.StorageFull else fallback)

    /** Called by the snackbar host once [message] has been on screen for its whole duration, or dismissed. */
    fun onMessageShown(message: IndexedValue<Message>) = _messageQueue.update { queue -> queue.filterNot { it.index == message.index } }

    /**
     * [launch] for the intents that write to the library. A write that fails throws out of the
     * repository, and an exception nobody catches in a launched coroutine takes the whole app down on Android: here
     * it becomes one line at the bottom of the screen instead, and the library stays what it was.
     *
     * @param action What the user asked for, in a few words, for the process log (`ui/platform`): every write to the
     *   library passes through here, which makes it the one place they are all recorded, without the songs' content.
     * @param block Throws where what was asked for could not be done, which is then said.
     * @return Whether it was done, for a form that closes only then.
     */
    fun launchLibraryChange(action: String, block: suspend () -> Unit): Deferred<Boolean> {
        val isDone = CompletableDeferred<Boolean>()
        launch {
            try {
                isDone.complete(changeLibrary(action, block))
            } finally {
                // Where the block was cancelled, which is thrown on: a form left without an answer would wait for good.
                isDone.complete(false)
            }
        }
        return isDone
    }

    /**
     * Runs [block], a write the user asked for that answers for its own failure, to its end: not cancelled with the
     * view model, since one waiting for its turn at a file as that goes would be lost without a word.
     * The way out waits for it ([awaitWrites]), so it must not wait for the user or for the network.
     */
    fun launch(block: suspend () -> Unit): Job {
        writesUnderWay.update { it + 1 }
        return writeScope.launch { block() }.apply { invokeOnCompletion { writesUnderWay.update { it - 1 } } }
    }

    /** Returns once no write launched here is under way, for a process about to end, which would cut it off. */
    suspend fun awaitWrites() {
        writesUnderWay.first { it == 0 }
    }

    /** [launchLibraryChange] in the caller's own coroutine, for one the exit waits for otherwise, or must not wait for. */
    suspend fun changeLibrary(action: String, block: suspend () -> Unit): Boolean {
        println("Library: $action")
        return try {
            block()
            true
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            println("The change could not be written ($action): ${exception.message}")
            sendFailure(exception, Message.OperationFailed)
            false
        }
    }
}
