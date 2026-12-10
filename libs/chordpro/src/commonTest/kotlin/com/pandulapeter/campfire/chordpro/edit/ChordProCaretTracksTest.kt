/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretWrites.Written
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProCaretTracksTest {

    private fun caretIn(marked: String) = marked.replace("¦", "") to marked.indexOf('¦')

    private fun marked(written: Written?) = written?.let { it.text.replaceRange(it.selectionStart, it.selectionStart, "¦") }

    private fun step(marked: String, token: String) = caretIn(marked).let { (text, caret) -> marked(ChordProCaretTracks.stepWritten(text, caret, caret, token)) }

    @Test
    fun `a step is typed over and the caret moves to the next one across a bar line`() {
        assertEquals("{x_campfire_track: kick: x . X | ¦. x}", step("{x_campfire_track: kick: x . ¦x | . x}", "X"))
        assertEquals("{x_campfire_track: bass: R . 5 . | ¦R}", step("{x_campfire_track: bass: R . 5 ¦7 | R}", "."))
    }

    @Test
    fun `the last step typed over leaves the caret before the attributes`() {
        assertEquals("{x_campfire_track: bass: R . 5 R¦ ; octave=\"-1\"}", step("{x_campfire_track: bass: R . 5 ¦. ; octave=\"-1\"}", "R"))
    }

    @Test
    fun `between steps and past the last a step is inserted`() {
        assertEquals("{x_campfire_track: kick: x . x¦}", step("{x_campfire_track: kick: x .¦}", "x"))
        assertEquals("{x_campfire_track: kick: x . x¦ ; volume=\"1\"}", step("{x_campfire_track: kick: x . ; volume=\"1\"¦}", "x"))
        assertEquals("{x_campfire_track: kick: x¦}", step("{x_campfire_track: kick:¦}", "x"))
    }

    @Test
    fun `a track added under a track has its bars of rests in its column`() {
        val (text, caret) = caretIn("{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x . x . | x x}¦\n{x_campfire_track: hat: x x x x x x x x}")
        val written = ChordProCaretTracks.trackAdded(text, caret, "bass")!!
        assertEquals(
            "{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x . x . | x x}\n{x_campfire_track: bass: . . . . | . .}\n{x_campfire_track: hat: x x x x x x x x}",
            written.text,
        )
        assertEquals(written.text.indexOf("bass: ") + 6, written.selectionStart)
    }

    @Test
    fun `a track added from the groove line goes after its last track at its resolution`() {
        val (text, caret) = caretIn(
            "{x_campfire_start_of_groove: label=\"A\" time=\"3/4\"}¦\n{x_campfire_track: kick: x . . . . . | x . . . . .}\n{x_campfire_end_of_groove}\n\n{x_campfire_start_of_groove: B}",
        )
        val written = ChordProCaretTracks.trackAdded(text, caret, "snare")!!
        assertTrue("{x_campfire_track: kick: x . . . . . | x . . . . .}\n{x_campfire_track: snare: . . . . . . | . . . . . .}\n{x_campfire_end_of_groove}\n" in written.text)
    }

    @Test
    fun `a track added to a groove of no track goes between its start and end lines and never to a track outside it`() {
        val (text, caret) = caretIn("{x_campfire_start_of_groove: A}¦\n{x_campfire_end_of_groove}\n{x_campfire_track: kick: x . x .}")
        val written = ChordProCaretTracks.trackAdded(text, caret, "hat")!!
        assertEquals("{x_campfire_start_of_groove: A}\n{x_campfire_track: hat: . . . . . . . .}\n{x_campfire_end_of_groove}\n{x_campfire_track: kick: x . x .}", written.text)
        assertEquals(listOf("hat"), ChordProBacking.stylesIn(written.text).single().tracks.map { it.instrument })
    }

    @Test
    fun `the backing menu finds the groove the caret is in — else the first`() {
        val text = "{x_campfire_start_of_groove: A}\n{x_campfire_track: kick: x .}\n\nWords\n{x_campfire_start_of_groove: B}\n{x_campfire_track: hat: x x x x}"
        assertEquals(text.indexOf("\n{x_campfire_track: hat"), ChordProCaretTracks.grooveLineFor(text, text.length))
        assertEquals(text.indexOf("\n{x_campfire_track: kick"), ChordProCaretTracks.grooveLineFor(text, text.indexOf("Words")))
        assertNull(ChordProCaretTracks.grooveLineFor("Words", 0))
    }

    @Test
    fun `a groove written with CRLF breaks gets its tracks and fills written with them`() {
        val marked = "{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x . x . | x x}¦\n{x_campfire_track: hat: x x x x x x x x}\n" +
            "{x_campfire_end_of_groove}\n"
        val written = { marked: String, write: (String, Int) -> Written? -> caretIn(marked).let { (text, caret) -> marked(write(text, caret)) } }
        val crlf = { text: String -> text.replace("\n", "\r\n") }
        listOf<(String, Int) -> Written?>(
            { text, caret -> ChordProCaretTracks.trackAdded(text, caret, "bass") },
            { text, caret -> ChordProCaretTracks.fillOf(text, caret) },
            { text, _ -> ChordProCaretTracks.trackAdded(text, text.indexOf("}"), "bass") },
        ).forEach { write ->
            val result = written(crlf(marked), write)!!
            assertEquals(crlf(written(marked, write)!!), result)
            assertNull(Regex("(?<!\r)\n").find(result))
        }
    }

    @Test
    fun `the backing menu finds the groove the caret is in whatever breaks its lines`() {
        val text = "{x_campfire_start_of_groove: A}\n{x_campfire_track: kick: x .}\n\nWords\n{x_campfire_start_of_groove: B}\n{x_campfire_track: hat: x x x x}"
        listOf("\r\n", "\r").forEach { separator ->
            val written = text.replace("\n", separator)
            assertEquals(written.indexOf("$separator{x_campfire_track: hat"), ChordProCaretTracks.grooveLineFor(written, written.length))
            assertEquals(written.indexOf("$separator{x_campfire_track: kick"), ChordProCaretTracks.grooveLineFor(written, written.indexOf("Words")))
        }
    }

    @Test
    fun `a bar line is inserted and never types over a step`() {
        assertEquals("{x_campfire_track: kick: x . |¦ x .}", step("{x_campfire_track: kick: x . ¦x .}", "|"))
    }

    @Test
    fun `a fill is added under its track once and found after`() {
        val (text, caret) = caretIn("{x_campfire_start_of_groove: A}\n{x_campfire_track: rhythm guitar: x . u .}¦\n{x_campfire_track: kick: x}\n{x_campfire_end_of_groove}")
        val added = ChordProCaretTracks.fillOf(text, caret)!!
        assertEquals(
            "{x_campfire_start_of_groove: A}\n{x_campfire_track: rhythm guitar: x . u .}\n{x_campfire_fill: rhythm guitar:  . . . .}\n" +
                "{x_campfire_track: kick: x}\n{x_campfire_end_of_groove}",
            added.text,
        )
        val found = ChordProCaretTracks.fillOf(added.text, caret)!!
        assertEquals(added.text, found.text)
        assertEquals(added.text.indexOf(". . . ."), found.selectionStart)
        assertNull(ChordProCaretTracks.fillOf(added.text, added.text.indexOf(". . . .")))
        assertTrue(ChordProCaretTracks.trackAt(added.text, caret)!!.hasFill)
    }
}
