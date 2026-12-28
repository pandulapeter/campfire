/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class EditorInsertionWritesTest {

    @Test
    fun `a bracketed insertion goes around the selection inside the line`() {
        val state = TextFieldState("Hello world", TextRange(6, 11))

        state.insert(EditorInsertion(label = "Chord", prefix = "[", suffix = "]", isOwnLine = false))

        assertEquals("Hello [world]", state.text.toString())
        assertEquals(TextRange(7, 12), state.selection)
    }

    @Test
    fun `a chord inserted inside a chord selects the one there`() {
        val state = TextFieldState("Hello [Am]world", TextRange(8))

        state.insert(EditorInsertion(label = "Chord", prefix = "[", suffix = "]", isOwnLine = false))

        assertEquals("Hello [Am]world", state.text.toString())
        assertEquals(TextRange(7, 9), state.selection)
    }

    @Test
    fun `a chord around a selection of several lines goes around its first line only`() {
        val state = TextFieldState("He leans\nThey call", TextRange(3, 13))

        state.insert(EditorInsertion(label = "Chord", prefix = "[", suffix = "]", isOwnLine = false))

        assertEquals("He [leans]\nThey call", state.text.toString())
    }

    @Test
    fun `a chord around a selection starting at the end of the line above goes around its selected words`() {
        val state = TextFieldState("Line one\nword two", TextRange(8, 13))

        state.insert(EditorInsertion(label = "Chord", prefix = "[", suffix = "]", isOwnLine = false))

        assertEquals("Line one\n[word] two", state.text.toString())
    }

    @Test
    fun `a chord around part of a chord selects the one there`() {
        val state = TextFieldState("Hello [Am]world", TextRange(8, 9))

        state.insert(EditorInsertion(label = "Chord", prefix = "[", suffix = "]", isOwnLine = false))

        assertEquals("Hello [Am]world", state.text.toString())
        assertEquals(TextRange(7, 9), state.selection)
    }

    @Test
    fun `an annotation around a selection ending inside a chord selects that chord`() {
        val state = TextFieldState("Hello [Am]world", TextRange(2, 8))

        state.insert(EditorInsertion(label = "Annotation", prefix = "[*", suffix = "]", isOwnLine = false))

        assertEquals("Hello [Am]world", state.text.toString())
        assertEquals(TextRange(7, 9), state.selection)
    }

    @Test
    fun `a section inserted inside another goes after it`() {
        val state = TextFieldState("{sov}\nLa la\n{eov}\n\nOh", TextRange(8))

        state.insert(EditorInsertion.songSection(label = "Chorus", name = "chorus"))

        assertEquals("{sov}\nLa la\n{eov}\n\n{start_of_chorus}\n\n{end_of_chorus}\n\nOh", state.text.toString())
        assertEquals(TextRange("{sov}\nLa la\n{eov}\n\n{start_of_chorus}\n".length), state.selection)
    }

    @Test
    fun `a section given a name of its own writes it as its label`() {
        val state = TextFieldState("{sov}\nLa la\n{eov}", TextRange(3))

        state.insert(EditorInsertion.songSection(label = "Verse", name = "verse", sectionLabel = "Verse 2, quiet"))

        assertEquals("{sov}\nLa la\n{eov}\n\n{start_of_verse: label=\"Verse 2, quiet\"}\n\n{end_of_verse}", state.text.toString())
        assertEquals(TextRange(state.text.indexOf("\n\n{end_of_verse}") + 1), state.selection)
    }

    @Test
    fun `a section around selected lines of another still splits it`() {
        val state = TextFieldState("{sov}\nLa\nOh\n{eov}", TextRange(9, 11))

        state.insert(EditorInsertion.songSection(label = "Chorus", name = "chorus"))

        assertEquals("{sov}\nLa\n{start_of_chorus}\nOh\n{end_of_chorus}\n{eov}", state.text.toString())
    }

    @Test
    fun `a directive at a caret in the middle of a line gets a line of its own`() {
        val state = TextFieldState("Hello world", TextRange(5))

        state.insert(EditorInsertion.directive(label = "Comment", name = "comment"))

        assertEquals("Hello\n{comment: }\n world", state.text.toString())
        assertEquals(TextRange(16), state.selection)
    }

    @Test
    fun `a comment around several selected lines writes each of them as a comment of its own`() {
        val text = "Intro\nPlay softly\n\n  let the bass ring\nOutro"
        val state = TextFieldState(text, TextRange(6, text.length - 5))

        state.insert(EditorInsertion.comment(label = "Comment", name = "comment_italic"))

        val written = "Intro\n{comment_italic: Play softly}\n{comment_italic: let the bass ring}\nOutro"
        assertEquals(written, state.text.toString())
        assertEquals(TextRange("Intro\n{comment_italic: ".length, written.length - "}\nOutro".length), state.selection)
    }

    @Test
    fun `a comment around a part of one line keeps it as it is`() {
        val state = TextFieldState("Play softly", TextRange(5, 11))

        state.insert(EditorInsertion.comment(label = "Comment", name = "comment"))

        assertEquals("Play \n{comment: softly}", state.text.toString())
    }

    @Test
    fun `a section is written around what is selected`() {
        val state = TextFieldState("La la", TextRange(0, 5))

        state.insert(EditorInsertion.section(label = "Chorus", name = "chorus"))

        assertEquals("{start_of_chorus}\nLa la\n{end_of_chorus}", state.text.toString())
    }

    @Test
    fun `a section around whole selected lines closes right after the last of them`() {
        val text = "Intro\nLa la\nLa la la\nOutro"
        val state = TextFieldState(text, TextRange(6, 21))

        state.insert(EditorInsertion.section(label = "Verse", name = "verse"))

        assertEquals("Intro\n{start_of_verse}\nLa la\nLa la la\n{end_of_verse}\nOutro", state.text.toString())
        assertEquals(TextRange("Intro\n{start_of_verse}\n".length, "Intro\n{start_of_verse}\nLa la\nLa la la".length), state.selection)
    }

    @Test
    fun `a section around lines selected with the break before them opens right before the first of them`() {
        val text = "Intro\nLa la\nOutro"
        val state = TextFieldState(text, TextRange(5, 11))

        state.insert(EditorInsertion.section(label = "Verse", name = "verse"))

        assertEquals("Intro\n{start_of_verse}\nLa la\n{end_of_verse}\nOutro", state.text.toString())
    }

    @Test
    fun `a tab with nothing selected puts the caret after the name of its top string`() {
        val state = TextFieldState("", TextRange(0))

        state.insert(EditorInsertion.tab(label = "Tab", selector = "guitar", staff = listOf("e|---|", "B|---|")))

        assertEquals("{start_of_tab-guitar}\ne|---|\nB|---|\n{end_of_tab}", state.text.toString())
        assertEquals(TextRange("{start_of_tab-guitar}\ne|".length), state.selection)
    }

    @Test
    fun `sheet music with nothing selected starts a tune header with the caret below it`() {
        val state = TextFieldState("", TextRange(0))

        state.insert(EditorInsertion.sheetMusic(label = "Sheet music", header = listOf("X:1", "L:1/8", "K:G")))

        assertEquals("{start_of_abc}\nX:1\nL:1/8\nK:G\n\n{end_of_abc}", state.text.toString())
        assertEquals(TextRange("{start_of_abc}\nX:1\nL:1/8\nK:G\n".length), state.selection)
    }

    @Test
    fun `sheet music for an instrument names it in its opening directive only`() {
        val state = TextFieldState("", TextRange(0))

        state.insert(EditorInsertion.sheetMusic(label = "Sheet music", header = listOf("X:1", "K:G")).writtenFor("violin"))

        assertEquals("{start_of_abc-violin}\nX:1\nK:G\n\n{end_of_abc}", state.text.toString())
    }

    @Test
    fun `sheet music around a selection only wraps it`() {
        val state = TextFieldState("X:1\nK:D\nDEF|", TextRange(0, 12))

        state.insert(EditorInsertion.sheetMusic(label = "Sheet music", header = listOf("X:1", "L:1/8", "K:G")))

        assertEquals("{start_of_abc}\nX:1\nK:D\nDEF|\n{end_of_abc}", state.text.toString())
    }

    @Test
    fun `metadata goes into the header wherever the caret is`() {
        val text = "{title: Song}\n\nLa la"
        val state = TextFieldState(text, TextRange(text.length))

        state.insert(EditorInsertion.metadata(label = "Artist", name = "artist"))

        assertEquals("{title: Song}\n{artist: }\n\nLa la", state.text.toString())
        assertEquals(TextRange("{title: Song}\n{artist: ".length), state.selection)
    }

    private val stroke = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"0\" path=\"0 0\"}"
    private val chorus = EditorInsertion.section(label = "Chorus", name = "chorus")
    private val comment = EditorInsertion.comment(label = "Comment", name = "comment")

    /** [text] with [insertion] made around what stands between its two `^`s, or at its one. */
    private fun inserted(text: String, insertion: EditorInsertion): String {
        val start = text.indexOf('^')
        val end = text.lastIndexOf('^').let { if (it == start) start else it - 1 }
        val state = TextFieldState(text.replace("^", ""), TextRange(start, end))
        state.insert(insertion)
        return state.text.toString()
    }

    @Test
    fun `a directive never comes between a line drawn on and its strokes`() {
        listOf("One", "{start_of_tab}\ne|-0-|\n{end_of_tab}", "{start_of_grid}\n| C |\n{end_of_grid}", "{start_of_abc}\nX:1\n{end_of_abc}").forEach { drawn ->
            listOf("$stroke\n$stroke\n^$drawn", "$stroke\n$stroke^\n$drawn", "$stroke\n^$stroke\n$drawn", "$stroke\n{x_campfire^_mark}\n$drawn").forEach { text ->
                val strokes = text.replace("^", "").removeSuffix(drawn)
                assertEquals("Intro\n{comment: }\n$strokes$drawn", inserted("Intro\n$text", comment), text)
            }
        }
    }

    @Test
    fun `a section around lines drawn on takes their strokes along and leaves those of the next line`() {
        val expected = "Intro\n{start_of_chorus}\n$stroke\nOne\nTwo\n{end_of_chorus}\n$stroke\nThree"
        listOf("^One\nTwo^\n$stroke\nThree", "^One\nTwo\n^$stroke\nThree", "^One\nTwo\n$stroke\n^Three", "^One\nTwo\n{x_camp^", "^One\nTwo\n$stroke^\nThree").forEach { lines ->
            val text = "Intro\n$stroke\n" + if (lines.endsWith("camp^")) lines + stroke.removePrefix("{x_camp") + "\nThree" else lines
            assertEquals(expected, inserted(text, chorus), text)
        }
    }

    @Test
    fun `strokes alone selected are no lines to wrap`() {
        assertEquals("{start_of_chorus}\n\n{end_of_chorus}\n$stroke\nOne", inserted("^$stroke^\nOne", chorus))
    }

    @Test
    fun `lines drawn on made comments leave no stroke for the next line`() {
        assertEquals("{comment: One}\n{comment: Two}\nThree", inserted("$stroke\n^One\n$stroke\nTwo^\nThree", comment))
        assertEquals("{comment: One}\nTwo", inserted("$stroke\n^One^\nTwo", comment))
        assertEquals("$stroke\nPlay \n{comment: softly}", inserted("$stroke\nPlay ^softly^", comment))
    }

    @Test
    fun `the start of a line drawn on made a comment leaves the strokes to the rest of the line`() {
        assertEquals("{comment: One}\n$stroke\n$stroke\n two three", inserted("$stroke\n$stroke\n^One^ two three", comment))
        assertEquals("{comment: One}\n{comment: Two}\n$stroke\n three", inserted("$stroke\n^One\n$stroke\nTwo^ three", comment))
    }

    @Test
    fun `a chorus recall is a line of its own whatever is selected and nothing selected is lost`() {
        val recall = EditorInsertion.directive(label = "Repeat chorus", name = "chorus", hasValue = false)
        assertEquals("Some words here\n{chorus}\nTwo", inserted("^Some words here^\nTwo", recall))
        assertEquals("Some [G]words here\n{chorus}", inserted("Some [G]^words^ here", recall))
        assertEquals("Some words\n{chorus}", inserted("Some^ words", recall))
        assertEquals("$stroke\nOne\n{chorus}\n$stroke\nTwo", inserted("^$stroke\nOne\n^$stroke\nTwo", recall))
        assertEquals("One\n{chorus}\nTwo", inserted("One\n^\nTwo", recall))
        assertEquals("going \\\non\n{chorus}\nTwo", inserted("^going \\^\non\nTwo", recall))
        assertEquals("{chorus}", inserted("^", recall))
    }

    @Test
    fun `a section around the first half of a line going on in the next takes the whole line`() {
        assertEquals("{start_of_chorus}\ngoing \\\non\n{end_of_chorus}\nTwo", inserted("^going \\^\non\nTwo", chorus))
    }
}
