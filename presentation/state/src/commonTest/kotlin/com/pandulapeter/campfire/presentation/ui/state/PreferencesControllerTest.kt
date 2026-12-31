/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.domain.api.preferences.GetUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.platform.LibraryPersistence
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class PreferencesControllerTest {

    private val stored = MutableStateFlow<DataState<UserPreferences>>(DataState.Loading(null))
    private var isStorageFull = false

    private fun TestScope.controllerOf(messageSink: MessageSink) = PreferencesController(
        scope = backgroundScope,
        getUserPreferences = object : GetUserPreferencesUseCase {
            override fun invoke() = stored
        },
        updateUserPreferences = object : UpdateUserPreferencesUseCase {
            // As the repository: the change is on show at once, and said to have failed where it could not be written.
            override suspend fun invoke(update: (UserPreferences) -> UserPreferences) {
                val changed = update(stored.value.data ?: return)
                stored.value = if (isStorageFull) DataState.Failure(changed) else DataState.Idle(changed)
            }
        },
        requestPersistence = { LibraryPersistence.GUARANTEED },
        messageSink = messageSink,
    ).also { runCurrent() }

    @Test
    fun `changes the storage refused are said once while the message waits and again once it has left`() = runTest {
        val sink = MessageSink(backgroundScope)
        val controller = controllerOf(sink)
        stored.value = DataState.Idle(testPreferences())
        runCurrent()
        controller.setChordsEnabled(false)
        runCurrent()
        assertEquals(emptyList(), sink.messageQueue.value)
        isStorageFull = true
        controller.setLyricsBold(true)
        runCurrent()
        controller.setTunerEnabled(false)
        runCurrent()
        assertEquals(listOf<Message>(Message.OperationFailed), sink.messageQueue.value.map { it.value })
        sink.onMessageShown(sink.messageQueue.value.single())
        controller.setLyricsBold(false)
        runCurrent()
        assertEquals(listOf<Message>(Message.OperationFailed), sink.messageQueue.value.map { it.value })
    }

    @Test
    fun `preferences that could not be read are not said to be a change that failed`() = runTest {
        val sink = MessageSink(backgroundScope)
        controllerOf(sink)
        stored.value = DataState.Failure(null)
        runCurrent()
        assertEquals(emptyList(), sink.messageQueue.value)
    }
}
