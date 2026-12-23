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

import com.pandulapeter.campfire.data.model.isOutOfSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The snackbar's queue, and the one way the library's writes are launched, which turns a failed one into a message. */
class MessageSink(
    private val scope: CoroutineScope,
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

    fun sendMessage(message: Message) {
        val indexedMessage = IndexedValue(messageCount++, message)
        _messageQueue.update { it + indexedMessage }
    }

    /** [message] unless it is waiting or on screen already, for a result repeated faster than messages leave, as a run of saves is. */
    fun sendMessageOnce(message: Message) {
        if (messageQueue.value.none { it.value == message }) sendMessage(message)
    }

    /** [fallback] for a write that failed with [exception], unless the device ran out of room, which is said instead. */
    fun sendFailure(exception: Throwable, fallback: Message) = sendMessage(if (exception.isOutOfSpace()) Message.StorageFull else fallback)

    /** Called by the snackbar host once [message] has been on screen for its whole duration, or dismissed. */
    fun onMessageShown(message: IndexedValue<Message>) = _messageQueue.update { queue -> queue.filterNot { it.index == message.index } }

    /**
     * [scope]'s `launch` for the intents that write to the library. A write that fails throws out of the
     * repository, and an exception nobody catches in a launched coroutine takes the whole app down on Android: here
     * it becomes one line at the bottom of the screen instead, and the library stays what it was.
     *
     * @param action What the user asked for, in a few words, for the process log (`ui/platform`): every write to the
     *   library passes through here, which makes it the one place they are all recorded, without the songs' content.
     */
    fun launchLibraryChange(action: String, block: suspend () -> Unit) = scope.launch { changeLibrary(action, block) }

    /** Runs [block], which answers for its own failure, for as long as the app does. */
    fun launch(block: suspend () -> Unit) = scope.launch { block() }

    /** [launchLibraryChange] in the caller's own coroutine, for a write [scope] may be gone for: the last one on the way out. */
    suspend fun changeLibrary(action: String, block: suspend () -> Unit) {
        println("Library: $action")
        try {
            block()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            println("The change could not be written ($action): ${exception.message}")
            sendFailure(exception, Message.OperationFailed)
        }
    }
}
