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

import androidx.compose.foundation.text.input.TextFieldState
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.edit.ChordProLanguages
import com.pandulapeter.campfire.chordpro.edit.ChordProLinks
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import com.pandulapeter.campfire.chordpro.model.ChordProLink
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.data.model.song.SongContent
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.ChordProTagWriter
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.rendering.testSongRenderer
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorTextEdit
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Every edit is aimed at the editor's draft, which hands it over as a function rather than writing a file, so that a
 * test can apply it to a text of its choosing - the file as a sync run left it while the sheet was open. The use cases
 * are stood in for by the `:libs:chordpro` objects their implementations delegate to.
 */
class SongMetadataEditingTest {

    private val edits = mutableListOf<EditorTextEdit>()
    private var notation = UserPreferences.Notation.STANDARD
    private var retainedField: TextFieldState? = null
    private var draft: SongContent? = null
    private val draftTarget = SongEditTarget.EditorDraft(FILE, editorKey = EDITOR)

    @Test
    fun `a tag the sheet offered and left unticked is taken off and one it never offered stays`() = runTest {
        editing().setSongTags(draftTarget, tags = listOf("Pop"), offeredTags = listOf("rock", "Pop"))
        val text = "{title: A}\n{tag: Rock}\n{tag: Synced}"
        assertEquals(setOf("Synced", "Pop"), ChordProParser.parse(editedText(text)).metadata.tags.toSet())
    }

    @Test
    fun `a decomposed tag the sheet offered and left unticked is taken off`() = runTest {
        editing().setSongTags(draftTarget, tags = emptyList(), offeredTags = listOf("Ünnep"))
        // The decomposed letter is spelled as an escape, since a literal one would not survive a tool that normalizes text.
        val text = "{title: A}\n{tag: U\u0308nnep}"
        assertEquals(emptyList(), ChordProParser.parse(editedText(text)).metadata.tags)
    }

    @Test
    fun `a link the sheet never offered stays after the ones it saved`() = runTest {
        val offered = ChordProLink(url = "https://a.example")
        val synced = ChordProLink(url = "https://synced.example")
        val saved = ChordProLink(url = "https://b.example")
        editing().setSongLinks(draftTarget, links = listOf(saved), offeredLinks = listOf(offered))
        val text = ChordProLinks.setLinks("{title: A}", listOf(offered, synced))
        assertEquals(listOf(saved.url, synced.url), ChordProParser.parse(editedText(text)).metadata.links.map { it.url })
    }

    @Test
    fun `only the details changed in the sheet are written and a field left as offered keeps what a sync run brought in`() = runTest {
        editing().setSongMetadata(
            draftTarget,
            values = mapOf(Field.ALBUM to "New", Field.COMPOSER to " X "),
            offeredValues = mapOf(Field.ALBUM to "Old", Field.COMPOSER to "X"),
        )
        val metadata = ChordProParser.parse(editedText("{title: A}\n{album: Old}\n{composer: Y}")).metadata
        assertEquals("New", metadata.album)
        assertEquals("Y", metadata.composer)
    }

    @Test
    fun `a renamed song is no longer sorted by its old title or artist`() = runTest {
        val text = "{title: The Boxer}\n{sorttitle: Boxer, The}\n{artist: Simon & Garfunkel}\n{meta: sortartist Simon}\n[C]la"
        val editing = editing()
        fun edited(field: Field, value: String) = edits.clear().let {
            editing.setSongMetadata(draftTarget, values = mapOf(field to value), offeredValues = mapOf(field to ""))
            editedText(text)
        }
        assertEquals("{title: Yesterday}\n{artist: Simon & Garfunkel}\n{meta: sortartist Simon}\n[C]la", edited(Field.TITLE, "Yesterday"))
        assertEquals("{title: The Boxer}\n{sorttitle: Boxer, The}\n{artist: Adele}\n[C]la", edited(Field.ARTIST, "Adele"))
        assertEquals(text.replace("The Boxer", "The BOXER"), edited(Field.TITLE, "The BOXER"))
        assertEquals(text.replace("title: The Boxer", "title: The Boxer (live)"), edited(Field.TITLE, "The Boxer (live)"))
    }

    @Test
    fun `a sort name typed along with a new name is what the song is sorted by`() = runTest {
        val editing = editing()
        editing.setSongMetadata(
            draftTarget,
            values = mapOf(Field.TITLE to "The Wall", Field.SORT_TITLE to "Wall", Field.ARTIST to "Pink", Field.SORT_ARTIST to "Simon"),
            offeredValues = mapOf(Field.TITLE to "The Boxer", Field.SORT_TITLE to "", Field.ARTIST to "Simon & Garfunkel", Field.SORT_ARTIST to ""),
        )
        assertEquals(
            "{title: The Wall}\n{sorttitle: Wall}\n{artist: Pink}\n{meta: sortartist Simon}\n[C]la",
            editedText("{title: The Boxer}\n{sorttitle: Boxer, The}\n{artist: Simon & Garfunkel}\n{meta: sortartist Simon}\n[C]la"),
        )
    }

