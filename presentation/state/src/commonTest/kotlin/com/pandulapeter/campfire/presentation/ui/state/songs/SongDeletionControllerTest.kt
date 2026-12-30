/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.songs

import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.domain.api.songs.DeleteSongUseCase
import com.pandulapeter.campfire.domain.api.songs.RestoreSongUseCase
import com.pandulapeter.campfire.domain.api.songs.SongDeletion
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore
import com.pandulapeter.campfire.presentation.ui.state.songText.FakeSongFiles
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SongDeletionControllerTest {

    private val deleted = RecentlyDeleted.Song(
        id = "1",
        deletedAt = 0,
        title = "Gone",
        artist = "",
        size = 0,
        song = DeletedSong(fileName = "gone.cho", text = "{title: Gone}", setlists = emptyList(), overrides = SongOverrides()),
        libraryFileNames = emptySet(),
    )
    private var deletion = SongDeletion(haveReferencesBeenRemoved = true, deleted = deleted)
    private var restore: () -> Boolean = { true }
    private var typed = "Typed"
    private var kept = emptyList<EditorDraft>()
    private val calls = mutableListOf<String>()
    private lateinit var songTextStore: SongTextStore
    private lateinit var messageSink: MessageSink

    private fun TestScope.controller(): SongDeletionController {
        messageSink = MessageSink(backgroundScope)
        songTextStore = FakeSongFiles().songTextStore(backgroundScope, messageSink)
        return SongDeletionController(
            messageSink = messageSink,
            songTextStore = songTextStore,
            writeWaitingOverrides = { calls += "write overrides" },
            closeScreensShowing = { calls += "close" },
            unsavedTextsOf = { listOf(EditorDraft(fileName = it, text = typed)) },
            takeBackUnsavedTexts = { texts -> calls += "take back ${texts.map { it.text }}" },
            followReportedFileNames = { calls += "reported" },
            useCases = SongDeletionUseCases(
                delete = object : DeleteSongUseCase {
                    override suspend fun invoke(fileName: String, unsavedTexts: () -> List<EditorDraft>) = deletion.also {
                        // An import may keep the deletion waiting while the editor is still typed into.
                        typed = "Typed since"
                        kept = unsavedTexts()
                    }
                },
                restore = object : RestoreSongUseCase {
                    override suspend fun invoke(deleted: RecentlyDeleted.Song, takeUnsavedTexts: suspend (List<EditorDraft>) -> Unit): Boolean {
                        takeUnsavedTexts(kept)
                        calls += "restore ${deleted.song.fileName}"
                        return restore()
                    }
                },
            ),
        )
    }

    private fun messages() = messageSink.messageQueue.value.map { it.value }

    @Test
    fun `a deleted song closes its screens before its text is let go of and its message offers Undo`() = runTest {
        val controller = controller()
        songTextStore.updateSongTexts { mapOf("gone.cho" to "{title: Gone}") }
        controller.deleteSong("gone.cho", "Gone")
        runCurrent()
        assertEquals(listOf("write overrides", "close", "reported"), calls)
        assertTrue("gone.cho" !in songTextStore.songTexts.value)

        val message = assertIs<Message.SongDeleted>(messages().single())
        assertEquals("Gone", message.title)
        assertTrue(message.isKept)
        assertNotNull(message.undo).invoke()
        runCurrent()
        assertEquals(listOf("take back [Typed since]", "restore gone.cho"), calls.takeLast(2))
        assertEquals(1, messages().size)
    }

    @Test
    fun `a deletion waits for the write under way and leaves the ones after it nothing to write`() = runTest {
        val controller = controller()
        songTextStore.songWriteMutex.lock()
        controller.deleteSong("gone.cho", "Gone")
        var names: List<String?> = emptyList()
        val file = songTextStore.following("gone.cho")
        backgroundScope.launch { songTextStore.inTurn(file) { names = names + it } }
        runCurrent()
        assertEquals(listOf("write overrides"), calls)
        songTextStore.songWriteMutex.unlock()
        runCurrent()
        assertTrue("close" in calls)
        assertEquals(listOf(null), names)
        // Another song has the name by then.
        assertEquals("gone.cho", songTextStore.following("gone.cho")())
    }

    @Test
    fun `a song whose file could not be read offers no Undo and says that no copy was kept`() = runTest {
        deletion = SongDeletion(haveReferencesBeenRemoved = false, deleted = null)
        controller().deleteSong("gone.cho", "Gone")
        runCurrent()
        val message = assertIs<Message.SongDeleted>(messages().single())
        assertNull(message.undo)
        assertFalse(message.isKept)
        assertEquals(false, message.haveReferencesBeenRemoved)
    }

    @Test
    fun `a song no copy could be kept of says so and offers Undo until it worked`() = runTest {
        deletion = SongDeletion(haveReferencesBeenRemoved = true, deleted = deleted.copy(isKept = false))
        restore = { error("No room.") }
        controller().deleteSong("gone.cho", "Gone")
        runCurrent()
        val message = assertIs<Message.SongDeleted>(messages().single())
        assertFalse(message.isKept)

        assertNotNull(message.undo).invoke()
        runCurrent()
        assertFalse(assertIs<Message.SongDeleted>(messages().last()).isKept)
    }

    @Test
    fun `an Undo that brought the song back without everything around it says so`() = runTest {
        restore = { false }
        controller().deleteSong("gone.cho", "Gone")
        runCurrent()
        assertNotNull(assertIs<Message.SongDeleted>(messages().single()).undo).invoke()
        runCurrent()
        assertEquals(Message.SongRestoredPartly, messages().last())
    }

    @Test
    fun `an Undo that failed is offered again`() = runTest {
        restore = { error("No room.") }
        controller().deleteSong("gone.cho", "Gone")
        runCurrent()
        assertNotNull(assertIs<Message.SongDeleted>(messages().single()).undo).invoke()
        runCurrent()
        assertEquals(Message.OperationFailed, messages()[1])
        restore = { true }
        assertNotNull(assertIs<Message.SongDeleted>(messages().last()).undo).invoke()
        runCurrent()
        assertEquals(3, messages().size)
        assertEquals(2, calls.count { it == "restore gone.cho" })
    }
}
