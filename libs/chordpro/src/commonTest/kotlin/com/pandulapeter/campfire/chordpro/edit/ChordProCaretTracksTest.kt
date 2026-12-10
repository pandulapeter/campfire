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
        val (text, caret) = caretIn("{x_campfire_groove: name=\"A\"}\n{x_campfire_track: kick: x . x . | x x}¦\n{x_campfire_track: hat: x x x x x x x x}")
        val written = ChordProCaretTracks.trackAdded(text, caret, "bass")!!
        assertEquals(
            "{x_campfire_groove: name=\"A\"}\n{x_campfire_track: kick: x . x . | x x}\n{x_campfire_track: bass: . . . . | . .}\n{x_campfire_track: hat: x x x x x x x x}",
            written.text,
        )
        assertEquals(written.text.indexOf("bass: ") + 6, written.selectionStart)
    }

    @Test
    fun `a track added from the groove line goes after its last track at its resolution`() {
        val (text, caret) = caretIn("{x_campfire_groove: name=\"A\" time=\"3/4\"}¦\n{x_campfire_track: kick: x . . . . . | x . . . . .}\n\n{x_campfire_groove: B}")
        val written = ChordProCaretTracks.trackAdded(text, caret, "snare")!!
        assertTrue("{x_campfire_track: kick: x . . . . . | x . . . . .}\n{x_campfire_track: snare: . . . . . . | . . . . . .}\n\n" in written.text)
    }

    @Test
    fun `the backing menu adds a track to the groove the caret is in — else to the first`() {
        val text = "{x_campfire_groove: A}\n{x_campfire_track: kick: x .}\n\nWords\n{x_campfire_groove: B}\n{x_campfire_track: hat: x x x x}"
        val inSecond = ChordProCaretTracks.trackAddedToGroove(text, text.length, "rim")!!.text
        assertTrue(inSecond.endsWith("{x_campfire_track: hat: x x x x}\n{x_campfire_track: rim: . . . .}"))
        val elsewhere = ChordProCaretTracks.trackAddedToGroove(text, text.indexOf("Words"), "rim")!!.text
        assertTrue("{x_campfire_track: kick: x .}\n{x_campfire_track: rim:  . . . . . . . .}\n" in elsewhere)
        assertNull(ChordProCaretTracks.trackAddedToGroove("Words", 0, "rim"))
    }

    @Test
    fun `a fill is added under its track once and found after`() {
        val (text, caret) = caretIn("{x_campfire_groove: A}\n{x_campfire_track: rhythm guitar: x . u .}¦\n{x_campfire_track: kick: x}")
        val added = ChordProCaretTracks.fillOf(text, caret)!!
        assertEquals("{x_campfire_groove: A}\n{x_campfire_track: rhythm guitar: x . u .}\n{x_campfire_track: rhythm guitar fill: . . . .}\n{x_campfire_track: kick: x}", added.text)
        val found = ChordProCaretTracks.fillOf(added.text, caret)!!
        assertEquals(added.text, found.text)
        assertEquals(added.text.indexOf("fill: ") + 6, found.selectionStart)
        assertTrue(ChordProCaretTracks.trackAt(added.text, caret)!!.hasFill)
    }
}
