/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricEdit
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.visual.VisualLineFieldState.Companion.WORDS_START
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VisualLineFieldStateTest {

    @Test
    fun `a letter typed is written and drawn at once`() {
        val field = fieldOf("Paper boat", caret = 0)
        field.type { insert(selection.start, "A ") }
        assertEquals(listOf(Written(0, 0, "A ")), field.written)
        assertEquals("A Paper boat", field.state.lyrics.text)
        assertEquals(WORDS_START + "A Paper boat", field.state.text.text.toString())
    }

    @Test
    fun `the first words of a line of chords alone go after the chord the caret stands at`() {
        fun chordsAfterTyping(words: String, chords: List<Pair<String, Int>>, caret: Int): List<Pair<String, Int>> {
            val line = ChordProLine.Lyrics(text = words, chords = chords.map { (name, position) -> ChordProLine.Lyrics.Chord(position = position, name = name, isAnnotation = false) })
            val field = Field(VisualLineFieldState(line, caret))
            field.type { insert(selection.start, "He") }
            field.type { insert(selection.start, "llo") }
            assertEquals("Hello", field.state.lyrics.text.trim())
            return field.state.lyrics.chords.map { it.name to it.position }
        }
        assertEquals(listOf("G" to 0), chordsAfterTyping("", listOf("G" to 0), caret = 0))
        assertEquals(listOf("C" to 0, "G" to 6), chordsAfterTyping(" ", listOf("C" to 0, "G" to 1), caret = 0))
        assertEquals(listOf("C" to 0, "G" to 1), chordsAfterTyping(" ", listOf("C" to 0, "G" to 1), caret = 1))
    }

    @Test
    fun `the draft catching up with what was typed puts nothing back`() {
        val field = fieldOf("Paper boat", caret = 10)
        field.type { insert(selection.start, "s") }
        field.type { insert(selection.start, "!") }
        // The draft comes back with the first letter while the second is still on its way.
        field.state.follow(lyricsOf("Paper boats"))
        assertEquals("Paper boats!", field.state.lyrics.text)
        assertEquals(WORDS_START + "Paper boats!", field.state.text.text.toString())
    }

    @Test
    fun `a change from elsewhere is followed and the caret kept in the words`() {
        val field = fieldOf("Paper boat", caret = 6)
        field.state.follow(lyricsOf("Boat"))
        assertEquals("Boat", field.state.lyrics.text)
        assertEquals(WORDS_START + "Boat", field.state.text.text.toString())
        assertEquals(TextRange(WORDS_START.length + 1), field.state.text.selection)
    }

    @Test
    fun `the caret and the selection stay by their letters as the line changes elsewhere`() {
        fun selectionAfter(old: String, start: Int, end: Int, new: String): TextRange {
            val field = fieldOf(old, caret = 0)
            field.state.text.edit { selection = TextRange(WORDS_START.length + start, WORDS_START.length + end) }
            field.state.follow(lyricsOf(new))
            return field.state.selection
        }
        // Typing undone and done again, letters doubling their neighbour too.
        assertEquals(TextRange(3), selectionAfter("abcXYZdef", 6, 6, "abcdef"))
        assertEquals(TextRange(6), selectionAfter("abcdef", 3, 3, "abcXYZdef"))
        assertEquals(TextRange(2), selectionAfter("hello", 3, 3, "helo"))
        assertEquals(TextRange(3), selectionAfter("helo", 2, 2, "hello"))
        // Letters replaced around the caret, and letters changed before it, after it, and before a selection.
        assertEquals(TextRange(10), selectionAfter("Paper boat here", 8, 8, "Paper ship here"))
        assertEquals(TextRange(4), selectionAfter("Paper boat", 6, 6, "Big boat"))
        assertEquals(TextRange(2), selectionAfter("Paper boat", 2, 2, "Paper ship"))
        assertEquals(TextRange(4, 8), selectionAfter("Paper boat", 6, 10, "Big boat"))
    }

    @Test
    fun `a line changed elsewhere under a selection reaching before its words keeps it on them`() {
        val chorded = { position: Int -> ChordProLine.Lyrics(text = "Paper boat", chords = listOf(ChordProLine.Lyrics.Chord(position = position, name = "G", isAnnotation = false))) }
        listOf(chorded(2), lyricsOf("Paper boats")).forEach { changed ->
            val state = VisualLineFieldState(chorded(6), caret = 0, areChordsInline = true)
            state.text.edit { selection = TextRange(0, WORDS_START.length + 3) }
            state.follow(changed)
            assertEquals(TextRange(WORDS_START.length, WORDS_START.length + 3), state.text.selection)
        }
    }

    @Test
    fun `a field with no words is at their start until a letter is typed`() {
        val field = fieldOf("", caret = 0)
        assertTrue(field.state.isEmptyAtStart)
        field.type { insert(selection.start, "A") }
        assertFalse(field.state.isEmptyAtStart)
        assertFalse(fieldOf("Paper boat", caret = 0).state.isEmptyAtStart)
    }

    @Test
    fun `Backspace at the start of the words joins the line`() {
        val field = fieldOf("Paper boat", caret = 0)
        field.type { delete(0, WORDS_START.length) }
        assertEquals(1, field.joins)
        assertEquals(WORDS_START + "Paper boat", field.state.text.text.toString())
    }

    @Test
    fun `Backspace that selects what it takes before taking it joins the line`() {
        listOf("Paper boat", "").forEach { words ->
            val field = fieldOf(words, caret = 0)
            field.type { selection = TextRange(0, WORDS_START.length) }
            assertEquals(0, field.joins)
            field.type { delete(0, WORDS_START.length) }
            assertEquals(1, field.joins)
            assertEquals(WORDS_START + words, field.state.text.text.toString())
            assertEquals(TextRange(WORDS_START.length), field.state.text.selection)
        }
    }

    @Test
    fun `Delete before the words joins nothing and leaves the caret in the words`() {
        val field = fieldOf("Paper boat", caret = 0)
        field.state.text.edit { selection = TextRange(0) }
        field.type { delete(0, WORDS_START.length) }
        assertEquals(0, field.joins)
        assertEquals(WORDS_START + "Paper boat", field.state.text.text.toString())
        assertTrue(field.state.text.selection.start >= WORDS_START.length, "${field.state.text.selection}")
    }

    @Test
    fun `a zero width space pasted is not written`() {
        val field = fieldOf("Paper boat", caret = 5)
        field.type { insert(selection.start, "$WORDS_START!") }
        assertEquals(listOf(Written(5, 5, "!")), field.written)
        assertEquals(WORDS_START + "Paper! boat", field.state.text.text.toString())
    }

    @Test
    fun `letters composed ahead of the words or over their start are left as the keyboard wrote them until the field settles`() {
        // The marker kept behind what is composed before it, and taken along with the first word it is composed over.
        listOf(TextRange(0) to "ÁPaper boat", TextRange(0, WORDS_START.length + 5) to "Á boat").forEach { (place, expected) ->
            val field = fieldOf("Paper boat", caret = 0)
            field.state.text.edit { selection = TextRange(WORDS_START.length) }
            listOf(place to "´", TextRange(0, 1) to "Á").forEach { (range, composed) ->
                field.type(isSettled = false) {
                    replace(range.min, range.max, composed)
                    selection = TextRange(1)
                }
            }
            assertEquals(expected, field.state.lyrics.text)
            assertEquals("Á", field.state.text.text.take(1).toString())
            assertEquals(1, field.state.caret)
            field.state.settle()
            assertEquals(WORDS_START + expected, field.state.text.text.toString())
            assertEquals(TextRange(WORDS_START.length + 1), field.state.text.selection)
        }
    }

    @Test
    fun `a no break space pasted is written as a space`() {
        val field = fieldOf("Paperboat", caret = 5)
        field.type { insert(selection.start, NO_BREAK_SPACE) }
        assertEquals(listOf(Written(5, 5, " ")), field.written)
        assertEquals("Paper boat", field.state.lyrics.text)
    }

    @Test
    fun `a chord typed in brackets takes the place of its letters and the words typed next follow it`() {
        val field = fieldOf("Oh boat", caret = 3)
        "[Am7]my ".forEach { letter -> field.type { insert(selection.start, letter.toString()) } }
        assertEquals(listOf("Am7" to true), field.chords)
        assertEquals("Oh my boat", field.state.lyrics.text)
        assertEquals(listOf(3 to "Am7"), field.state.lyrics.chords.map { it.position to it.name })
        assertEquals(WORDS_START + "Oh my boat", field.state.text.text.toString())
        assertEquals(6, field.state.caret)
    }

    @Test
    fun `brackets typed around no chord are words`() {
        val field = fieldOf("Paper boat", caret = 5)
        " [softly]]".forEach { letter -> field.type { insert(selection.start, letter.toString()) } }
        assertEquals(emptyList(), field.chords)
        assertEquals("Paper [softly]] boat", field.state.lyrics.text)
        assertEquals(WORDS_START + "Paper [softly]] boat", field.state.text.text.toString())
    }

    @Test
    fun `a line pasted with its chords has them over its words in the step of its words`() {
        val field = fieldOf("", caret = 0)
        field.type { insert(selection.start, "[G]Paper [C]boat") }
        assertEquals("Paper boat", field.state.lyrics.text)
        assertEquals(listOf(0 to "G", 6 to "C"), field.state.lyrics.chords.map { it.position to it.name })
        assertEquals(listOf("G" to false, "C" to false), field.chords)
        assertEquals(listOf(Written(0, 0, "Paper boat")), field.written)
        assertEquals(WORDS_START + "Paper boat", field.state.text.text.toString())
    }

    @Test
    fun `a bracket typed is seen until the one closing it makes the chord`() {
        val field = fieldOf("boat", caret = 0)
        val seen = "[Am]".map { letter ->
            field.type { insert(selection.start, letter.toString()) }
            field.state.text.text.toString().removePrefix(WORDS_START)
        }
        assertEquals(listOf("[boat", "[Aboat", "[Amboat", "boat"), seen)
        assertEquals(listOf("Am" to true), field.chords)
    }

    @Test
    fun `a pair closed by its first bracket makes the chord too`() {
        val field = fieldOf("Am] boat", caret = 0)
        field.type { insert(selection.start, "[") }
        assertEquals(listOf("Am" to true), field.chords)
        assertEquals(" boat", field.state.lyrics.text)
    }

    @Test
    fun `several lines pasted are handed over as a paste and one line pasted with a break as a break`() {
        val field = fieldOf("Paper boat", caret = 6)
        field.type { insert(selection.start, "One\r\n\r\nTwo") }
        field.type { insert(selection.start, "Three\n") }
        assertEquals(listOf("One\n\nTwo"), field.pastes)
        assertEquals(listOf(Written(6, 6, "Three\n")), field.breaks)
        assertEquals(WORDS_START + "Paper boat", field.state.text.text.toString())
    }

    @Test
    fun `lines pasted keep their brackets for the paste to read as chordpro`() {
        val field = fieldOf("Paper boat", caret = 6)
        field.type { insert(selection.start, "[G]One\n[C]Two") }
        assertEquals(listOf("[G]One\n[C]Two"), field.pastes)
    }

    @Test
    fun `a line break typed is handed over and the words left as they were`() {
        val field = fieldOf("Paper boat", caret = 6)
        field.type { insert(selection.start, "\n") }
        assertEquals(emptyList(), field.written)
        assertEquals(listOf(Written(6, 6, "\n")), field.breaks)
        assertEquals(WORDS_START + "Paper boat", field.state.text.text.toString())
    }

    @Test
    fun `the last word of a line with no chord taken empties it`() {
        val field = fieldOf("A", caret = 1)
        field.type { delete(WORDS_START.length, WORDS_START.length + 1) }
        assertEquals(emptyList(), field.written)
        assertEquals(1, field.emptied)
    }

    @Test
    fun `the last word of a line with a chord taken leaves the chord`() {
        val field = Field(VisualLineFieldState(ChordProLine.Lyrics(text = "A", chords = listOf(ChordProLine.Lyrics.Chord(position = 0, name = "G", isAnnotation = false))), caret = 1))
        field.type { delete(WORDS_START.length, WORDS_START.length + 1) }
        assertEquals(listOf(Written(0, 1, "")), field.written)
        assertEquals(0, field.emptied)
    }

    @Test
    fun `a chord row’s marks are words while the line is typed into`() {
        val field = fieldOf("", caret = 0)
        "[G] - ".forEach { letter -> field.type { insert(selection.start, letter.toString()) } }
        val row = listOf(
            ChordProLine.Lyrics.Chord(position = 0, name = "G", isAnnotation = false),
            ChordProLine.Lyrics.Chord(position = 1, name = "-", isAnnotation = true, isMark = true),
        )
        field.state.follow(ChordProLine.Lyrics(text = "   ", chords = row))
        "oh".forEach { letter -> field.type { insert(selection.start, letter.toString()) } }
        assertEquals(" - oh", field.state.lyrics.text)
        assertEquals(listOf("G"), field.state.lyrics.chords.map { it.name })
        assertEquals(WORDS_START + " - oh", field.state.text.text.toString())
    }

    @Test
    fun `a word composed in a field typing has left is handed over once and whole`() {
        val field = fieldOf("Paper", caret = 5)
        var ahead = ""
        // As a touch keyboard composes: the word so far replaced where it still stands, else put in at the caret.
        var composed: TextRange? = null
        listOf("H", "He", "Hel").forEach { word ->
            field.state.text.edit {
                val at = composed ?: selection
                replace(at.min, at.max, word)
                selection = TextRange(at.min + word.length)
                field.state.typedAhead(this) { ahead = it }
                composed = TextRange(at.min, at.min + word.length).takeIf { it.max <= length && asCharSequence().substring(it.min, it.max) == word }
            }
        }
        assertEquals("Hel", ahead)
    }

    @Test
    fun `a run goes on once the line typed is written`() {
        val field = fieldOf("", caret = 0)
        field.type { insert(selection.start, "A") }
        // The pending line written by its first letter, the field following the line written.
        field.state.follow(lyricsOf("A"))
        field.type { insert(selection.start, "b") }
        assertEquals(1, field.runs.distinct().size)
        assertEquals(2, field.runs.size)
    }

    @Test
    fun `a chord’s name composed in its brackets over words takes their place`() {
        val field = fieldOf("Paper boat", caret = 0)
        listOf(TextRange(1, 6) to "[", TextRange(1, 2) to "[E", TextRange(1, 3) to "[Em", TextRange(1, 4) to "[Em]").forEach { (range, composed) ->
            field.type(isSettled = false) {
                replace(range.min, range.max, composed)
                selection = TextRange(range.min + composed.length)
            }
        }
        field.state.settle()
        assertEquals(listOf(0 to "Em"), field.state.lyrics.chords.map { it.position to it.name })
        assertEquals(WORDS_START + " boat", field.state.text.text.toString())
    }

    @Test
    fun `brackets filled in or corrected make the chord once the caret leaves them and not before`() {
        val filled = fieldOf("[] boat", caret = 1)
        "Am7".forEach { letter ->
            filled.type { insert(selection.start, letter.toString()) }
            filled.leavePair()
        }
        assertEquals("[Am7] boat", filled.state.lyrics.text)
        filled.moveCaret(7)
        assertEquals(listOf("Am7" to true), filled.chords)
        assertEquals(" boat", filled.state.lyrics.text)
        assertEquals(WORDS_START + " boat", filled.state.text.text.toString())
        assertEquals(2, filled.state.caret)
        val corrected = fieldOf("Paper [Anm]boat", caret = 9)
        corrected.type { delete(selection.start - 1, selection.start) }
        corrected.leavePair()
        assertEquals(emptyList(), corrected.chords)
        corrected.leavePair(isEnding = true)
        assertEquals(listOf(6 to "Am"), corrected.state.lyrics.chords.map { it.position to it.name })
        assertEquals("Paper boat", corrected.state.lyrics.text)
    }

    @Test
    fun `brackets left are words where they name no chord or were not typed into or a chord is picked in them`() {
        val field = fieldOf("[Am] soft [] boat", caret = 2)
        field.moveCaret(11)
        "low".forEach { letter -> field.type { insert(selection.start, letter.toString()) } }
        field.moveCaret(0)
        assertEquals("[Am] soft [low] boat", field.state.lyrics.text)
        field.moveCaret(3)
        field.type { insert(selection.start, "7") }
        field.state.keepPair()
        field.moveCaret(0)
        assertEquals("[Am7] soft [low] boat", field.state.lyrics.text)
        assertEquals(emptyList(), field.chords)
    }

    @Test
    fun `a bracket typed over words takes their place as any character does`() {
        val field = fieldOf("Paper boat", caret = 0)
        field.type {
            replace(1, 6, "[")
            selection = TextRange(2)
        }
        assertEquals(WORDS_START + "[ boat", field.state.text.text.toString())
        assertEquals(listOf(Written(0, 5, "[")), field.written)
    }

    @Test
    fun `what is typed before the field settles is what is typed after it does`() = repeat(TYPED_LINES) { seed ->
        val (settled, unsettled) = listOf(true, false).map { isSettled ->
            val random = Random(seed)
            val chords = listOf(0, 3, 7).filter { random.nextBoolean() }.map { ChordProLine.Lyrics.Chord(position = it, name = "Am", isAnnotation = false) }
            val field = Field(VisualLineFieldState(ChordProLine.Lyrics(text = "the sea", chords = chords), caret = random.nextInt(8), areChordsInline = random.nextBoolean()))
            // Never both: a Backspace takes the bracket before it, which is gone once the field settles.
            val keys = listOf("K", "G", NO_BREAK_SPACE) + if (random.nextBoolean()) listOf("[", "]") else listOf("")
            repeat(12) {
                val typed = keys.random(random)
                field.type(isSettled) { if (typed.isNotEmpty()) insert(selection.start, typed) else if (selection.start > 1) delete(selection.start - 1, selection.start) }
            }
            field.state.lyrics
        }
        assertEquals(settled, unsettled, "seed $seed")
    }

    /** What a field typed into reported. */
    private class Field(val state: VisualLineFieldState) {
        val written = mutableListOf<Written>()
        val runs = mutableListOf<TypingRun?>()

        /** The chords typed, and whether each was an undo step of its own. */
        val chords = mutableListOf<Pair<String, Boolean>>()
        val breaks = mutableListOf<Written>()
        val pastes = mutableListOf<String>()
        var emptied = 0
        var joins = 0

        /** Edits the field as the user would, then lets it take the change as its input transformation does, and settles it as the frame after does. */
        fun type(isSettled: Boolean = true, edit: TextFieldBuffer.() -> Unit) = take(edit).also { if (isSettled) state.settle() }

        private val typing = object : LineTyping {
            override fun edited(edit: ChordProLyricEdit, run: TypingRun?) {
                written += Written(edit.start, edit.end, edit.words)
                chords += edit.chords.map { it.name to (run == null) }
                runs += run
            }

            override fun emptied(run: TypingRun?) {
                emptied++
            }

            override fun broken(edit: ChordProLyricEdit) {
                breaks += Written(edit.start, edit.end, edit.words)
            }

            override fun pasted(text: String) {
                pastes += text
            }

            override fun joined() {
                joins++
            }
        }

        private val chordOf = { name: String -> name.takeIf { ChordProChords.parse(it) != null } }

        /** What the field does once its change is settled, or as it loses the focus. */
        fun leavePair(isEnding: Boolean = false) = state.pairLeft(typing, chordOf, isEnding)

        /** Puts the caret at [offset] of the words, as a press does. */
        fun moveCaret(offset: Int) {
            state.text.edit { selection = TextRange(WORDS_START.length + offset) }
            leavePair()
        }

        private fun take(edit: TextFieldBuffer.() -> Unit) = state.text.edit {
            edit()
            state.change(buffer = this, typing = typing, chordOf = chordOf)
        }
    }

    private data class Written(val start: Int, val end: Int, val words: String)

    private fun lyricsOf(text: String) = ChordProLine.Lyrics(text = text, chords = emptyList())

    private fun fieldOf(text: String, caret: Int) = Field(VisualLineFieldState(lyricsOf(text), caret))

    private companion object {
        const val NO_BREAK_SPACE = "\u00A0"
        const val TYPED_LINES = 500
    }
}
