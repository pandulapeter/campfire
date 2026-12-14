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
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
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
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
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

    /** Each grid of the text the lines of [grids] make, its bars a section. */
    private fun sections(vararg grids: String): List<List<GridPlayedBar>> =
        ChordProGrids.gridsOf(ChordProParser.parse(grids.joinToString("\n") { "{start_of_grid}\n$it\n{end_of_grid}" })).map { it.bars }

    private fun style(vararg tracks: String, time: String = "4/4") =
        ChordProBacking.stylesIn((listOf("{x_campfire_start_of_style: label=\"Test\" time=\"$time\"}") + tracks.map { "{x_campfire_track: $it}" }).joinToString("\n")).single()

    private fun arrange(
        bars: List<GridPlayedBar>,
        vararg tracks: String,
        time: String = "4/4",
        capo: Int = 0,
        bpm: Int = 120,
        voicingOf: (String) -> ChordVoicing? = { null },
    ) = arrangeSections(listOf(bars), *tracks, time = time, capo = capo, bpm = bpm, voicingOf = voicingOf)

    private fun arrangeSections(
        sections: List<List<GridPlayedBar>>,
        vararg tracks: String,
        time: String = "4/4",
        capo: Int = 0,
        bpm: Int = 120,
        voicingOf: (String) -> ChordVoicing? = { null },
    ) = arrangeBacking(
        sections = sections,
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

    /** The notes `R 2 3 4 5 6 7 8` play on [chord], a bass's, from E1 (C is 36). */
    private fun degrees(chord: String) = arrange(bars("| $chord |"), "bass: R 2 3 4 5 6 7 8").hits.map { it.hit.notes.single() }

    @Test
    fun `every degree plays its note on a major chord`() = assertEquals(listOf(36, 38, 40, 41, 43, 45, 48, 48), degrees("C"))

    @Test
    fun `every degree plays its note on a minor chord with the minor sixth`() = assertEquals(listOf(33, 35, 36, 38, 40, 41, 45, 45), degrees("Am"))

    @Test
    fun `every degree plays its note on a seventh chord`() = assertEquals(listOf(31, 33, 35, 36, 38, 40, 41, 43), degrees("G7"))

    @Test
    fun `a diminished chord’s second and sixth are the minor ones`() {
        assertEquals(36, degrees("Bdim")[1])
        assertEquals(43, degrees("Bdim")[5])
    }

    @Test
    fun `a chord’s own second fourth and sixth win`() {
        assertEquals(38, degrees("C9")[1])
        assertEquals(41, degrees("Csus4")[3])
        assertEquals(36, degrees("Csus4")[2])
        assertEquals(47, degrees("Dm6")[5])
        assertEquals(42, degrees("Cmaj7#11")[3])
        assertEquals(44, degrees("Cm(b6)")[5])
    }

    @Test
    fun `a slash chord counts its second from its own root`() {
        assertEquals(28, degrees("C/E")[0])
        assertEquals(38, degrees("C/E")[1])
    }

    @Test
    fun `a fourth held over the bar line strikes the next chord’s fourth`() =
        assertEquals(listOf(listOf(53), listOf(46)), arrange(bars("| C | F |"), "guitar: 4 - - - | - . . .").hits.placed(0, 1920))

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

    /**
     * The pattern bar each loop bar of [sections] plays under a kick pattern of [patternBars] bars whose bar *i* hits on
     * its step *i* alone, read off where each loop bar's one hit falls.
     */
    private fun patternBarsOf(sections: List<List<GridPlayedBar>>, patternBars: Int): List<Int> {
        val pattern = (0 until patternBars).joinToString(" | ") { bar -> (0 until 8).joinToString(" ") { if (it == bar) "x" else "." } }
        val accompaniment = arrangeSections(sections, "kick: $pattern")
        val hits = accompaniment.hits
        assertEquals(accompaniment.bars, hits.size)
        hits.forEachIndexed { loopBar, hit -> assertEquals(loopBar, hit.tick / 1920) }
        return hits.map { it.tick % 1920 / 240 }
    }

    @Test
    fun `a pattern shorter than a section comes round within it`() =
        assertEquals(listOf(0, 1, 0), patternBarsOf(sections("| C | F | G |"), patternBars = 2))

    @Test
    fun `a pattern longer than a section plays its first bars and all of them once the section’s passes reach`() {
        assertEquals(listOf(0, 1, 2, 3), patternBarsOf(sections("| C | F | G | C |"), patternBars = 8))
        assertEquals((0..7).toList(), patternBarsOf(sections("|: C | F | G | C :|"), patternBars = 8))
    }

    @Test
    fun `a pattern restarts where each section starts and the loop is the chart’s length`() {
        assertEquals(listOf(0, 1, 2, 0, 1, 2, 3, 0, 1), patternBarsOf(sections("| C | F | G |", "| C | F | G | C | F | G |"), patternBars = 4))
        assertEquals(listOf(0, 1, 0, 1, 2), patternBarsOf(sections("| C | G |", "| F | G | C |"), patternBars = 8))
    }

    @Test
    fun `a pattern runs on through a section’s repeat passes`() =
        assertEquals(listOf(0, 1, 2, 3, 0), patternBarsOf(sections("|: C | G :|", "| F |"), patternBars = 4))

    @Test
    fun `a section longer than its pattern starts the pattern again inside it`() =
        assertEquals(List(12) { it % 8 }, patternBarsOf(sections(List(12) { "C" }.joinToString(" | ", prefix = "| ", postfix = " |")), patternBars = 8))

    @Test
    fun `a chart longer than a loop holds plays its first bars`() {
        val bar = bars("| C |").single()
        val sections = listOf(List(2_500) { bar }, List(2_500) { bar })
        assertEquals(4_096, arrangeSections(sections, "bass: R . . .").bars)
        assertEquals(4_096, barsIntoSectionOf(sections, 4_096).size)
    }

    @Test
    fun `a bass moves to a new section’s chord and a pad holds its chord over a section boundary`() {
        assertEquals(listOf(31, 36), arrangeSections(sections("| G |", "| C |"), "bass: 5 . . .").singleNotes)
        arrangeSections(sections("| G |", "| G | C |"), "pad: ~").hits.placed(0, 3840)
    }

    @Test
    fun `voice leading moves each voice of a progression to the nearest inversion`() {
        val voicings = arrange(bars("| C | F | G | C |"), "pad: ~").hits.placed(0, 1920, 3840, 5760)
        assertEquals(listOf(60, 64, 67), voicings.first())
        listOf("F", "G", "C").zip(voicings.drop(1)).forEach { (name, notes) ->
            assertEquals(ChordProChords.parse(name)!!.pitchClasses, notes.map { it % 12 }.toSet())
        }
        voicings.zipWithNext().forEach { (before, after) ->
            before.zip(after).forEach { (a, b) -> assertTrue(abs(a - b) <= 3, "$before to $after") }
        }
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
    fun `keys and an organ play the pad’s chords on their own voices and only the organ holds one over the bar line`() {
        val bars = bars("| G | G | C |")
        val organ = arrange(bars, "organ: ~").hits
        assertEquals(arrange(bars, "pad: ~").hits.map { it.hit.notes }, organ.placed(0, 3840))
        assertEquals(setOf(InstrumentVoice.ORGAN), organ.map { it.hit.voice }.toSet())
        val keys = arrange(bars, "keys: ~").hits
        keys.placed(0, 1920, 3840)
        assertEquals(setOf(InstrumentVoice.ELECTRIC_PIANO), keys.map { it.hit.voice }.toSet())
        assertEquals(listOf(48, 52, 55, 60), arrange(bars("| C |"), "keys: R 3 5 8").singleNotes)
        assertEquals(listOf(48, 52, 55, 60), arrange(bars("| C |"), "organ: R 3 5 8").singleNotes)
    }

    @Test
    fun `the other plucked strings strum close chords from their own lowest strings and never a guitar’s shape`() {
        val shape = ChordVoicings.default(ChordProChords.parse("C")!!, ChordTuning.GUITAR)!!
        mapOf("ukulele" to 60, "mandolin" to 55, "banjo" to 50).forEach { (instrument, lowest) ->
            val hits = arrange(bars("| C . C . |", "|S d u d u |"), "$instrument: strum", voicingOf = { shape }).hits
            val notes = hits.placed(0, 480, 960, 1440)
            assertEquals(notes[0], notes[1].reversed())
            assertEquals(setOf(0, 4, 7), notes[0].map { it % 12 }.toSet())
            assertTrue(notes[0].min() >= lowest && notes[0].size == 3, "$instrument: ${notes[0]}")
        }
        assertEquals(listOf(62, 62, 50), listOf("ukulele", "mandolin", "banjo").map { arrange(bars("| D |"), "$it: R").singleNotes.single() })
    }

    @Test
    fun `an arpeggio rolls its strings one by one - a staccato stroke is cut short - and an accent is louder`() {
        val hits = arrange(bars("| C . . . |", "|S da ua ds d+ |"), "ukulele: strum").hits
        val (down, up, rest) = Triple(hits.take(3), hits.drop(3).take(3), hits.drop(6))
        listOf(down to 0, up to 480).forEach { (strings, beat) ->
            assertTrue(strings.all { it.hit.notes.size == 1 } && strings.first().tick - beat in 0..HUMANIZING_TICKS, "${strings.map { it.tick }}")
            assertTrue(strings.zipWithNext().all { (first, next) -> next.tick - first.tick in 40..80 }, "${strings.map { it.tick }}")
        }
        assertEquals(down.map { it.hit.notes.single() }, up.map { it.hit.notes.single() }.reversed())
        val (staccato, accent) = rest
        assertTrue(staccato.hit.durationMillis <= 120, "${staccato.hit.durationMillis}")
        assertTrue(accent.hit.durationMillis > 400 && accent.hit.level > staccato.hit.level * 1.1f, "${accent.hit.level} ${staccato.hit.level}")
    }

    @Test
    fun `a mandolin strikes every note on a unison pair and the other strings strike one string a note`() {
        val mandolin = arrange(bars("| G |"), "mandolin: x R").hits
        assertTrue(mandolin.all { it.hit.partners == it.hit.notes })
        assertEquals(setOf(InstrumentVoice.MANDOLIN), mandolin.map { it.hit.voice }.toSet())
        assertTrue(arrange(bars("| G |"), "ukulele: x R").hits.all { it.hit.partners.isEmpty() && it.hit.voice == InstrumentVoice.UKULELE })
        assertTrue(arrange(bars("| G |"), "banjo: x").hits.all { it.hit.partners.isEmpty() && it.hit.voice == InstrumentVoice.BANJO })
    }

    @Test
    fun `a vibraphone and a marimba strike the pad’s chords on their own voices and strike a held chord every bar`() {
        val bars = bars("| G | G | C |")
        val pad = arrange(bars, "pad: ~").hits.map { it.hit.notes }
        mapOf("vibraphone" to InstrumentVoice.VIBRAPHONE, "marimba" to InstrumentVoice.MARIMBA).forEach { (instrument, voice) ->
            val hits = arrange(bars, "$instrument: ~").hits
            assertEquals(listOf(pad[0], pad[0], pad[1]), hits.placed(0, 1920, 3840))
            assertEquals(setOf(voice), hits.map { it.hit.voice }.toSet())
        }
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
    fun `every drum strikes a key of its own on the drums whatever chord sounds`() {
        val drums = BackingInstrument.entries.filter { it.isDrum }
        val keys = drums.map { drum ->
            val hits = arrange(bars("| C | Am |"), "${drum.id}: x").hits
            assertTrue(hits.all { it.hit.voice == InstrumentVoice.DRUMS }, drum.id)
            hits.map { it.hit.notes }.distinct().single().single()
        }
        assertEquals(drums.size, keys.distinct().size)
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
        assertNull(arrangeBacking(listOf(bars("| C |")), waltz, BackingSetting(timeSignature = common, bpm = 120), guitarVoicingOf = { null }))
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
