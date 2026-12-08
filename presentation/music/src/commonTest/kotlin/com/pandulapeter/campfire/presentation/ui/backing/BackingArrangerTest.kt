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
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.grid.ChordProGrids
import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordVoicing
import com.pandulapeter.campfire.chordpro.voicings.ChordVoicings
import com.pandulapeter.campfire.chordpro.voicings.soundingNotes
import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentHit
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackingArrangerTest {

    private fun bars(vararg lines: String, transposition: Int = 0): List<GridPlayedBar> {
        val song = ChordProParser.parse((listOf("{start_of_grid}") + lines + "{end_of_grid}").joinToString("\n"))
        return ChordProGrids.gridsOf(ChordProTransposer.transpose(song, transposition)).single().bars
    }

    private fun style(vararg tracks: String, time: String = "4/4") =
        ChordProBacking.stylesIn((listOf("{x_campfire_style: name=\"Test\" time=\"$time\"}") + tracks.map { "{x_campfire_track: $it}" }).joinToString("\n")).single()

    private fun arrange(
        bars: List<GridPlayedBar>,
        vararg tracks: String,
        time: String = "4/4",
        capo: Int = 0,
        bpm: Int = 120,
        voicingOf: (String) -> ChordVoicing? = { null },
    ) = arrangeBacking(
        bars = bars,
        style = style(*tracks, time = time),
        setting = BackingSetting(timeSignature = TimeSignature.parse(time)!!, bpm = bpm, capo = capo),
        guitarVoicingOf = voicingOf,
    )!!

    private val Accompaniment.hits get() = tracks.single().hits

    /** Each hit's notes and the tick it is written on: humanizing moves a hit by a few ticks, never past the next ten. */
    private fun List<AccompanimentHit>.placed(vararg ticks: Int): List<List<Int>> {
        assertEquals(ticks.size, size, "hits: ${map { it.tick }}")
        zip(ticks.toList()).forEach { (hit, tick) -> assertTrue(hit.tick - tick in 0..HUMANIZING_TICKS, "${hit.tick} is not $tick") }
        return map { it.hit.notes }
    }

    private val Accompaniment.singleNotes get() = hits.map { it.hit.notes.single() }

    private fun roles(chord: String) = arrange(bars("| $chord |"), "bass: R 3 5 7 8").hits.map { it.hit.notes.single() }

    @Test
    fun `each role plays its note on a major chord`() = assertEquals(listOf(36, 40, 43, 48, 48), roles("C"))

    @Test
    fun `each role plays its note on a minor chord`() = assertEquals(listOf(33, 36, 40, 45, 45), roles("Am"))

    @Test
    fun `each role plays its note on a seventh chord`() = assertEquals(listOf(31, 35, 38, 41, 43), roles("G7"))

    @Test
    fun `a slash chord’s root is its bass and its other roles and octave are the chord’s own`() =
        assertEquals(listOf(28, 40, 43, 48, 48), roles("C/E"))

    @Test
    fun `a slash chord’s octave is its own root over the bass`() = assertEquals(
        listOf(40, 55, 60, 52, 60, 55),
        arrange(bars("| C/E |"), "guitar: R 5 8 3 8 5", time = "6/8").hits.map { it.hit.notes.single() },
    )

    @Test
    fun `a missing seventh over a bass outside the chord is that bass`() {
        assertEquals(41, roles("G/F")[3])
        assertEquals(48, roles("C/E")[3])
    }

    @Test
    fun `a role the chord lacks plays the root and a missing seventh the octave`() {
        assertEquals(listOf(36, 36, 43, 48, 48), roles("C5"))
        assertEquals(listOf(36, 36, 43, 48, 48), roles("Csus4"))
    }

    @Test
    fun `a bass’s first note after a change inside a bar is the new chord’s root`() {
        assertEquals(listOf(38, 31), arrange(bars("| D~G |"), "bass: R . 5 .").singleNotes)
        assertEquals(listOf(36, 31), arrange(bars("| C G |"), "bass: R . 5 .").singleNotes)
    }

    @Test
    fun `a bass’s first note on a new chord at the bar line is its root`() {
        assertEquals(listOf(31, 36, 38, 31), arrange(bars("| G | C | D | G |"), "bass: R . . | 5 . .", time = "3/4").singleNotes)
        assertEquals(listOf(31, 38), arrange(bars("| G | G |"), "bass: R . . | 5 . .", time = "3/4").singleNotes)
    }

    @Test
    fun `a bass’s later notes after a change keep their roles`() =
        assertEquals(listOf(36, 43, 31, 38), arrange(bars("| C G |"), "bass: R 5 5 5").singleNotes)

    @Test
    fun `a guitar’s roles are not moved by a change`() =
        assertEquals(listOf(48, 55, 60, 47, 55, 50), arrange(bars("| C G |"), "guitar: R 5 8 3 8 5", time = "6/8").singleNotes)

    @Test
    fun `the whole chord is the guitar’s shape above the capo and a close voicing without one`() {
        val shape = ChordVoicings.default(ChordProChords.parse("G")!!, ChordTuning.GUITAR)!!
        val shaped = arrange(bars("| G |"), "guitar: x", capo = 2, voicingOf = { if (it == "G") shape else null })
        assertEquals(listOf(shape.soundingNotes(ChordTuning.GUITAR, capo = 2)), shaped.hits.placed(0))
        assertEquals(listOf(listOf(57, 61, 64)), arrange(bars("| G |"), "guitar: x", capo = 2).hits.placed(0))
    }

    @Test
    fun `a pattern longer than the grid plays all its bars before the loop repeats`() {
        val accompaniment = arrange(bars("| C |"), "bass: R . . . | 5 . . .")
        assertEquals(2, accompaniment.bars)
        assertEquals(listOf(listOf(36), listOf(43)), accompaniment.hits.placed(0, 1920))
    }

    @Test
    fun `a chart longer than a loop holds plays its first bars`() {
        val bar = bars("| C |").single()
        val accompaniment = arrange(List(5_000) { bar }, "bass: R . . .")
        assertEquals(4_096, accompaniment.bars)
    }

    @Test
    fun `voice leading moves each voice of a progression to the nearest inversion`() {
        val voicings = arrange(bars("| C | F | G | C |"), "pad: ~").hits.placed(0, 1920, 3840, 5760)
        assertEquals(listOf(60, 64, 67), voicings.first())
        listOf("F", "G", "C").zip(voicings.drop(1)) { name, notes ->
            assertEquals(ChordProChords.parse(name)!!.pitchClasses, notes.map { it % 12 }.toSet())
        }
        voicings.zipWithNext { before, after -> before.zip(after) { a, b -> assertTrue(abs(a - b) <= 3, "$before to $after") } }
    }

    @Test
    fun `two chords in a bar each sound for their half`() {
        val hits = arrange(bars("| C G |"), "pad: ~").hits
        assertEquals(listOf(listOf(60, 64, 67), listOf(59, 62, 67)), hits.placed(0, 960))
        assertTrue(hits.first().hit.durationMillis <= 1000)
    }

    @Test
    fun `a held chord goes on over the bar line into the same chord held`() {
        val hits = arrange(bars("| G | G | C |"), "pad: ~").hits
        hits.placed(0, 3840)
        assertTrue(hits.first().hit.durationMillis in 3900..4000, "${hits.first().hit.durationMillis}")
    }

    @Test
    fun `a held chord goes on over one bar line only`() {
        arrange(bars("| G | G | G | C |"), "pad: ~").hits.placed(0, 3840, 5760)
    }

    @Test
    fun `a held chord is struck again past the longest held sound`() {
        val hits = arrange(bars("| G | G | C |"), "pad: ~", bpm = 20).hits
        hits.placed(0, 1920, 3840)
        val atForty = arrange(bars("| G | G | G | C |"), "pad: ~", bpm = 40).hits
        atForty.placed(0, 3840, 5760)
        assertTrue(atForty.first().hit.durationMillis in 11_900..12_000, "${atForty.first().hit.durationMillis}")
    }

    @Test
    fun `a held chord never goes on over the loop’s end`() {
        arrange(bars("| G |"), "pad: ~").hits.placed(0)
    }

    @Test
    fun `a guitar’s held chord is struck again on every bar`() {
        arrange(bars("| G | G |"), "guitar: ~").hits.placed(0, 1920)
    }

    @Test
    fun `four chords in a bar each sound for their quarter`() {
        val roots = arrange(bars("| C F G Am |"), "bass: ~").hits.placed(0, 480, 960, 1440)
        assertEquals(listOf(listOf(36), listOf(29), listOf(31), listOf(33)), roots)
    }

    @Test
    fun `a change on a half beat between steps reaches held tracks on the change and struck ones from the next step`() {
        val bars = bars("| C . . . . G . . |")
        assertEquals(listOf(listOf(36), listOf(31)), arrange(bars, "bass: R - - -").hits.placed(0, 1200))
        assertEquals(2, arrange(bars, "pad: ~ . . .").hits.placed(0, 1200).size)
        val strums = arrange(bars, "guitar: x x x x").hits.placed(0, 480, 960, 1440)
        assertEquals(listOf("C", "C", "C", "G"), strums.map { notes -> if (notes.any { it % 12 == 11 }) "G" else "C" })
    }

    @Test
    fun `a capo raises the pitch unless capo keeps the key`() {
        fun root(capoKeepsKey: Boolean): Int {
            val playback = SongPlayback(
                transposition = 0,
                capo = EffectiveCapo(fret = 2, songFret = 0),
                tempo = EffectiveTempo(bpm = 120, source = EffectiveTempo.Source.DEFAULT, songBpm = 120),
                capoKeepsKey = capoKeepsKey,
            )
            val pitch = backingPitchOf(playback)
            return arrange(bars("| G |", transposition = pitch.shapeTransposition), "bass: R", capo = pitch.capo).hits.single().hit.notes.single()
        }
        assertEquals(33, root(capoKeepsKey = false))
        assertEquals(31, root(capoKeepsKey = true))
    }

    @Test
    fun `the same input gives the same hits`() {
        val bars = bars("| C G | Am F |", "|S d u d u d u d u |")
        val tracks = arrayOf("kick: x . x .", "hat: x x x x x x x x", "bass: R . 5 .", "rhythm guitar: strum", "pad: ~")
        assertEquals(arrange(bars, *tracks), arrange(bars, *tracks))
    }

    @Test
    fun `a two cell bar in four four changes on beat three`() {
        assertEquals(listOf(listOf(36), listOf(31)), arrange(bars("| C G |"), "bass: ~").hits.placed(0, 960))
    }

    @Test
    fun `a two cell bar in six eight changes on its second dotted quarter`() {
        assertEquals(listOf(listOf(36), listOf(31)), arrange(bars("| C G |"), "bass: ~", time = "6/8").hits.placed(0, 1440))
    }

    @Test
    fun `strum follows the grid’s strum row`() {
        val hits = arrange(bars("| C . G . |", "|S d u d x |"), "guitar: strum").hits
        val notes = hits.placed(0, 480, 960, 1440)
        assertEquals(notes[0], notes[1].reversed())
        assertTrue(hits[3].hit.durationMillis < hits[2].hit.durationMillis)
        assertTrue(hits[1].hit.level < hits[0].hit.level)
    }

    @Test
    fun `strum without a strum row is a plain strum down on every beat`() {
        val notes = arrange(bars("| C | G |"), "guitar: strum").hits.placed(0, 480, 960, 1440, 1920, 2400, 2880, 3360)
        assertEquals(List(4) { setOf(0, 4, 7) } + List(4) { setOf(7, 11, 2) }, notes.map { chord -> chord.map { it % 12 }.toSet() })
    }

    @Test
    fun `a style of another meter is not arranged and the automatic style of the grid’s meter plays`() {
        val waltz = style("bass: R . .", time = "3/4")
        val common = TimeSignature.COMMON_TIME
        assertNull(arrangeBacking(bars("| C |"), waltz, BackingSetting(timeSignature = common, bpm = 120), guitarVoicingOf = { null }))
        val played = playedStyleOf(waltz, common)
        assertEquals(4 to 4, played.beats to played.unit)
        assertEquals(BackingPattern.Strum, played.tracks.single().pattern)
        assertEquals(waltz, playedStyleOf(waltz, TimeSignature(3, 4)))
        listOf(TimeSignature(3, 4), TimeSignature(6, 8)).forEach { meter ->
            val automatic = playedStyleOf(null, meter)
            assertEquals(meter.beats, (automatic.tracks.first().pattern as BackingPattern.Steps).bars.single().size)
            assertTrue(automatic.fits(meter))
        }
    }

    @Test
    fun `an instrument Campfire does not know is a muted track`() {
        val accompaniment = arrange(bars("| C |"), "theremin: x x x x")
        assertEquals(0f, accompaniment.tracks.single().level)
        assertTrue(accompaniment.hits.isEmpty())
    }

    @Test
    fun `an unknown step is heard as a rest`() {
        val bars = bars("| C | G |")
        assertEquals(arrange(bars, "pad: ~ . x ."), arrange(bars, "pad: ~ ? x ."))
        assertEquals(arrange(bars, "bass: R . - ."), arrange(bars, "bass: R ? - ."))
    }

    @Test
    fun `no hit is placed before its beat`() {
        val bars = bars("| C G | Am . F . | D7/F# |", "|S d u d u d u d u | d . d u |")
        listOf(40, 120, 240).forEach { bpm ->
            val accompaniment = arrange(bars, "hat: x x x x x x x x x x x x x x x x", "bass: R - 5 3", "guitar: strum", "pad: ~", bpm = bpm)
            val hats = accompaniment.tracks.first().hits
            assertEquals(48, hats.size)
            hats.forEachIndexed { index, hit -> assertTrue(hit.tick - index * 120 in 0 until 30, "hat $index at ${hit.tick}") }
            accompaniment.tracks.flatMap { it.hits }.forEach { hit -> assertTrue(hit.tick in 0 until 3 * 1920) }
            assertNotEquals(0, hats.count { it.tick % 120 != 0 }, "humanizing moves hits")
        }
    }

    private companion object {
        /** 10 ms at 120 bpm, the most a melodic hit is moved. */
        const val HUMANIZING_TICKS = 10
    }
}
