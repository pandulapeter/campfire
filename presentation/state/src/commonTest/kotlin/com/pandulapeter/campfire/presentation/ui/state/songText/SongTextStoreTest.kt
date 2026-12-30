/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.songText

import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.navigation.ImportPreview
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SongTextStoreTest {

    @Test
    fun `an edit that changes nothing writes nothing`() = runTest {
        val files = FakeSongFiles(mapOf(FILE to "{title: A}"))
        val store = files.songTextStore(backgroundScope, MessageSink(backgroundScope))
        store.editSongText(FILE) { it }
        assertEquals(emptyList(), files.writes)
    }

    @Test
    fun `an edit is written and the held text follows it`() = runTest {
        val files = FakeSongFiles(mapOf(FILE to "{title: A}"))
        val store = files.songTextStore(backgroundScope, MessageSink(backgroundScope))
        store.editSongText(FILE) { "$it\n{tag: rock}" }
        assertEquals("{title: A}\n{tag: rock}", files.files[FILE])
        assertEquals("{title: A}\n{tag: rock}", store.songTexts.value[FILE])
    }

    @Test
    fun `an edit built on a held text the file has moved on from is applied to the file’s text instead`() = runTest {
        val files = FakeSongFiles(mapOf(FILE to "{title: Synced}"))
        val sink = MessageSink(backgroundScope)
        val store = files.songTextStore(backgroundScope, sink)
        store.updateSongTexts { mapOf(FILE to "{title: Old}") }

        store.editSongText(FILE) { "$it\n{tag: rock}" }

        assertEquals("{title: Synced}\n{tag: rock}", files.files[FILE])
        assertEquals("{title: Synced}\n{tag: rock}", store.songTexts.value[FILE])
        assertEquals(emptyList(), sink.messageQueue.value)
    }

    @Test
    fun `a file that changes under both attempts is refused and the held text is left alone`() = runTest {
        val files = FakeSongFiles(mapOf(FILE to "{title: A}"), changeBeforeEveryWrite = { "$it!" })
        val sink = MessageSink(backgroundScope)
        val store = files.songTextStore(backgroundScope, sink)
        store.updateSongTexts { mapOf(FILE to "{title: A}") }

        val isWritten = sink.changeLibrary("test") { store.editSongText(FILE) { "$it\n{tag: rock}" } }

        assertEquals(false, isWritten)
        assertEquals(emptyList(), files.writes)
        assertEquals("{title: A}", store.songTexts.value[FILE])
        assertEquals(listOf<Message>(Message.OperationFailed), sink.messageQueue.value.map { it.value })
    }

    @Test
    fun `an edit of a file that is gone does nothing and answers so without a message`() = runTest {
        val files = FakeSongFiles()
        val sink = MessageSink(backgroundScope)
        val store = files.songTextStore(backgroundScope, sink)

        assertEquals(false, store.editSongText(FILE) { "$it\n{tag: rock}" })

        assertEquals(emptyList(), files.writes)
        assertNull(store.songTexts.value[FILE])
        assertEquals(emptyList(), sink.messageQueue.value)
    }

    @Test
    fun `a save finishing while the files are read again keeps its text`() = runTest {
        val files = FakeSongFiles(mapOf(FILE to "{title: Old}", "other.cho" to "{title: Synced}"))
        val store = files.songTextStore(backgroundScope, MessageSink(backgroundScope))
        store.updateSongTexts { mapOf(FILE to "{title: Old}", "other.cho" to "{title: Other}") }
        runCurrent()
        val gate = CompletableDeferred<Unit>().also { files.readGate = it }
        files.invalidations.value++
        runCurrent()

        files.files[FILE] = "{title: Saved}"
        store.holdWritten(FILE, "{title: Saved}")
        gate.complete(Unit)
        runCurrent()

        assertEquals(mapOf(FILE to "{title: Saved}", "other.cho" to "{title: Synced}"), store.songTexts.value)
    }

    @Test
    fun `a save putting a deleted file back while the files are read again keeps its text`() = runTest {
        val files = FakeSongFiles()
        val store = files.songTextStore(backgroundScope, MessageSink(backgroundScope))
        store.updateSongTexts { mapOf(FILE to "{title: Old}") }
        runCurrent()
        val gate = CompletableDeferred<Unit>().also { files.readGate = it }
        files.invalidations.value++
        runCurrent()

        files.files[FILE] = "{title: Saved}"
        store.holdWritten(FILE, "{title: Saved}")
        gate.complete(Unit)
        runCurrent()

        assertEquals("{title: Saved}", store.songTexts.value[FILE])
    }

    @Test
    fun `a song read again between its file’s move and its new name being held keeps its text`() = runTest {
        val files = FakeSongFiles(mapOf(FILE to "{title: New}"))
        val store = files.songTextStore(backgroundScope, MessageSink(backgroundScope))
        store.updateSongTexts { mapOf(FILE to "{title: New}") }
        runCurrent()
        store.updateSongsBeingRenamed { mapOf(FILE to song(FILE)) }
        files.files.remove(FILE)
        files.invalidations.value++
        runCurrent()
        store.followFileName(from = FILE, to = "new.cho")
        assertEquals(mapOf("new.cho" to "{title: New}"), store.songTexts.value)
    }

    private fun song(fileName: String) = Song(
        fileName = fileName, title = fileName, artist = "", key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
        coverArtUrl = null, hasChords = true, canUpdateFileName = false, lastModified = 0, size = 0,
    )

    @Test
    fun `reading ahead holds the current page’s text and its neighbours’`() = runTest {
        val store = setlistFiles.songTextStore(backgroundScope, MessageSink(backgroundScope))
        store.readAhead(setlist, currentFileName = "c")
        runCurrent()
        assertEquals(setOf("b", "c", "d"), store.songTexts.value.keys)
    }

    @Test
    fun `reading ahead centres on the page a pager was paged to since it was opened`() = runTest {
        val store = setlistFiles.songTextStore(backgroundScope, MessageSink(backgroundScope))
        store.readAhead(setlist, currentFileName = "a")
        runCurrent()
        assertEquals(setOf("a", "b"), store.songTexts.value.keys)
    }

    @Test
    fun `reading ahead with no current page or one the screen does not list centres on where it was opened`() = runTest {
        listOf(null, "e").forEach { currentFileName ->
            val store = setlistFiles.songTextStore(backgroundScope, MessageSink(backgroundScope))
            store.readAhead(setlist, currentFileName = currentFileName)
            runCurrent()
            assertEquals(setOf("b", "c", "d"), store.songTexts.value.keys)
        }
    }

    @Test
    fun `reading ahead for an import preview reads nothing`() = runTest {
        val store = setlistFiles.songTextStore(backgroundScope, MessageSink(backgroundScope))
        store.readAhead(setlist.copy(importPreview = ImportPreview.singleSong(reviewId = "review")), currentFileName = "c")
        runCurrent()
        assertEquals(emptyMap(), store.songTexts.value)
    }

    @Test
    fun `reading ahead leaves a held text alone`() = runTest {
        val store = setlistFiles.songTextStore(backgroundScope, MessageSink(backgroundScope))
        store.updateSongTexts { mapOf("c" to "{title: Held}") }
        store.readAhead(setlist, currentFileName = "c")
        runCurrent()
        assertEquals("{title: Held}", store.songTexts.value["c"])
        assertEquals("{title: d}", store.songTexts.value["d"])
    }

    private val setlistFiles get() = FakeSongFiles(listOf("a", "b", "c", "d").associateWith { "{title: $it}" })

    private val setlist = CampfireDestination.SongDetails(
        songFileNames = listOf("a", "b", "c", "d"),
        setlistFileName = "s",
        initialIndex = 2,
    )

    private companion object {
        const val FILE = "song.cho"
    }
}
