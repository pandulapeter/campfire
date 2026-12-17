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

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.grid.GridPlayedChord
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.grid.TuneNote
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a section is sung over, heard in the key the page draws the section's chords in. */
class SungKeyChangeTest {

    private suspend fun loopOf(text: String, pitch: BackingPitch = BackingPitch(0, 0), tunes: Map<Int, PlayableTune> = emptyMap()) =
        backingLoopOf(BackingSource(text = STYLE + text, pitch = pitch, tabs = PLAYER, tunes = tunes), emptyMap(), referencePitch = 440)!!

    /** The pitch classes the style's bass opens each bar of the loop with, as note names. */
    private fun BackingLoop.roots() = accompaniment.tracks[0].hits.groupBy { it.tick / BAR_TICKS }.values.map { NAMES[it.first().hit.notes.single() % 12] }

    private fun BackingLoop.notesOf(track: Int?) = accompaniment.tracks[track!!].hits.map { it.hit.notes.single() }

    @Test
    fun `a verse sung after a key change plays the grid in the verse’s key and the grid in its own`() = runTest {
        assertEquals(listOf("C", "G", "D", "A"), loopOf("$GRID{transpose: 2}\n$VERSE").roots())
        assertEquals(listOf("C", "G", "A#", "F"), loopOf("$GRID{transpose: -2}\n$VERSE").roots())
        assertEquals(listOf("C", "G", "C", "G"), loopOf(GRID + VERSE).roots())
    }

    @Test
    fun `the player’s transposition and capo are added to the key change`() = runTest {
        assertEquals(listOf("E", "B", "F#", "C#"), loopOf("$GRID{transpose: 2}\n$VERSE", BackingPitch(shapeTransposition = 3, capo = 1)).roots())
    }

    @Test
    fun `a verse back in the song’s key plays a grid written after a key change in it`() = runTest {
        assertEquals(listOf("D", "A", "C", "G"), loopOf("{title: T}\n[C]la\n{transpose: 2}\n$GRID{transpose: 0}\n$VERSE").roots())
        assertEquals(listOf("D", "A", "D", "A"), loopOf("{title: T}\n[C]la\n{transpose: 2}\n$GRID$VERSE").roots())
    }

    @Test
    fun `a chorus recalled after a key change is played in it and the one before it is not`() = runTest {
        val chorus = VERSE.replace("verse", "chorus")
        assertEquals(listOf("C", "G", "C", "G", "D", "A"), loopOf("$GRID$chorus{transpose: 2}\n{chorus}\n").roots())
    }

    @Test
    fun `a verse bound by its label to a hidden grid is played in its key`() = runTest {
        val hidden = GRID.replace("\n| C", "\n{x_campfire_hidden}\n| C")
        assertEquals(listOf("D", "A"), loopOf("$hidden{transpose: 2}\n{start_of_verse: Riff}\n[C]one [G]two\n{end_of_verse}\n").roots())
    }

    @Test
    fun `a key change inside a verse moves the bars of the lines after it`() = runTest {
        val verse = "{start_of_verse}\n{x_campfire_over: Riff}\n[C]one [G]two\n{transpose: 2}\n[C]three [G]four\n{end_of_verse}\n"
        assertEquals(listOf("C", "G", "C", "G", "D", "A"), loopOf(GRID + verse).roots())
    }

    @Test
    fun `a grid changing key itself is played in the key of each line sung over it`() = runTest {
        val rising = "{start_of_grid: Riff}\n| C . . . | G . . . |\n{transpose: 2}\n| C . . . | G . . . |\n{end_of_grid}\n"
        val over = "{start_of_verse}\n{x_campfire_over: Riff}\n"
        val changing = "{transpose: 0}\n$over[C]one [G]two\n{transpose: 2}\n[C]three [G]four\n{end_of_verse}\n"
        assertEquals(listOf("C", "G", "D", "A", "C", "G", "D", "A"), loopOf(rising + changing).roots())
        val falling = "$over[C]one [G]two\n{transpose: 0}\n[C]three [G]four\n{end_of_verse}\n"
        assertEquals(listOf("C", "G", "D", "A", "D", "A", "C", "G"), loopOf(rising + falling).roots())
        val still = "{transpose: 5}\n$over[C]one [G]two\n[C]three [G]four\n{end_of_verse}\n"
        assertEquals(listOf("C", "G", "D", "A", "F", "C", "F", "C"), loopOf(rising + still).roots())
        assertEquals(listOf("D", "A", "E", "B", "G", "D", "G", "D"), loopOf(rising + still, BackingPitch(shapeTransposition = 2, capo = 0)).roots())
    }

