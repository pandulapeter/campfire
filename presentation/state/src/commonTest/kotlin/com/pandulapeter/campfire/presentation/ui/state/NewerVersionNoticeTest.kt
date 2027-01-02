/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import com.pandulapeter.campfire.data.model.library.NewerVersionFiles
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
internal class NewerVersionNoticeTest {

    @Test
    fun `files only a newer version knows are told of once as each is found`() = runTest {
        val files = MutableStateFlow(NewerVersionFiles())
        val messageSink = MessageSink(backgroundScope)
        fun shown() = messageSink.messageQueue.value.map { it.value }
        NewerVersionNotice(backgroundScope, files, messageSink)
        runCurrent()
        assertEquals(emptyList(), shown())

        files.value = NewerVersionFiles(unreadableSetlists = setOf("later.setlist.json"), partlyRead = setOf("song.cho"))
        runCurrent()
        assertEquals(listOf<Message>(Message.NewerVersionNeeded), shown())
        messageSink.onMessageShown(messageSink.messageQueue.value.single())

        files.value = NewerVersionFiles(partlyRead = setOf("song.cho"))
        runCurrent()
        assertEquals(emptyList(), shown())

        files.value = NewerVersionFiles(partlyRead = setOf("song.cho", "another.cho"))
        runCurrent()
        assertEquals(listOf<Message>(Message.NewerVersionNeeded), shown())
    }
}