    @Test
    fun `details that differ from what was offered only by surrounding spaces write nothing`() = runTest {
        val editing = editing()
        editing.setSongMetadata(draftTarget, values = mapOf(Field.ALBUM to " Old "), offeredValues = mapOf(Field.ALBUM to "Old"))
        editing.setSongPlaying(draftTarget, values = mapOf(Field.TEMPO to "120 "), offeredValues = mapOf(Field.TEMPO to "120"))
        assertEquals(emptyList(), edits)
    }

    @Test
    fun `a capo changed alone takes a key naming what sounded above the old one to the chords’ own`() = runTest {
        val text = "{title: A}\n{key: A}\n{capo: 2}\n[G]One [C]two [D]three [G]four"
        editing().setSongPlaying(draftTarget, values = mapOf(Field.KEY to "A", Field.CAPO to "4"), offeredValues = mapOf(Field.KEY to "A", Field.CAPO to "2"))
        assertEquals("{title: A}\n{key: G}\n{capo: 4}\n[G]One [C]two [D]three [G]four", editedText(text))
    }

    @Test
    fun `a key typed in the German notation is written in the draft’s which a save brings into the standard one`() = runTest {
        notation = UserPreferences.Notation.GERMAN
        val editing = editing()
        listOf("B" to "Bb", "H" to "B").forEach { (typed, saved) ->
            edits.clear()
            editing.setSongPlaying(draftTarget, values = mapOf(Field.KEY to typed), offeredValues = mapOf(Field.KEY to ""))
            val draftText = editedText("{title: A}")
            assertEquals(saved, ChordProParser.parse(testSongRenderer().fileTextOf(draftText, notation)).metadata.key)
        }
    }

    @Test
    fun `a key typed in words and small letters is written as one the transposition moves`() = runTest {
        val editing = editing()
        listOf(
            Triple(UserPreferences.Notation.STANDARD, "g major", "G major"),
            Triple(UserPreferences.Notation.STANDARD, "a minor", "A minor"),
            Triple(UserPreferences.Notation.STANDARD, "g", "G"),
            Triple(UserPreferences.Notation.GERMAN, "h-moll", "B-moll"),
            Triple(UserPreferences.Notation.GERMAN, "a", "Am"),
        ).forEach { (typedIn, typed, saved) ->
            edits.clear()
            notation = typedIn
            editing.setSongPlaying(draftTarget, values = mapOf(Field.KEY to typed), offeredValues = mapOf(Field.KEY to ""))
            assertEquals(saved, ChordProParser.parse(testSongRenderer().fileTextOf(editedText("{title: A}"), notation)).metadata.key)
        }
    }

    @Test
    fun `the draft’s text is read from the editor’s field first then from the draft it last reported for that file`() = runTest {
        val editing = editing()
        draft = SongContent(fileName = FILE, text = "reported")
        assertEquals("reported", editing.songTextOf(draftTarget))
        retainedField = TextFieldState("typed")
        assertEquals("typed", editing.songTextOf(draftTarget))
        retainedField = null
        draft = SongContent(fileName = "other.cho", text = "another song's draft")
        assertNull(editing.songTextOf(draftTarget))
    }

    @Test
    fun `a language past the cap stays when the sheet saves`() = runTest {
        val declared = (0..ChordProMetadata.MAX_LANGUAGES).map { "q$it" }
        val shown = declared.take(ChordProMetadata.MAX_LANGUAGES)
        editing().setSongLanguages(draftTarget, codes = shown.drop(1), offeredCodes = shown)
        val edited = ChordProLanguages.declaredIn(editedText(ChordProLanguages.setLanguages("{title: A}", declared)))
        assertEquals(declared.drop(1), edited)
    }

    @Test
    fun `a language the sheet never offered stays`() = runTest {
        editing().setSongLanguages(draftTarget, codes = listOf("de"), offeredCodes = listOf("en"))
        val text = "{title: A}\n{meta: language en}\n{meta: language hu}"
        assertEquals(listOf("hu", "de"), ChordProParser.parse(editedText(text)).metadata.languages)
    }

    /** What the one edit handed to the editor makes of [text]. */
    private fun editedText(text: String) = edits.single().also { assertEquals(EDITOR, it.editorKey) }.edit(text)

    private fun TestScope.editing(): SongMetadataEditing {
        val messageSink = MessageSink(backgroundScope)
        return SongMetadataEditing(
            dialogHost = DialogHost(backgroundScope),
            messageSink = messageSink,
            songTextStore = FakeSongFiles().songTextStore(backgroundScope, messageSink),
            songRenderer = testSongRenderer(),
            editorNotation = { notation },
            retainedEditorField = { editorKey -> retainedField.takeIf { editorKey == EDITOR } },
            editorDraft = { draft },
            emitEditorTextEdit = { edits += it },
            setChordProTag = ChordProTagWriter,
        )
    }

    private companion object {
        const val FILE = "song.cho"
        const val EDITOR = "editor"
    }
}