    @Test
    fun `a bar repeated across a grid’s own key change is in the key of the line sung over it`() = runTest {
        val repeated = "{start_of_grid: Riff}\n| C . . . |\n{transpose: 2}\n| % | G . . . |\n{end_of_grid}\n"
        val verse = "{transpose: 5}\n{start_of_verse}\n{x_campfire_over: Riff}\n[C]one [G]two\n{end_of_verse}\n"
        assertEquals(listOf("C", "C", "A", "F", "F", "C"), loopOf(repeated + verse).roots())
    }

    @Test
    fun `a tab changing key itself is played in the key of the verse sung over it`() = runTest {
        fun system(fret: Int) = "  C\ne|--$fret-----|\nB|--------|\nG|--------|\nD|--------|\nA|--------|\nE|--------|\n"
        val tab = "{start_of_tab: Riff}\n${system(8)}{transpose: 2}\n${system(8)}{end_of_tab}\n"
        val loop = loopOf("$tab{transpose: 5}\n{start_of_verse}\n{x_campfire_over: Riff}\n[C]one\n{end_of_verse}\n")
        assertEquals(listOf(72, 74, 77, 77), loop.notesOf(loop.tabTrack))
        assertEquals(listOf("C", "D", "F", "F"), loop.roots())
    }

    @Test
    fun `a guitar plays the moved chords’ shapes where the words name none of them`() = runTest {
        val silent = "{start_of_verse}\n{x_campfire_over: Riff}\nNo chords here\n{end_of_verse}\n"
        val moved = loopOf("$GRID{transpose: 2}\n$silent").accompaniment.tracks[1].hits.drop(2).map { it.hit.notes }
        val written = loopOf(GRID.replace("| C . . . | G . . . |", "| D . . . | A . . . |") + silent).accompaniment.tracks[1].hits.drop(2).map { it.hit.notes }
        assertEquals(written, moved)
    }

    @Test
    fun `the notes of a tab sung over move with the verse each time through it`() = runTest {
        val tab = "{start_of_tab: Riff}\n  C\ne|--8-----|\nB|--------|\nG|--------|\nD|--------|\nA|--------|\nE|--------|\n{end_of_tab}\n"
        val verse = "{start_of_verse}\n{x_campfire_over: label=\"Riff\" times=\"2\"}\n[C]one\n{end_of_verse}\n"
        val loop = loopOf("$tab{transpose: 2}\n$verse")
        assertEquals(listOf(72, 74, 74), loop.notesOf(loop.tabTrack))
        assertEquals(listOf("C", "D", "D"), loop.roots())
    }

    @Test
    fun `the melody and the chords of a tune sung over move with the verse each time through it`() = runTest {
        val tune = "{start_of_abc}\nX:1\nT:Riff\nK:C\nC4|G4|]\n{end_of_abc}\n"
        val verse = "{start_of_verse}\n{x_campfire_over: label=\"Riff\" times=\"2\"}\n[C]one [G]two\n{end_of_verse}\n"
        val loop = loopOf("{title: T}\n[C]la\n{transpose: 2}\n$tune{transpose: 5}\n$verse", tunes = mapOf(0 to TUNE))
        // The tune arrives performed at its own key change, two semitones up.
        assertEquals(listOf(62, 69, 65, 72, 65, 72), loop.notesOf(loop.melodyTrack))
        assertEquals(listOf("D", "A", "F", "C", "F", "C"), loop.roots())
    }

    private companion object {
        const val BAR_TICKS = 1_920
        val NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        const val STYLE = "{x_campfire_style: Band}\n{x_campfire_start_of_style: label=\"Band\" time=\"4/4\"}\n{x_campfire_track: bass: R . . .}\n" +
            "{x_campfire_track: guitar: x . . .}\n{x_campfire_end_of_style}\n\n"
        const val GRID = "{start_of_grid: Riff}\n| C . . . | G . . . |\n{end_of_grid}\n"
        const val VERSE = "{start_of_verse}\n{x_campfire_over: Riff}\n[C]one [G]two\n{end_of_verse}\n"
        val GUITAR = TabTuning("guitar", listOf(40, 45, 50, 55, 59, 64))
        val PLAYER = TabPlayer(
            selectors = listOf("guitar"),
            tuning = null,
            hidesTabs = false,
            assumedTuning = { strings, _ -> GUITAR.takeIf { strings.size == 6 } },
            stringName = { "" },
            notation = ChordNotation.STANDARD,
        )
        val TUNE = PlayableTune(
            environment = 0,
            time = "4/4",
            tempo = null,
            bars = listOf("D", "A").mapIndexed { index, chord ->
                GridPlayedBar(chords = listOf(GridPlayedChord(chord, 4.0)), cells = 4, strokes = null, line = 0, bar = index)
            },
            notes = listOf(62, 69).mapIndexed { bar, note -> TuneNote(bar = bar, beat = 0.0, beats = 4.0, midiNote = note, offset = bar) },
        )
    }
}
