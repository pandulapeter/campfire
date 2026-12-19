/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SongSungLinesTest {

    private val text = listOf(
        "{title: Song}",
        "{start_of_intro}", "{start_of_grid}", "| C . . . | G . . . | Am . F . | C . . . |", "{end_of_grid}", "{end_of_intro}", "",
        "{start_of_chorus}", "{x_campfire_over: Intro}", "[C]One [G]two", "[Am]Three [F]four [C]five", "{end_of_chorus}", "",
        "{start_of_verse}", "{x_campfire_over: Intro}", "[D]Nothing alike", "{end_of_verse}", "",
        "{chorus}",
    ).joinToString("\n")

    private val backing = songGridBackingOf(ChordProParser.parse(text), text, builtIns = emptyList(), tabs = null)!!

    /** What is heard at [beat] of the loop's bar [loopBar], in 4/4, the words sung aside (`SungWordsTest`). */
    private fun heardAt(loopBar: Int, beat: Int) = backing.sungLines.heardAt(backing.heardAt(loopBar)!!, beatFractionOf(beat, beats = 4))?.copy(words = null)

    @Test
    fun `the chord heard is the one over its syllable - by the bar and the beat`() {
        assertNull(heardAt(loopBar = 0, beat = 0), "the intro is heard where it is written")
        assertEquals(SungHeard(sung = 0, occurrence = 0, line = 0, chord = 0), heardAt(loopBar = 4, beat = 3))
        assertEquals(SungHeard(sung = 0, occurrence = 0, line = 0, chord = 1), heardAt(loopBar = 5, beat = 0))
        assertEquals(SungHeard(sung = 0, occurrence = 0, line = 1, chord = 0), heardAt(loopBar = 6, beat = 1))
        assertEquals(SungHeard(sung = 0, occurrence = 0, line = 1, chord = 1), heardAt(loopBar = 6, beat = 2))
        assertEquals(SungHeard(sung = 0, occurrence = 0, line = 1, chord = 2), heardAt(loopBar = 7, beat = 0))
    }

    @Test
    fun `a section whose chords do not match is followed from its first line with nothing lit`() {
        assertEquals(SungHeard(sung = 1, occurrence = 0, line = 0, chord = null), heardAt(loopBar = 9, beat = 2))
    }

    @Test
    fun `a recalled chorus is the second play of its section`() {
        assertEquals(SungHeard(sung = 0, occurrence = 1, line = 1, chord = 2), heardAt(loopBar = 15, beat = 0))
    }

    @Test
    fun `a beat counts into its bar - a short one as the meter’s`() {
        assertEquals(0.5, beatFractionOf(2, beats = 4))
        assertEquals(0.0, beatFractionOf(0, beats = 0))
        assertEquals(true, beatFractionOf(5, beats = 4) < 1.0)
    }

    @Test
    fun `a short bar lights its last chord on its own beat`() = runTest {
        val text = listOf(
            "{time: 4/4}", "{start_of_grid: Verse}", "{x_campfire_hidden}", "| C . . . | G . D |", "| C . . . | C . . . |", "{end_of_grid}",
            "{start_of_verse: Verse}", "[C]Morning has [G]come and [D]gone a-[C]gain", "{end_of_verse}",
        ).joinToString("\n")
        val backing = songGridBackingOf(ChordProParser.parse(text), text, builtIns = emptyList(), tabs = null)!!
        val loop = backingLoopOf(BackingSource(text = text), emptyMap(), referencePitch = 440)
        val beat = MetronomeBeat(beatIndex = 2, barIndex = 0, level = BeatLevel.NORMAL, isSubdivision = false, accompanimentBar = 1)
        val heard = backing.sungLines.heardAt(backing.heardAt(1)!!, loop.beatFractionOf(loopBar = 1, beat = beat))
        assertEquals(SungHeard(sung = 0, occurrence = 0, line = 0, chord = 2), heard?.copy(words = null))
    }

    @Test
    fun `a section’s pickup is lit over the end of the play before it and the rest over its own play`() {
        val text = listOf(
            "{start_of_grid: Riff}", "| G . . . | . . D . G . D . |", "{end_of_grid}", "",
            "{start_of_verse}", "{x_campfire_over: Riff}", "She [D]was a [G]fast [D]machine [G]now", "{end_of_verse}",
        ).joinToString("\n")
        val backing = songGridBackingOf(ChordProParser.parse(text), text, builtIns = emptyList(), tabs = null)!!
        fun heardAt(loopBar: Int, beat: Int) = backing.sungLines.heardAt(backing.heardAt(loopBar)!!, beatFractionOf(beat, beats = 4))
        assertNull(heardAt(loopBar = 1, beat = 2), "the riff’s own chords before the pickup light nothing sung")
        val pickup = heardAt(loopBar = 1, beat = 3)
        assertEquals(SungHeard(sung = 0, occurrence = 0, line = 0, chord = 0), pickup?.copy(words = null))
        assertEquals("was a ", pickup?.words?.rangeOn(0, "She was a fast machine now".length)?.let("She was a fast machine now"::substring))
        assertEquals(SungHeard(sung = 0, occurrence = 0, line = 0, chord = 1), heardAt(loopBar = 2, beat = 0)?.copy(words = null))
    }

    /** What is heard at [beat] of the loop's bar [loopBar] of [text], in 4/4, and what its words light of [line], the line they start on. */
    private fun heardOf(text: String, line: String, loopBar: Int, beat: Int): Pair<SungHeard?, String?> {
        val backing = songGridBackingOf(ChordProParser.parse(text), text, builtIns = emptyList(), tabs = null)!!
        val heard = backing.sungLines.heardAt(backing.heardAt(loopBar)!!, beatFractionOf(beat, beats = 4))
        return heard?.copy(words = null) to heard?.words?.let { words -> words.rangeOn(words.from.line, line.length)?.let(line::substring) }
    }

    @Test
    fun `the words a section opens with before its first chord are lit over the turnaround of the play before it`() {
        val text = listOf(
            "{start_of_grid: Verse}", "{x_campfire_hidden}", "| Am . . . | C . . . | Am . E7 . |", "{end_of_grid}", "",
            "{start_of_verse}", "{x_campfire_over: Verse}", "There [Am]is a [C]house in New Or[Am]leans", "{end_of_verse}", "",
            "{start_of_verse}", "{x_campfire_over: Verse}", "My [Am]mother [C]was a tai[Am]lor", "{end_of_verse}",
        ).joinToString("\n")
        assertEquals(SungHeard(sung = 0, occurrence = 0, line = 0, chord = 2) to "leans", heardOf(text, "There is a house in New Orleans", loopBar = 2, beat = 1))
        assertEquals(SungHeard(sung = 1, occurrence = 0, line = 0, chord = null) to "My ", heardOf(text, "My mother was a tailor", loopBar = 2, beat = 2))
        assertEquals(SungHeard(sung = 1, occurrence = 0, line = 0, chord = 0) to "mother ", heardOf(text, "My mother was a tailor", loopBar = 3, beat = 0))
    }

    @Test
    fun `with no turnaround they are lit over the second half of the last bar before them - a grid’s own play too`() {
        val text = listOf(
            "{start_of_grid: Riff}", "| G . . . | D . . . |", "{end_of_grid}", "",
            "{start_of_verse}", "{x_campfire_over: Riff}", "Oh, [G]give me a [D]home", "{end_of_verse}",
        ).joinToString("\n")
        assertNull(heardOf(text, "Oh, give me a home", loopBar = 1, beat = 1).first)
        assertEquals(SungHeard(sung = 0, occurrence = 0, line = 0, chord = null) to "Oh, ", heardOf(text, "Oh, give me a home", loopBar = 1, beat = 2))
    }

    @Test
    fun `a section opening on its chord or after an annotation alone moves nothing before its play`() {
        listOf("[G]Give me a [D]home", "[*All] [G]Give me a [D]home").forEach { line ->
            val text = listOf(
                "{start_of_grid: Riff}", "| G . . . | D . . . |", "{end_of_grid}", "",
                "{start_of_verse}", "{x_campfire_over: Riff}", line, "{end_of_verse}",
            ).joinToString("\n")
            assertNull(heardOf(text, line, loopBar = 1, beat = 3).first, line)
        }
    }

    @Test
    fun `a verse number or quote mark before the first chord is no lead-in`() {
        listOf("2. \"[G]Give me a [D]home", "\u201C[G]Give me a [D]home", "3) [G]Give me a [D]home").forEach { line ->
            val text = listOf(
                "{start_of_grid: Riff}", "| G . . . | D . . . |", "{end_of_grid}", "",
                "{start_of_verse}", "{x_campfire_over: Riff}", line, "{end_of_verse}",
            ).joinToString("\n")
            assertNull(heardOf(text, line, loopBar = 1, beat = 3).first, line)
        }
        val numbered = listOf(
            "{start_of_grid: Riff}", "| G . . . | D . . . |", "{end_of_grid}", "",
            "{start_of_verse}", "{x_campfire_over: Riff}", "99 [G]bottles of [D]beer", "{end_of_verse}",
        ).joinToString("\n")
        assertEquals(SungHeard(sung = 0, occurrence = 0, line = 0, chord = null) to "99 ", heardOf(numbered, "99 bottles of beer", loopBar = 1, beat = 2))
    }
}
