/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.rendering

import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.Notation
import com.pandulapeter.campfire.data.model.song.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class SongRendererTest {

    private val renderer = testSongRenderer()

    private fun spelling(accidentals: UserPreferences.Accidentals) = UserPreferences.ChordSpelling(accidentals = accidentals, notation = Notation.STANDARD)

    @Test
    fun `a key is moved by the file’s transpose and the transposition then spelled and drawn with signs`() {
        assertEquals("A♯", renderer.renderKey(key = "G", transpose = 0, transposition = 3, spelling = spelling(UserPreferences.Accidentals.SHARPS)))
        assertEquals("B♭", renderer.renderKey(key = "G", transpose = 0, transposition = 3, spelling = spelling(UserPreferences.Accidentals.FLATS)))
        assertEquals("B♭", renderer.renderKey(key = "G", transpose = 1, transposition = 2, spelling = spelling(UserPreferences.Accidentals.FLATS)))
    }

    @Test
    fun `a key saying more than its name is named and moved by its name alone on the lists and the page alike`() {
        val key = "F# (capo 2, E shapes)"
        assertEquals("F♯", renderer.renderKey(key = key, transpose = 0, transposition = 0, spelling = UserPreferences.ChordSpelling.Default))
        assertEquals("G", renderer.renderKey(key = key, transpose = 0, transposition = 1, spelling = UserPreferences.ChordSpelling.Default))
        assertEquals("G", renderer.transposedSong("{key: $key}\n[F#]one [B]two", transposition = 1, spelling = UserPreferences.ChordSpelling.Default).metadata.key)
    }

    @Test
    fun `a capo chart’s sounding key names the key that sounds over its shapes as its shapes’ key does`() {
        val chords = "\n[D]a [G]b [A]c [Bm]d [D]e [G]f [A]g [D]h"
        val sounding = renderer.transposedSong("{key: G}\n{capo: 5}$chords", transposition = 5, spelling = UserPreferences.ChordSpelling.Default)
        assertEquals("G", sounding.metadata.key)
        assertEquals("G", renderer.transposedSong("{key: D}\n{capo: 5}$chords", transposition = 5, spelling = UserPreferences.ChordSpelling.Default).metadata.key)
        assertEquals("G", renderer.renderSong("{key: G}\n{capo: 5}$chords", transposition = 0, spelling = UserPreferences.ChordSpelling.Default).metadata.key)
    }

    @Test
    fun `a tab is moved by the capo the player puts on - an octave up where it would leave the neck`() {
        assertEquals(listOf("e|---5---|"), tabLinesOf("{capo: 2}\n{start_of_tab}\ne|---3---|\n{end_of_tab}", transposition = 2, capo = 0))
        assertEquals(listOf("e|--9--12--|"), tabLinesOf("{start_of_tab}\ne|--0--3--|\n{end_of_tab}", transposition = 0, capo = 3))
    }

    @Test
    fun `prettify breaks a grid’s lines four bars each as the app writes them`() {
        val text = "{title: Song}\n\n{start_of_grid}\n| C | D |\n| E | F | G |\n{end_of_grid}\n"
        assertEquals("{title: Song}\n\n{start_of_grid}\n| C | D | E | F |\n| G |\n{end_of_grid}\n", renderer.prettifyText(text))
    }

    private fun tabLinesOf(text: String, transposition: Int, capo: Int) = renderer
        .transposedSong(text, transposition = transposition, spelling = UserPreferences.ChordSpelling.Default, capo = capo)
        .blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filterIsInstance<ChordProLine.Tab>().map { it.text }

    @Test
    fun `a file with no key is named by the key its chords are in`() {
        val song = Song(
            fileName = "song.cho",
            title = "Song",
            artist = "",
            key = null,
            transpose = 0,
            tags = emptyList(),
            languages = emptyList(),
            coverArtUrl = null,
            hasChords = true,
            canUpdateFileName = false,
            lastModified = 0,
            size = 0,
        )
        assertEquals("A", renderer.renderKey(song = song, transposition = 2, spelling = UserPreferences.ChordSpelling.Default, inferredKey = "G"))
        assertEquals("E", renderer.renderKey(song = song.copy(key = "D"), transposition = 2, spelling = UserPreferences.ChordSpelling.Default, inferredKey = "G"))
        assertNull(renderer.renderKey(song = song, transposition = 2, spelling = UserPreferences.ChordSpelling.Default, inferredKey = null))
    }

    @Test
    fun `a song file’s text is inferred to be in the key its parsed song is`() {
        val text = "[G]one [C]two [D]three [G]four"
        assertEquals("G", renderer.inferredKeyOfText(text))
        assertEquals(inferredKeyOf(renderer.transposedSong(text, transposition = 0, spelling = UserPreferences.ChordSpelling.Default)), renderer.inferredKeyOfText(text))
    }

    @Test
    fun `a numbering counts a song naming no key from the key its chords suggest - moved with the song`() {
        val text = "[G]one [C]two [D]three [G]four"
        val roman = UserPreferences.ChordSpelling(accidentals = UserPreferences.Accidentals.SHARPS, notation = Notation.ROMAN)
        val inferred = renderer.inferredKeyOfText(text)!!
        val moved = renderer.movedKey(inferredKey = inferred, transposition = 2, spelling = roman)
        val page = renderer.notatedSong(renderer.transposedSong(text, transposition = 2, spelling = roman), roman, inferredKey = moved)

        assertEquals("A", moved)
        assertEquals(listOf("I", "IV", "V", "I"), lyricChordsOf(page))
        assertNull(page.metadata.key)
        // The editor's Visual pane, which has no inferred key at hand, works it out.
        assertEquals(listOf("I", "IV", "V", "I"), lyricChordsOf(renderer.renderSong(text, transposition = 0, spelling = roman)))
        assertEquals(listOf("G", "C", "D", "G"), lyricChordsOf(renderer.renderSong(text, transposition = 0, spelling = UserPreferences.ChordSpelling.Default)))
    }

    private fun lyricChordsOf(song: ChordProSong) =
        song.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filterIsInstance<ChordProLine.Lyrics>().flatMap { line -> line.chords.map { it.name } }

    @Test
    fun `a song with no key has no rendered key`() =
        assertNull(renderer.renderKey(key = null, transpose = 0, transposition = 3, spelling = UserPreferences.ChordSpelling.Default))

    @Test
    fun `a file survives the trip into the editor’s notation and back`() {
        val text = "{key: Bb}\n[Bb]One [B]two [F]three"
        val editorText = renderer.editorTextOf(text, Notation.GERMAN)
        assertNotEquals(text, editorText)
        assertEquals(text, renderer.fileTextOf(editorText, Notation.GERMAN))
    }

    @Test
    fun `strokes stay on their notes through a save and an undo and another save in the reader’s notation`() {
        fun file(note: Int, tab: String) = "{x_campfire_mark: tool=\"pen\" color=\"red\" note=\"$note\" path=\"0 0\"}\r\n{sot}\r\n$tab\r\n{eot}\r\n[Bb]Words\r\n"
        fun typed(note: Int, tab: String) = renderer.editorTextOf(file(note, tab), Notation.GERMAN).replace("\r\n", "\n")
        val opened = file(1, "e|-0-1-|")
        val saved = renderer.fileTextOf(typed(1, "e|-7-0-1-|"), Notation.GERMAN, replacedFileText = opened)
        assertEquals(file(2, "e|-7-0-1-|"), saved)
        // The undo takes back what the save wrote into the field, and the next one the note typed too.
        assertEquals(saved, renderer.fileTextOf(typed(1, "e|-7-0-1-|"), Notation.GERMAN, replacedFileText = saved))
        assertEquals(opened, renderer.fileTextOf(typed(1, "e|-0-1-|"), Notation.GERMAN, replacedFileText = saved))
    }

    @Test
    fun `strokes stay on their words through a save and an undo and another save in the reader’s notation`() {
        fun file(at: Int, words: String) = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"$at\" path=\"0 0\"}\r\n[Bb]$words\r\n"
        fun typed(at: Int, words: String) = renderer.editorTextOf(file(at, words), Notation.GERMAN).replace("\r\n", "\n")
        val opened = file(4, "One two")
        val saved = renderer.fileTextOf(typed(4, "One and two"), Notation.GERMAN, replacedFileText = opened)
        assertEquals(file(8, "One and two"), saved)
        assertEquals(saved, renderer.fileTextOf(typed(4, "One and two"), Notation.GERMAN, replacedFileText = saved))
        assertEquals(opened, renderer.fileTextOf(typed(4, "One two"), Notation.GERMAN, replacedFileText = saved))
    }

    @Test
    fun `the editor’s text is kept for the same file and notation and worked out again for another notation`() {
        val text = "[Bb]One [B]two"
        val german = renderer.editorTextOf(text, Notation.GERMAN)
        assertSame(german, renderer.editorTextOf(text, Notation.GERMAN))
        assertEquals(text, renderer.editorTextOf(text, Notation.STANDARD))
        assertEquals(german, renderer.editorTextOf(text, Notation.GERMAN))
    }

    @Test
    fun `the editor’s text is transposed in its own notation`() = assertEquals(
        "[C]One",
        renderer.transposeText("[H]One", semitones = 1, accidentals = UserPreferences.Accidentals.ORIGINAL, notation = Notation.GERMAN),
    )
}
