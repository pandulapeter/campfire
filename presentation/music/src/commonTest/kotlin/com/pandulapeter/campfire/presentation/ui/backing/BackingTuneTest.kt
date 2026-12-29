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
import com.pandulapeter.campfire.metronome.api.model.Accompaniment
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
        assertNull(loopOf(TUNE_ALONE, tune = AMAZING_GRACE.copy(bars = AMAZING_GRACE.bars.map { it.copy(meter = null) })))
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

    @Test
    fun `a tune changing its meter and tempo is counted in each from its bar on`() = runTest {
        val loop = loopOf(TUNE_ALONE, tune = CHANGING) ?: error("Nothing played")
        assertEquals(
            listOf(Triple(0, TimeSignature(4, 4), 100), Triple(2, TimeSignature(4, 4), 50), Triple(3, TimeSignature(6, 8), 100)),
            loop.accompaniment.spans.map { Triple(it.firstBar, it.timeSignature, it.bpm) },
        )
        assertEquals(mapOf(1 to 2), loop.accompaniment.shortBars)
        // A note on the first beat of each bar: a bar takes the ticks of its meter, a short one's with it.
        val barStarts = listOf(0, 4, 8, 12).map { it * Accompaniment.TICKS_PER_BEAT }
        val hits = loop.accompaniment.tracks[loop.melodyTrack!!].hits
        assertEquals(4, hits.size)
        hits.zip(barStarts).forEach { (hit, start) -> assertTrue(hit.tick - start in 0..Accompaniment.TICKS_PER_BEAT / 4, "${hit.tick} is not $start") }
    }

    @Test
    fun `a tempo the reader picks moves every later one of the tune with it`() = runTest {
        val source = BackingSource(
            text = "{tempo: 100}\n$TUNE_ALONE",
            tempo = 200,
            tunes = mapOf(0 to playableTuneOf(0, listOf(CHANGING))!!),
        )
        assertEquals(listOf(200, 100, 200), backingLoopOf(source, emptyMap(), referencePitch = 440)!!.accompaniment.spans.map { it.bpm })
    }

    @Test
    fun `a tempo past what the metronome plays keeps the later ones where they belong`() = runTest {
        val source = BackingSource(text = "{tempo: 400}\n$TUNE_ALONE", tunes = mapOf(0 to playableTuneOf(0, listOf(CHANGING))!!))
        assertEquals(listOf(300, 200, 300), backingLoopOf(source, emptyMap(), referencePitch = 440)!!.accompaniment.spans.map { it.bpm })
    }

    @Test
    fun `a style goes on through a short bar and a change of tempo and gives way to another meter`() = runTest {
        val styled = "${style("Four", "4/4")}${style("Jig", "6/8")}{x_campfire_style: Four}\n$ABC_BLOCK"
        val loop = loopOf(styled, tune = CHANGING) ?: error("Nothing played")
        assertEquals(listOf("Four", "Four", "Four"), (0..2).map { loop.styleAt(it)?.name })
        assertEquals(BackingStyleKind.AUTOMATIC, loop.styleAt(3)?.kind)
        assertEquals(listOf(0, 1, 2, 0), loop.barsIntoSection)
    }

    private fun style(name: String, time: String) = "{x_campfire_start_of_style: label=\"$name\" time=\"$time\"}\n" +
        "{x_campfire_track: kick: ${List(time.substringBefore('/').toInt()) { "x" }.joinToString(" ")}}\n{x_campfire_end_of_style}\n"

    private companion object {
        const val BEAT = AbcPerformedTune.UNITS_PER_WHOLE_NOTE / 4
        const val ABC_BLOCK = "{start_of_abc}\nX:1\nM:3/4\nK:G\nD|G3|d2|]\n{end_of_abc}"
        const val TUNE_ALONE = "{title: Tune}\n$ABC_BLOCK"

        /** A bar of 4/4, one of 2/4, one of 4/4 at half the tempo, and one of 6/8 at that tempo, a note on the first beat of each. */
        val CHANGING = listOf(AbcMeter(4, 4) to 100f, AbcMeter(2, 4) to 100f, AbcMeter(4, 4) to 50f, AbcMeter(6, 8) to 50f).let { bars ->
            val starts = bars.runningFold(0) { start, (meter, _) -> start + meter.barLength }
            AbcPerformedTune(
                tempo = 100f,
                bars = bars.mapIndexed { index, (meter, tempo) -> AbcHeardBar(starts[index], meter.barLength, meter, tempo) },
                chords = listOf(AbcHeardChord(0, "G", 0, 0)),
                notes = bars.indices.map { AbcHeardNote(starts[it], BEAT, 60 + it, 0, 0) },
            )
        }

        /** A pickup of one beat, a whole bar, and a last bar of two, as abc2svg hears `D | "G"G2 B | "D"d2 |]`. */
        val AMAZING_GRACE = AbcPerformedTune(
            tempo = 90f,
            bars = listOf(0 to BEAT, BEAT to 3 * BEAT, 4 * BEAT to 2 * BEAT).map { (start, length) -> AbcHeardBar(start, length, AbcMeter(3, 4), 90f) },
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
