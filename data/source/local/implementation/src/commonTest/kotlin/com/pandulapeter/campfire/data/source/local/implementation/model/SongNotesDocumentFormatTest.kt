/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.model

import com.pandulapeter.campfire.data.model.notes.NewSongNote
import com.pandulapeter.campfire.data.model.notes.NewerSongNotesException
import com.pandulapeter.campfire.data.model.notes.NotedSong
import com.pandulapeter.campfire.data.model.notes.SongNote
import com.pandulapeter.campfire.data.model.notes.SongNotes
import com.pandulapeter.campfire.data.source.local.implementation.model.SongNotesFormatV1.DOCUMENT
import com.pandulapeter.campfire.data.source.local.implementation.model.SongNotesFormatV1.FILE_NAME
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class SongNotesDocumentFormatTest {

    private fun decode(text: String) = SongNotesDocumentFormat.decode(FILE_NAME, text)

    private fun document(items: String) = """{"version": 1, "bases": {"b": "Words"}, "items": [$items]}"""

    @Test
    fun `the first version’s document is read whole and written back as it was`() {
        val notes = decode(DOCUMENT)

        assertEquals(NotedSong("the_animals-house_of_the_rising_sun.cho", "House of the Rising Sun", "The Animals"), notes.song)
        assertEquals(
            listOf(
                SongNote.Content.Stroke("tool=\"pen\" color=\"red\" at=\"6\" path=\"0 -40 12 3 40 -8\""),
                SongNote.Content.Text("Wait for the drums"),
                SongNote.Content.Text("Ask Anna for the intro"),
                SongNote.Content.Picture("9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08.jpg", width = "50%"),
            ),
            notes.items.map { it.content },
        )
        assertEquals(listOf(2, 2, null, 2), notes.items.map { it.line })
        assertEquals(listOf("e5", "f6"), notes.removed)
        assertEquals(DOCUMENT, SongNotesDocumentFormat.encode(notes))
    }

    @Test
    fun `what a later version added to the document and its items and a kind of item it made up are written back`() {
        val items = listOf(
            """{"id": "a", "base": "b", "line": 0, "note": "Wait", "color": "red"}""",
            """{"id": "b", "base": "b", "line": 0, "recording": {"file": "x.mp3"}}""",
            """{"id": "c", "base": "b", "line": [0, 3], "note": "Over three lines"}""",
            """{"id": "d", "base": "b", "line": 0, "note": "Two", "picture": "kinds.png"}""",
            """{"id": "e", "line": 0, "note": "On no text"}""",
            """{"id": "f", "stroke": "on no line"}""",
        )
        val notes = decode(document(items.joinToString()).dropLast(1) + ""","mood": ["calm"]}""")

        assertEquals(listOf("a"), notes.items.filter { it.content != SongNote.Content.Unknown }.map { it.id })
        val written = SongNotesDocumentFormat.encode(notes)
        listOf("\"color\": \"red\"", "x.mp3", "Over three lines", "kinds.png", "On no text", "on no line", "calm", "\"Words\"").forEach {
            assertEquals(1, written.split(it).size - 1, it)
        }
        assertEquals(notes, decode(written))
    }

    @Test
    fun `the order things stand in and what is there twice do not change what is written`() {
        val items = listOf("""{"note": "One", "id": "a"}""", """{"id": "b", "line": 0, "note": "Two", "base": "b"}""", """{"id": "c", "note": "Gone"}""")
        val removed = ""","removed": ["c", "z", "c"]}"""
        val bases = listOf(""""b": "Words"""", """"a": "Others"""")
        fun twoBases(bases: List<String>) = decode("""{"bases": {${bases.joinToString()}}, "items": [${items[1]}, {"id": "d", "line": 0, "note": "", "base": "a"}]}""")

        assertEquals(SongNotesDocumentFormat.encode(twoBases(bases)), SongNotesDocumentFormat.encode(twoBases(bases.reversed())))
        assertEquals(
            SongNotesDocumentFormat.encode(decode(document(items.joinToString()).dropLast(1) + removed)),
            SongNotesDocumentFormat.encode(decode(document((items.reversed() + items).joinToString()).dropLast(1) + removed)),
        )
    }

    @Test
    fun `a later version’s document is refused as such`() {
        assertFailsWith<NewerSongNotesException> { decode("""{"version": 2, "items": "of another shape"}""") }
    }

    @Test
    fun `what is no notes document is refused whole`() {
        listOf(
            "", "[]", "{", """{"version": "1"}""", """{"items": {}}""", """{"items": ["a"]}""", """{"items": [{"note": "No id"}]}""",
            """{"song": {"file": "a.cho"}}""", """{"song": "a.cho", "title": 1}""", """{"bases": {"b": 1}}""", """{"bases": []}""", """{"removed": [1]}""", "[".repeat(1_000),
        ).forEach { text -> assertFailsWith<IllegalArgumentException>(text) { decode(text) } }
    }

    @Test
    fun `any text and any note comes back as it was`() {
        val text = "{title: \"Ház\"}\r\n\tThere [Am]is\\\u0001\u2028😀 \$a\n"
        val notes = SongNotes.emptyFor("a.cho").changed(
            song = NotedSong("a.cho", title = "\"", artist = ""),
            text = text,
            added = listOf(NewSongNote(line = 1, content = SongNote.Content.Text(text)), NewSongNote(line = null, content = SongNote.Content.Picture("p.png", width = null))),
            removedIds = emptySet(),
        )

        assertEquals(notes, SongNotesDocumentFormat.decode(notes.fileName, SongNotesDocumentFormat.encode(notes)))
        assertFalse("width" in SongNotesDocumentFormat.encode(notes))
    }
}
