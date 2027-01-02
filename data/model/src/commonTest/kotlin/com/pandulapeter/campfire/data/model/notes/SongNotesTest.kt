/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.notes

import com.pandulapeter.campfire.data.model.library.conflictCopyName
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SongNotesTest {

    private val empty = SongNotes.emptyFor(SONG.fileName)

    private fun SongNotes.with(text: String, line: Int? = 0, song: String = "Some words") =
        changed(song = SONG, text = song, added = listOf(NewSongNote(line, SongNote.Content.Text(text))), removedIds = emptySet())

    private fun SongNotes.without(vararg texts: String) =
        changed(song = SONG, text = "Another text", added = emptyList(), removedIds = items.filter { it.text in texts }.mapTo(hashSetOf()) { it.id })

    private val SongNote.text
        get() = when (val content = content) {
            is SongNote.Content.Text -> content.text
            is SongNote.Content.Stroke -> content.attributes
            is SongNote.Content.Picture -> content.fileName
            SongNote.Content.Unknown -> ""
        }

    private fun contentOf(text: String, random: Random) = when (random.nextInt(3)) {
        0 -> SongNote.Content.Text(text)
        1 -> SongNote.Content.Stroke(text)
        else -> SongNote.Content.Picture(fileName = text, width = "50%".takeIf { random.nextBoolean() })
    }

    private val SongNotes.texts get() = items.map { it.text }.sorted()

    @Test
    fun `a note keeps the text it was put on and one on the whole song keeps none`() {
        val notes = empty.with("Wait", line = 3).with("Ask Anna", line = null)

        val (placed, whole) = notes.items.sortedBy { it.line == null }
        assertEquals("Some words", notes.bases[placed.base])
        assertEquals(3, placed.line)
        assertNull(whole.base)
        assertEquals(1, notes.bases.size)
    }

    @Test
    fun `a text no note was put on any more is let go and the last note takes the names of the song along`() {
        val notes = empty.with("Old", song = "Before").with("New", song = "After")

        assertEquals(listOf("After"), notes.without("Old").bases.values.toList())
        val emptied = notes.without("Old", "New")
        assertEquals(SongNotes(notes.fileName, song = null, bases = emptyMap(), items = emptyList(), removed = emptied.removed), emptied)
        assertEquals(notes.items.map { it.id }, emptied.removed)
    }

    @Test
    fun `what two devices added is kept and what either took out is gone`() {
        val shared = empty.with("Common").with("Wrong")
        val here = shared.without("Wrong").with("Here")
        val there = shared.with("There", song = "Changed words")

        assertEquals(listOf("Common", "Here", "There"), here.mergedInto(there).texts)
        assertEquals(here.mergedInto(there), there.mergedInto(here))
    }

    @Test
    fun `notes emptied on one device keep only what was added on the other meanwhile`() {
        val shared = empty.with("First")
        val emptied = shared.without("First")

        assertTrue(shared.mergedInto(emptied).items.isEmpty())
        val added = shared.with("Second")
        assertEquals(listOf("Second"), added.mergedInto(emptied).texts)
        assertEquals(SONG, added.mergedInto(emptied).song)
    }

    @Test
    fun `however changes and merges follow one another every device ends with the same notes and none comes back or is lost`() {
        repeat(300) { seed ->
            val random = Random(seed)
            val devices = MutableList(3) { empty }
            var folder = empty
            val added = mutableSetOf<String>()
            val removed = mutableSetOf<String>()
            repeat(40) { step ->
                val device = random.nextInt(devices.size)
                when (random.nextInt(4)) {
                    0, 1 -> "$step".let { text ->
                        added += text
                        devices[device] = devices[device].changed(
                            song = SONG,
                            text = "Text ${random.nextInt(4)}",
                            added = listOf(NewSongNote(line = random.nextInt(5).takeIf { it > 0 }, content = contentOf(text, random))),
                            removedIds = emptySet(),
                        )
                    }
                    2 -> devices[device].texts.randomOrNull(random)?.let { text ->
                        removed += text
                        devices[device] = devices[device].without(text)
                    }
                    else -> {
                        folder = devices[device].mergedInto(folder)
                        devices[device] = folder
                    }
                }
            }
            repeat(2) { devices.indices.forEach { folder = devices[it].mergedInto(folder).also { merged -> devices[it] = merged } } }

            assertEquals((added - removed).sorted(), folder.texts, "seed $seed")
            devices.forEach { assertEquals(folder, it, "seed $seed") }
            assertEquals(folder.items.mapNotNull { it.base }.distinct().sorted(), folder.bases.keys.toList(), "seed $seed")
        }
    }

    @Test
    fun `a copy folded into its document gives it what it lacked but what was taken out there and is left empty`() {
        val shared = empty.with("Common").with("Wrong")
        val document = shared.without("Wrong").with("Here")
        val copy = shared.with("There", song = "Changed words").numbered(2)

        val folded = copy.foldedInto(document)

        assertTrue(copy.isCopyToFold)
        assertEquals(document.fileName, folded.fileName)
        assertEquals(listOf("Common", "Here", "There"), folded.texts)
        assertEquals(folded, copy.foldedInto(folded))
        assertEquals(empty.numbered(2), copy.emptied())
        assertFalse(copy.emptied().isCopyToFold)
        assertFalse(document.isCopyToFold)
    }

    @Test
    fun `a copy of a copy is the document’s and one whose document is gone becomes it`() {
        val copy = empty.with("There").let { it.copy(fileName = conflictCopyName(conflictCopyName(it.fileName, 2), 3)) }

        assertEquals(copy.copy(fileName = empty.fileName), copy.foldedInto(null))
    }

    @Test
    fun `what a later version put into a copy besides its items stays in it`() {
        val notes = empty.with("There", song = "Before")
        val copy = notes.copy(unknownFields = """{"over":["${notes.bases.keys.single()}"]}""").numbered(2)

        assertEquals(copy.copy(song = null, items = emptyList()), copy.emptied())
    }

    private fun SongNotes.numbered(number: Int) = copy(fileName = conflictCopyName(fileName, number))

    @Test
    fun `a text only a later version’s member names is kept`() {
        val notes = empty.with("Old", song = "Before").with("New", song = "After")
        val before = notes.bases.entries.single { it.value == "Before" }.key
        val item = SongNote(id = "z", base = null, line = null, content = SongNote.Content.Unknown, unknownFields = """{"over":["$before"]}""")

        assertEquals(setOf("Before", "After"), notes.copy(items = notes.items + item).tidiedWithout("Old").bases.values.toSet())
    }

    private fun SongNotes.tidiedWithout(text: String) = copy(items = items.filterNot { it.content == SongNote.Content.Text(text) }).tidied()

    @Test
    fun `no more ids of what was taken out are kept than the document has room for`() {
        val notes = empty.copy(removed = List(SongNotes.MAX_REMOVED + 5) { "id$it" })

        assertEquals(SongNotes.MAX_REMOVED, notes.tidied().removed.size)
    }

    @Test
    fun `a song has one document under every spelling of its name and a followed one has its own`() {
        assertEquals(SongNotes.fileNameFor("café.cho"), SongNotes.fileNameFor("CAFE\u0301.cho"))
        assertNotEquals(SongNotes.fileNameFor("café.cho"), SongNotes.fileNameFor("followed:0a1b/café.cho"))
    }

    private companion object {
        val SONG = NotedSong(fileName = "the_animals-house.cho", title = "House", artist = "The Animals")
    }
}
