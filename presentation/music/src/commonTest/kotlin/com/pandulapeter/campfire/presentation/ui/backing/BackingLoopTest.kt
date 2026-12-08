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

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.voicings.ChordVoicings
import com.pandulapeter.campfire.chordpro.voicings.soundingNotes
import com.pandulapeter.campfire.data.model.preferences.BackingChannel
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BackingLoopTest {

    private suspend fun loopOf(vararg lines: String, storedShapes: Map<String, String> = emptyMap(), pitch: BackingPitch = BackingPitch(0, 0)) =
        backingLoopOf(BackingSource(text = lines.joinToString("\n"), pitch = pitch), storedShapes, referencePitch = 440)

    private val grid = arrayOf("{start_of_grid}", "| C . . . | G . . . |", "{end_of_grid}")

    @Test
    fun `a built-in style the text names plays as it ships`() = runTest {
        val loop = loopOf("{x_campfire_backing: rock}", *grid)!!
        assertEquals(BackingStyleKind.BUILT_IN, loop.styleKind)
        assertEquals(BuiltInBackingStyles.read("rock")!!.tracks.map { it.kind }, loop.instruments)
    }

    @Test
    fun `a style the text defines plays before a built-in of its name`() = runTest {
        val loop = loopOf(
            "{x_campfire_backing: rock}",
            "{x_campfire_style: name=\"rock\"}",
            "{x_campfire_track: pad: ~}",
            *grid,
        )!!
        assertEquals(BackingStyleKind.CUSTOM, loop.styleKind)
        assertEquals(listOf(BackingInstrument.PAD), loop.instruments)
    }

    @Test
    fun `a text naming no style plays the automatic one`() = runTest {
        val loop = loopOf(*grid)!!
        assertEquals(BackingStyleKind.AUTOMATIC, loop.styleKind)
        assertEquals(listOf(BackingInstrument.GUITAR), loop.instruments)
    }

    @Test
    fun `a style of another meter gives way to the automatic one of the grid’s`() = runTest {
        val loop = loopOf("{x_campfire_backing: waltz}", "{time: 4/4}", *grid)!!
        assertEquals(BackingStyleKind.AUTOMATIC, loop.styleKind)
        assertEquals(TimeSignature.COMMON_TIME, loop.timeSignature)
    }

    @Test
    fun `the grid’s tempo and time signature are the loop’s and the defaults stand in for none`() = runTest {
        val loop = loopOf("{tempo: 96}", "{time: 3/4}", "{start_of_grid}", "| C . . | G . . |", "{end_of_grid}")!!
        assertEquals(96, loop.bpm)
        assertEquals(TimeSignature(3, 4), loop.timeSignature)
        assertEquals(listOf(BackingInstrument.BASS, BackingInstrument.GUITAR), loop.instruments)
        val plain = loopOf(*grid)!!
        assertEquals(120, plain.bpm)
        assertEquals(TimeSignature.COMMON_TIME, plain.timeSignature)
    }

    @Test
    fun `every grid plays one after another at the first one’s tempo and time signature`() = runTest {
        val loop = loopOf(
            "{tempo: 96}",
            "{start_of_grid: label=\"Verse\"}",
            "|: C . . . | G . . . :|",
            "{end_of_grid}",
            "{tempo: 140}",
            "{start_of_grid: label=\"Chorus\"}",
            "| F . . . |",
            "{end_of_grid}",
        )!!
        assertEquals(5, loop.accompaniment.bars)
        assertEquals(96, loop.bpm)
    }

    @Test
    fun `the pattern bar each loop bar plays is how far into its section it is`() = runTest {
        val loop = loopOf(
            "{start_of_grid: label=\"Intro\"}",
            "| C . . . | G . . . |",
            "{end_of_grid}",
            "{start_of_grid: label=\"Verse\"}",
            "|: F . . . | C . . . :|",
            "{end_of_grid}",
        )!!
        assertEquals(listOf(0, 1, 0, 1, 2, 3), loop.barsIntoSection)
        assertEquals(loop.accompaniment.bars, loop.barsIntoSection.size)
    }

    @Test
    fun `a text with no grid plays nothing`() = runTest {
        assertNull(loopOf("{title: Nothing}", "[C]Words"))
    }

    @Test
    fun `a guitar plays the player’s shape for a chord and the capo raises it`() = runTest {
        val g = ChordProChords.parse("G")!!
        val pick = ChordVoicings.all(g, ChordTuning.GUITAR).first { it != ChordVoicings.default(g, ChordTuning.GUITAR) }
        val text = arrayOf("{x_campfire_style: name=\"Hit\"}", "{x_campfire_track: guitar: x . . .}", "{x_campfire_backing: Hit}", "{start_of_grid}", "| G |", "{end_of_grid}")
        val loop = loopOf(*text, storedShapes = mapOf(g.id to ChordVoicings.write(pick)), pitch = BackingPitch(shapeTransposition = 0, capo = 2))!!
        assertEquals(pick.soundingNotes(ChordTuning.GUITAR, capo = 2), loop.accompaniment.tracks.single().hits.first().hit.notes)
    }

    @Test
    fun `the mixer sets each track’s level by its kind and a mute silences it`() = runTest {
        val loop = loopOf("{x_campfire_backing: rock}", *grid)!!
        val mixer = BackingMixer(channels = mapOf("drums" to BackingChannel(volume = 0.5f), "bass" to BackingChannel(volume = 0.8f, isMuted = true)))
        val levels = loop.mixedBy(mixer).tracks.map { it.level }
        val expected = loop.instruments.map { instrument ->
            when (BackingMixKind.of(instrument!!)) {
                BackingMixKind.DRUMS -> 0.5f
                BackingMixKind.BASS -> 0f
                else -> 1f
            }
        }
        assertEquals(expected, levels)
    }
}
