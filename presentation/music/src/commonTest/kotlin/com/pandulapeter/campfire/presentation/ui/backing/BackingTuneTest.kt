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

import com.pandulapeter.campfire.abc.api.AbcHeardBar
import com.pandulapeter.campfire.abc.api.AbcHeardChord
import com.pandulapeter.campfire.abc.api.AbcHeardNote
import com.pandulapeter.campfire.abc.api.AbcMeter
import com.pandulapeter.campfire.abc.api.AbcPerformedTune
import com.pandulapeter.campfire.data.model.preferences.BackingChannel
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackingTuneTest {

    private suspend fun loopOf(text: String, tune: AbcPerformedTune = AMAZING_GRACE, pitch: BackingPitch = BackingPitch(0, 0)) = backingLoopOf(
        BackingSource(text = text, pitch = pitch, tunes = listOfNotNull(playableTuneOf(0, listOf(tune))).associateBy { it.environment }),
        emptyMap(),
        referencePitch = 440,
    )

    @Test
    fun `a tune plays its melody on a track of its own and its chords on the band`() = runTest {
        val loop = loopOf(TUNE_ALONE) ?: error("Nothing played")
        val melody = loop.accompaniment.tracks[loop.melodyTrack!!].hits
        assertEquals(listOf(62, 67, 71, 74), melody.map { it.hit.notes.single() })
        assertEquals(3, loop.accompaniment.bars)
        assertEquals(mapOf(0 to 1, 2 to 2), loop.accompaniment.shortBars)
        assertEquals(setOf(0), loop.accompaniment.pickupBars)
        assertEquals(TimeSignature(3, 4), loop.accompaniment.spans.single().timeSignature)
        assertEquals(90, loop.accompaniment.spans.single().bpm)
        assertTrue(loop.spans.single().isTune)
    }

    @Test
    fun `the melody is mixed on its own row`() = runTest {
        val loop = loopOf(TUNE_ALONE) ?: error("Nothing played")
        val mixed = loop.mixedBy(BackingMixer())
        assertEquals(1f, mixed.tracks[loop.melodyTrack!!].level)
        val muted = BackingMixer(channels = mapOf(BackingMixKind.MELODY.id to BackingChannel(isMuted = true)))
        assertEquals(0f, loop.mixedBy(muted).tracks[loop.melodyTrack].level)
        assertEquals("melody", BackingMixKind.MELODY.id)
    }

    @Test
    fun `a tune between two grids is a span of its own meter`() = runTest {
        val text = "{time: 4/4}\n{start_of_grid}\n| C . . . |\n{end_of_grid}\n\n$ABC_BLOCK\n\n{start_of_grid}\n| G . . . |\n{end_of_grid}"
        val loop = loopOf(text) ?: error("Nothing played")
        assertEquals(listOf(TimeSignature(4, 4), TimeSignature(3, 4), TimeSignature(4, 4)), loop.accompaniment.spans.map { it.timeSignature })
        assertEquals(listOf(false, true, false), loop.spans.map { it.isTune })
    }

    @Test
    fun `the melody is played on the instrument its tune names and under lyrics sung over it`() = runTest {
        suspend fun voicesOf(text: String) = loopOf(text)!!.let { loop -> loop.accompaniment.tracks[loop.melodyTrack!!].hits.map { it.hit.voice } }
        val named = TUNE_ALONE.replace("{start_of_abc}\n", "{start_of_abc: Intro}\n{x_campfire_tune: instrument=\"mandolin\"}\n")
        assertEquals(List(4) { InstrumentVoice.VIBRAPHONE }, voicesOf(TUNE_ALONE))
        assertEquals(List(4) { InstrumentVoice.MANDOLIN }, voicesOf(named))
        assertEquals(List(8) { InstrumentVoice.MANDOLIN }, voicesOf("$named\n\n{start_of_verse}\n{x_campfire_over: Intro}\n[G]Sung [D]over\n{end_of_verse}"))
    }

    @Test
    fun `a chordless tune alone still plays`() = runTest {
        val chordless = AMAZING_GRACE.copy(chords = emptyList())
        val loop = loopOf(TUNE_ALONE, tune = chordless) ?: error("Nothing played")
        assertEquals(4, loop.accompaniment.tracks[loop.melodyTrack!!].hits.size)
    }

    @Test
    fun `the melody sounds where the band does for a capo`() = runTest {
        val loop = loopOf(TUNE_ALONE, pitch = BackingPitch(shapeTransposition = -2, capo = 2)) ?: error("Nothing played")
        assertEquals(62, loop.accompaniment.tracks[loop.melodyTrack!!].hits.first().hit.notes.single())
        val moved = loopOf(TUNE_ALONE, pitch = BackingPitch(shapeTransposition = 0, capo = 2)) ?: error("Nothing played")
        assertEquals(64, moved.accompaniment.tracks[moved.melodyTrack!!].hits.first().hit.notes.single())
    }

    @Test
    fun `a song with no tune heard plays no melody`() = runTest {
        assertNull(loopOf(TUNE_ALONE, tune = AMAZING_GRACE.copy(meter = null)))
    }

    @Test
    fun `a tune plays its own style where it fits its meter`() = runTest {
        val styled = "${style("Waltz", "3/4")}${style("Four", "4/4")}{x_campfire_style: Four}\n" +
            ABC_BLOCK.replace("{start_of_abc}\n", "{start_of_abc}\n{x_campfire_style: Waltz}\n")
        val loop = loopOf(styled) ?: error("Nothing played")
        assertEquals(listOf("Waltz"), loop.styles.map { it.name })
    }

    @Test
    fun `a tune whose own style is of another meter plays the song’s`() = runTest {
        val styled = "${style("Waltz", "3/4")}${style("Four", "4/4")}{x_campfire_style: Waltz}\n" +
            ABC_BLOCK.replace("{start_of_abc}\n", "{start_of_abc}\n{x_campfire_style: Four}\n")
        val loop = loopOf(styled) ?: error("Nothing played")
        assertEquals(listOf("Waltz"), loop.styles.map { it.name })
    }

    private fun style(name: String, time: String) = "{x_campfire_start_of_style: label=\"$name\" time=\"$time\"}\n" +
        "{x_campfire_track: kick: ${List(time.substringBefore('/').toInt()) { "x" }.joinToString(" ")}}\n{x_campfire_end_of_style}\n"

    private companion object {
        const val BEAT = AbcPerformedTune.UNITS_PER_WHOLE_NOTE / 4
        const val ABC_BLOCK = "{start_of_abc}\nX:1\nM:3/4\nK:G\nD|G3|d2|]\n{end_of_abc}"
        const val TUNE_ALONE = "{title: Tune}\n$ABC_BLOCK"

        /** A pickup of one beat, a whole bar, and a last bar of two, as abc2svg hears `D | "G"G2 B | "D"d2 |]`. */
        val AMAZING_GRACE = AbcPerformedTune(
            meter = AbcMeter(3, 4),
            tempo = 90f,
            bars = listOf(AbcHeardBar(0, BEAT), AbcHeardBar(BEAT, 3 * BEAT), AbcHeardBar(4 * BEAT, 2 * BEAT)),
            chords = listOf(AbcHeardChord(BEAT, "G", 0, 0), AbcHeardChord(4 * BEAT, "D", 0, 0)),
            notes = listOf(
                AbcHeardNote(0, BEAT, 62, 0, 0),
                AbcHeardNote(BEAT, 2 * BEAT, 67, 0, 0),
                AbcHeardNote(3 * BEAT, BEAT, 71, 0, 0),
                AbcHeardNote(4 * BEAT, 2 * BEAT, 74, 0, 0),
            ),
        )
    }
}
