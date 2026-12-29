/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.editor

import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.data.model.song.songTextHash
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.songText.FakeSongFiles
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the next start makes of a song that was being drawn on when the process ended. */
class DrawingDraftTest {

    private val drawn = EditorDraft(fileName = "a.cho", text = "Drawn", startingTextHash = songTextHash("One"), isSetAside = true, isDrawing = true)
    private val typed = EditorDraft(fileName = "b.cho", text = "Typed")

    private suspend fun TestScope.nextStart(files: FakeSongFiles, draft: EditorDraft): EditorDraft? {
        val messageSink = MessageSink(backgroundScope)
        return draft.withDrawingsWritten(files.songTextStore(backgroundScope, messageSink), messageSink)
    }

    @Test
    fun `the strokes are written into the song still as it was and the typed text is left alone`() = runTest {
        val files = FakeSongFiles(mapOf("a.cho" to "One", "b.cho" to "Two"))
        assertNull(nextStart(files, drawn))
        assertEquals(typed, nextStart(files, typed.copy(setAside = drawn)))
        assertEquals(mapOf("a.cho" to "Drawn", "b.cho" to "Two"), files.files.toMap())
        assertEquals(listOf("Drawn"), files.writes)
    }

    @Test
    fun `strokes on a song that has changed or gone since are a text set aside and the song is left alone`() = runTest {
        val files = FakeSongFiles(mapOf("a.cho" to "Synced"))
        assertEquals(drawn, nextStart(files, drawn))
        assertEquals("Synced", files.files["a.cho"])
        assertEquals(drawn, nextStart(FakeSongFiles(), drawn))
        assertTrue(files.writes.isEmpty())
    }

    @Test
    fun `strokes a sync run came before while they were being written are kept`() = runTest {
        val files = FakeSongFiles(mapOf("a.cho" to "One"), changeBeforeEveryWrite = { "Synced" })
        assertEquals(drawn, nextStart(files, drawn))
        assertEquals("Synced", files.files["a.cho"])
    }

    @Test
    fun `strokes the disk has no room for are kept for the next start`() = runTest {
        var isFull = true
        val files = FakeSongFiles(mapOf("a.cho" to "One"), changeBeforeEveryWrite = { if (isFull) error("The disk is full.") else it })
        val kept = nextStart(files, drawn)
        assertEquals(drawn, kept)
        isFull = false
        assertNull(nextStart(files, checkNotNull(kept)))
        assertEquals("Drawn", files.files["a.cho"])
    }

    @Test
    fun `what is drawn is kept under what was typed and only while the song lacks it`() = runTest {
        var song: String? = "One"
        val drawing = DrawingDraft(songText = { song }, store = {})
        assertEquals(typed, drawing.under(typed))
        drawing.keep(drawing = this, fileName = "a.cho") { "Drawn" }
        assertEquals(drawn, drawing.under(null))
        val older = typed.copy(fileName = "c.cho", isSetAside = true)
        assertEquals(listOf(typed, older, drawn), drawing.under(typed.copy(setAside = older))?.all?.map { it.copy(setAside = null) }?.toList())
        song = "Drawn"
        assertNull(drawing.under(null))
        song = null
        assertNull(drawing.under(null))
        song = "One"
        drawing.end(drawing = "another", refused = null)
        assertEquals(drawn, drawing.under(null))
        drawing.end(drawing = this, refused = null)
        assertNull(drawing.under(null))
    }
}
