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
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackingLoopTest {

    private suspend fun loopOf(vararg lines: String, storedShapes: Map<String, String> = emptyMap(), pitch: BackingPitch = BackingPitch(0, 0)) =
        backingLoopOf(BackingSource(text = lines.joinToString("\n"), pitch = pitch), storedShapes, referencePitch = 440)

    private val grid = arrayOf("{start_of_grid}", "| C . . . | G . . . |", "{end_of_grid}")

    @Test
    fun `a built-in style the text names plays as it ships`() = runTest {
        val loop = loopOf("{x_campfire_style: rock}", *grid)!!
        assertEquals(BackingStyleKind.BUILT_IN, loop.styleKind)
        assertEquals(BuiltInBackingStyles.read("rock")!!.tracks.map { it.kind }, loop.instruments)
    }

    @Test
    fun `a style the text defines plays before a built-in of its name`() = runTest {
        val loop = loopOf(
            "{x_campfire_style: rock}",
            "{x_campfire_start_of_style: label=\"rock\"}",
            "{x_campfire_track: pad: ~}",
            "{x_campfire_end_of_style}",
            *grid,
        )!!
        assertEquals(BackingStyleKind.CUSTOM, loop.styleKind)
        assertEquals(listOf(BackingInstrument.PAD), loop.instruments)
    }

    @Test
    fun `a style needing a newer version plays the automatic one and never a built-in of its name`() = runTest {
        val loop = loopOf(
            "{x_campfire_style: rock}",
            "{x_campfire_start_of_style: label=\"rock\" requires=\"tuplets\"}",
            "{x_campfire_track: pad: ~}",
            "{x_campfire_end_of_style}",
            *grid,
        )!!
        assertEquals(BackingStyleKind.AUTOMATIC, loop.styleKind)
        assertEquals(listOf(BackingInstrument.GUITAR), loop.instruments)
    }

    @Test
    fun `a text naming no style plays the automatic one`() = runTest {
        val loop = loopOf(*grid)!!
        assertEquals(BackingStyleKind.AUTOMATIC, loop.styleKind)
        assertEquals(listOf(BackingInstrument.GUITAR), loop.instruments)
    }

    @Test
    fun `a style of another meter gives way to the automatic one of the grid’s`() = runTest {
        val loop = loopOf("{x_campfire_style: waltz}", "{time: 4/4}", *grid)!!
        assertEquals(BackingStyleKind.AUTOMATIC, loop.styleKind)
        assertEquals(TimeSignature.COMMON_TIME, loop.accompaniment.spans.single().timeSignature)
    }

    @Test
    fun `the grid’s tempo and time signature are the loop’s and the defaults stand in for none`() = runTest {
        val loop = loopOf("{tempo: 96}", "{time: 3/4}", "{start_of_grid}", "| C . . | G . . |", "{end_of_grid}")!!
        assertEquals(96, loop.accompaniment.spans.single().bpm)
        assertEquals(TimeSignature(3, 4), loop.accompaniment.spans.single().timeSignature)
        assertEquals(listOf(BackingInstrument.BASS, BackingInstrument.GUITAR), loop.instruments)
        val plain = loopOf(*grid)!!
        assertEquals(120, plain.accompaniment.spans.single().bpm)
        assertEquals(TimeSignature.COMMON_TIME, plain.accompaniment.spans.single().timeSignature)
    }

    @Test
    fun `a cut time written as its sign plays in 2 over 2`() = runTest {
        for (sign in listOf("C|", "¢")) {
            val loop = loopOf("{time: $sign}", "{start_of_grid}", "| C . | G . |", "{end_of_grid}")!!
            assertEquals(TimeSignature(2, 2), loop.accompaniment.spans.single().timeSignature)
        }
    }

    @Test
    fun `every grid plays one after another each at its own tempo from its first bar`() = runTest {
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
        assertEquals(listOf(0 to 96, 4 to 140), loop.accompaniment.spans.map { it.firstBar to it.bpm })
    }

    @Test
    fun `a section in a meter of its own plays its bars in it`() = runTest {
        val loop = loopOf(
            "{time: 4/4}",
            "{tempo: 120}",
            "{start_of_grid: label=\"Verse\"}",
            "| C . . . | G . . . |",
            "{end_of_grid}",
            "{time: 3/4}",
            "{tempo: 90}",
            "{start_of_grid: label=\"Waltz\"}",
            "| F . . | C . . |",
            "{end_of_grid}",
        )!!
        val spans = loop.accompaniment.spans
        assertEquals(listOf(0, 2), spans.map { it.firstBar })
        assertEquals(listOf(TimeSignature.COMMON_TIME, TimeSignature(3, 4)), spans.map { it.timeSignature })
        assertEquals(listOf(120, 90), spans.map { it.bpm })
        // Both bars of the waltz are whole: three cells to its three beats.
        assertEquals(emptyMap(), loop.accompaniment.shortBars)
    }

    @Test
    fun `a tempo played at on the device keeps every later tempo in its ratio`() = runTest {
        val text = listOf(
            "{tempo: 100}",
            "{start_of_grid: label=\"Verse\"}",
            "| C . . . |",
            "{end_of_grid}",
            "{tempo: 150}",
            "{start_of_grid: label=\"Chorus\"}",
            "| F . . . |",
            "{end_of_grid}",
        ).joinToString("\n")
        val loop = backingLoopOf(BackingSource(text = text, tempo = 120), storedShapes = emptyMap(), referencePitch = 440)!!
        assertEquals(listOf(120, 180), loop.accompaniment.spans.map { it.bpm })
    }

    @Test
    fun `a style plays only in the sections of its own meter and the others in their meter’s automatic one`() = runTest {
        val loop = loopOf(
            "{x_campfire_style: waltz}",
            "{time: 3/4}",
            "{start_of_grid: label=\"Verse\"}",
            "| C . . | G . . |",
            "{end_of_grid}",
            "{time: 4/4}",
            "{start_of_grid: label=\"Chorus\"}",
            "| F . . . |",
            "{end_of_grid}",
        )!!
        assertEquals(listOf(BackingStyleKind.BUILT_IN, BackingStyleKind.AUTOMATIC), loop.styles.map { it.kind })
        assertEquals(listOf(TimeSignature(3, 4), TimeSignature.COMMON_TIME), loop.accompaniment.spans.map { it.timeSignature })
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
    fun `the last bar of each section of several bars plays the fills and a section of one bar none`() = runTest {
        val loop = loopOf(
            "{start_of_grid: label=\"Verse\"}",
            "| C . . . | G . . . | F . . . | C . . . |",
            "{end_of_grid}",
            "{start_of_grid: label=\"Chorus\"}",
            "| F . . . | C . . . | G . . . | C . . . |",
            "{end_of_grid}",
            "{start_of_grid: label=\"Tag\"}",
            "| C . . . |",
            "{end_of_grid}",
        )!!
        assertEquals(listOf(false, false, false, true, false, false, false, true, false), loop.fillBars)
        assertTrue(loop.isFillBar(12))
        assertFalse(loop.isFillBar(8))
    }

    /** The bars of [this] track that have a hit, a bar being 1,920 ticks in 4/4. */
    private fun AccompanimentTrack.barsWithHits() = hits.map { it.tick / 1920 }.toSet()

    private val drumsAndBass = arrayOf(
        "{x_campfire_style: Beat}",
        "{x_campfire_start_of_style: label=\"Beat\"}",
        "{x_campfire_track: kick: x . x .}",
        "{x_campfire_track: bass: R . 5 .}",
        "{x_campfire_track: pad: ~}",
        "{x_campfire_end_of_style}",
    )

    @Test
    fun `a silent intro plays its bars with the drums alone at its own tempo`() = runTest {
        val loop = loopOf(
            *drumsAndBass,
            "{tempo: 80}",
            "{start_of_grid: label=\"Intro\"}",
            "| . . . . | . . . . |",
            "{end_of_grid}",
            "{tempo: 140}",
            "{start_of_grid: label=\"Verse\"}",
            "| C . . . |",
            "{end_of_grid}",
        )!!
        assertEquals(3, loop.accompaniment.bars)
        assertEquals(listOf(0 to 80, 2 to 140), loop.accompaniment.spans.map { it.firstBar to it.bpm })
        val (kick, bass, pad) = loop.accompaniment.tracks
        assertEquals(setOf(0, 1, 2), kick.barsWithHits())
        assertEquals(setOf(2), bass.barsWithHits())
        assertEquals(setOf(2), pad.barsWithHits())
    }

    @Test
    fun `a text whose only grid is silent plays nothing`() = runTest {
        assertNull(loopOf(*drumsAndBass, "{start_of_grid}", "| . . . . | % |", "{end_of_grid}"))
    }

    private val drumBreak = arrayOf(
        "{start_of_grid: label=\"Verse\"}",
        "| C . . . |",
        "{end_of_grid}",
        "{start_of_grid: label=\"Break\"}",
        "| . . . . | . . . . |",
        "{end_of_grid}",
        "{start_of_grid: label=\"Chorus\"}",
        "| F . . . |",
        "{end_of_grid}",
    )

    @Test
    fun `a drum break between two sections plays its drums and no chord`() = runTest {
        val (kick, bass, pad) = loopOf(*drumsAndBass, *drumBreak)!!.accompaniment.tracks
        assertEquals(setOf(0, 1, 2, 3), kick.barsWithHits())
        assertEquals(setOf(0, 3), bass.barsWithHits())
        assertEquals(setOf(0, 3), pad.barsWithHits())
    }

    @Test
    fun `a drum break under a style with no drums is silent bars`() = runTest {
        val loop = loopOf(*drumBreak)!!
        assertEquals(BackingStyleKind.AUTOMATIC, loop.styleKind)
        assertEquals(4, loop.accompaniment.bars)
        assertEquals(setOf(0, 3), loop.accompaniment.tracks.flatMap { it.hits }.map { it.tick / 1920 }.toSet())
    }

    @Test
    fun `sections and their passes play in the order the text writes them`() = runTest {
        val loop = loopOf(
            "{x_campfire_style: Roots}",
            "{x_campfire_start_of_style: label=\"Roots\"}",
            "{x_campfire_track: bass: R . . .}",
            "{x_campfire_end_of_style}",
            "{start_of_grid: label=\"Verse\"}",
            "|: C . . . | G . . . :|",
            "{end_of_grid}",
            "{start_of_grid: label=\"Chorus\"}",
            "| F . . . |",
            "{end_of_grid}",
        )!!
        val firstOfEachBar = loop.accompaniment.tracks.single().hits.sortedBy { it.tick }.distinctBy { it.tick / 1920 }
        assertEquals(listOf(36, 31, 36, 31, 29), firstOfEachBar.map { it.hit.notes.single() })
    }

    @Test
    fun `a text with no grid plays nothing`() = runTest {
        assertNull(loopOf("{title: Nothing}", "[C]Words"))
    }

    @Test
    fun `a guitar plays the player’s shape for a chord and the capo raises it`() = runTest {
        val g = ChordProChords.parse("G")!!
        val pick = ChordVoicings.all(g, ChordTuning.GUITAR).first { it != ChordVoicings.default(g, ChordTuning.GUITAR) }
        val text = arrayOf("{x_campfire_start_of_style: label=\"Hit\"}", "{x_campfire_track: guitar: x . . .}", "{x_campfire_style: Hit}", "{start_of_grid}", "| G |", "{end_of_grid}")
        val loop = loopOf(*text, storedShapes = mapOf(g.id to ChordVoicings.write(pick)), pitch = BackingPitch(shapeTransposition = 0, capo = 2))!!
        assertEquals(pick.soundingNotes(ChordTuning.GUITAR, capo = 2), loop.accompaniment.tracks.single().hits.first().hit.notes)
    }

    @Test
    fun `an arrangement no longer wanted stops rather than finishing`() = runTest {
        var isFinished = false
        assertFailsWith<CancellationException> {
            coroutineScope {
                cancel()
                loopOf("{x_campfire_start_of_style: label=\"Hit\"}", "{x_campfire_track: guitar: x . . .}", "{x_campfire_style: Hit}", *grid)
                isFinished = true
            }
        }
        assertFalse(isFinished)
    }

    @Test
    fun `a shape picked between two arrangements of the same chart is the one heard`() = runTest {
        val g = ChordProChords.parse("G")!!
        val default = ChordVoicings.default(g, ChordTuning.GUITAR)!!
        val pick = ChordVoicings.all(g, ChordTuning.GUITAR).first { it != default }
        val text = arrayOf("{x_campfire_start_of_style: label=\"Hit\"}", "{x_campfire_track: guitar: x . . .}", "{x_campfire_style: Hit}", "{start_of_grid}", "| G |", "{end_of_grid}")
        fun notesOf(loop: BackingLoop?) = loop!!.accompaniment.tracks.single().hits.first().hit.notes
        assertEquals(default.soundingNotes(ChordTuning.GUITAR, capo = 0), notesOf(loopOf(*text)))
        assertEquals(pick.soundingNotes(ChordTuning.GUITAR, capo = 0), notesOf(loopOf(*text, storedShapes = mapOf(g.id to ChordVoicings.write(pick)))))
        assertEquals(default.soundingNotes(ChordTuning.GUITAR, capo = 0), notesOf(loopOf(*text)))
    }

    @Test
    fun `the mixer sets each track’s level by its kind and a mute silences it`() = runTest {
        val loop = loopOf("{x_campfire_style: rock}", *grid)!!
        val mixer = BackingMixer(channels = mapOf("drums" to BackingChannel(volume = 0.5f), "bass" to BackingChannel(volume = 0.8f, isMuted = true)))
        val levels = loop.mixedBy(mixer).tracks.map { it.level }
        val expected = loop.instruments.map { instrument ->
            when (BackingMixKind.of(instrument!!)) {
                BackingMixKind.DRUMS -> 0.5f
                BackingMixKind.BASS -> 0f
                else -> 0.8f
            }
        }
        assertEquals(expected, levels)
    }

    @Test
    fun `the keys and an organ and the mallets share the keys row of the mixer`() {
        assertEquals(BackingMixKind.KEYS, BackingMixKind.of(BackingInstrument.KEYS))
        assertEquals(BackingMixKind.KEYS, BackingMixKind.of(BackingInstrument.ORGAN))
        assertEquals(BackingMixKind.KEYS, BackingMixKind.of(BackingInstrument.VIBRAPHONE))
        assertEquals(BackingMixKind.KEYS, BackingMixKind.of(BackingInstrument.MARIMBA))
        assertEquals(BackingMixKind.PAD, BackingMixKind.of(BackingInstrument.PAD))
    }

    @Test
    fun `the other plucked strings share the guitar’s row of the mixer`() {
        val plucked = listOf(BackingInstrument.GUITAR, BackingInstrument.UKULELE, BackingInstrument.MANDOLIN, BackingInstrument.BANJO)
        assertEquals(setOf(BackingMixKind.GUITAR), plucked.map { BackingMixKind.of(it) }.toSet())
        assertEquals("guitar", BackingMixKind.GUITAR.id)
    }
}
