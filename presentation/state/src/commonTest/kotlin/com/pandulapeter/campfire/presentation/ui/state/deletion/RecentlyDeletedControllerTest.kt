/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.deletion

import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.domain.api.deletion.ForgetDeletedUseCase
import com.pandulapeter.campfire.domain.api.deletion.GetRecentlyDeletedUseCase
import com.pandulapeter.campfire.domain.api.deletion.RecentlyDeletedItems
import com.pandulapeter.campfire.domain.api.setlists.RestoreSetlistUseCase
import com.pandulapeter.campfire.domain.api.songs.RestoreSongUseCase
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class RecentlyDeletedControllerTest {

    private val song = RecentlyDeleted.Song(
        id = "1",
        deletedAt = 0,
        title = "Gone",
        artist = "",
        size = 0,
        song = DeletedSong(fileName = "gone.cho", text = "", setlists = emptyList(), overrides = SongOverrides()),
        libraryFileNames = emptySet(),
    )
    private val setlist = RecentlyDeleted.Setlist(
        id = "2",
        deletedAt = 0,
        size = 0,
        setlist = Setlist(fileName = "gig.setlist.json", title = "Gig", description = "", date = LocalDate(2026, 12, 22), isArchived = false, entries = emptyList(), size = 0),
    )
    private val items = MutableStateFlow(RecentlyDeletedItems(entries = listOf(song, setlist)))
    private var restoreSong: suspend () -> Boolean = { true }
    private val calls = mutableListOf<String>()
    private lateinit var messageSink: MessageSink

    private fun TestScope.controller(): RecentlyDeletedController {
        messageSink = MessageSink(backgroundScope)
        return RecentlyDeletedController(
            scope = backgroundScope,
            messageSink = messageSink,
            useCases = RecentlyDeletedUseCases(
                getRecentlyDeleted = object : GetRecentlyDeletedUseCase {
                    override fun invoke() = items
                },
                restoreSong = object : RestoreSongUseCase {
                    override suspend fun invoke(deleted: RecentlyDeleted.Song, takeUnsavedTexts: suspend (List<EditorDraft>) -> Unit) = restoreSong().also { calls += "song ${deleted.id}" }
                },
                restoreSetlist = object : RestoreSetlistUseCase {
                    override suspend fun invoke(deleted: RecentlyDeleted.Setlist) {
                        calls += "setlist ${deleted.id}"
                    }
                },
                forget = object : ForgetDeletedUseCase {
                    override suspend fun invoke(id: String?) {
                        calls += "forget $id"
                    }
                },
            ),
            takeBackUnsavedTexts = {},
        )
    }

    private fun messages() = messageSink.messageQueue.value.map { it.value }

    @Test
    fun `an entry is restored or deleted for good as what it is`() = runTest {
        val controller = controller()
        controller.restore(song)
        controller.restore(setlist)
        controller.forget("2")
        controller.forget(null)
        runCurrent()
        assertEquals(listOf(song, setlist), controller.items.value.entries)
        assertEquals(listOf("song 1", "setlist 2", "forget 2", "forget null"), calls)
        assertEquals(emptyList(), messages())
    }

    @Test
    fun `an entry is on its way back until its restore ends and a failed one is said and can be pressed again`() = runTest {
        val restored = CompletableDeferred<Boolean>()
        restoreSong = { restored.await() }
        val controller = controller()
        controller.restore(song)
        runCurrent()
        assertEquals(setOf("1"), controller.restoringIds.value)

        restored.completeExceptionally(IllegalStateException("No room."))
        runCurrent()
        assertEquals(emptySet(), controller.restoringIds.value)
        assertEquals(listOf<Message>(Message.OperationFailed), messages())
    }

    @Test
    fun `a song back without everything around it says so`() = runTest {
        restoreSong = { false }
        controller().restore(song)
        runCurrent()
        assertEquals(listOf<Message>(Message.SongRestoredPartly), messages())
    }
}
