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
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProGrids
import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentHit
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A bar opening on a hold (`-`) holding on the sound before it, as the arranger places it in the loop's ticks. */
class BackingTiedBarsTest {

    private val beat = Accompaniment.TICKS_PER_BEAT
    private val bar = 4 * beat

    /** Each grid of [grids] a section, its bars as the loop hears them. */
    private fun sections(vararg grids: String): List<List<GridPlayedBar>> =
        ChordProGrids.gridsOf(ChordProParser.parse(grids.joinToString("\n") { "{start_of_grid}\n$it\n{end_of_grid}" })).map { it.bars }

    /** A style of [tracks], each a track's value, or a fill's after `fill `. */
    private fun style(vararg tracks: String, swing: String = "") = ChordProBacking.stylesIn(
        (
            listOf("{x_campfire_start_of_style: label=\"Test\" time=\"4/4\"$swing}") +
                tracks.map { if (it.startsWith("fill ")) "{x_campfire_fill: ${it.removePrefix("fill ")}}" else "{x_campfire_track: $it}" } +
                "{x_campfire_end_of_style}"
            ).joinToString("\n"),
    ).single()

    private fun arrange(sections: List<List<GridPlayedBar>>, vararg tracks: String, swing: String = "", timings: List<Int> = emptyList()) = arrangeBacking(
        sections = sections,
        style = style(*tracks, swing = swing),
        setting = BackingSetting(
            timeSignature = TimeSignature.COMMON_TIME,
            bpm = 120,
            barTimings = timings.zip(sections).flatMap { (bpm, bars) -> bars.map { BackingBarTiming(TimeSignature.COMMON_TIME, bpm) } },
        ),
        guitarVoicingOf = { null },
    )!!

    private fun hitsOf(sections: List<List<GridPlayedBar>>, track: String, swing: String = "") = arrange(sections, track, swing = swing).tracks.single().hits

    /** Each hit placed at its tick, humanizing taken off: a hit is moved at most a few ticks later. */
    private fun List<AccompanimentHit>.placedNear(vararg ticks: Int) {
        assertEquals(ticks.size, size, "hits: ${map { it.tick }}")
        zip(ticks.toList()).forEach { (hit, tick) -> assertTrue(hit.tick - tick in 0..HUMANIZING_TICKS, "${hit.tick} is not $tick") }
    }

    /** The hit at [tick] lasts about [millis]: humanizing starts it a few ticks late, which it takes off its end. */
    private fun List<AccompanimentHit>.lastsAt(tick: Int, millis: Int) {
        val hit = single { it.tick - tick in 0..HUMANIZING_TICKS }
        assertTrue(abs(hit.hit.durationMillis - millis) <= DURATION_TOLERANCE, "the hit at $tick lasts ${hit.hit.durationMillis}, not $millis")
    }

    private val owners = "guitar: x - x - x ~ x x | - - x - x ~ x -"

    @Test
    fun `a bar opening on holds holds on the sound before it over the same chord`() {
        val hits = hitsOf(sections("| C | C |"), owners)
        hits.placedNear(0, 480, 960, 1200, 1440, 1680, 2400, 2880, 3120, 3360)
        hits.lastsAt(1680, 750)
    }

    @Test
    fun `a bar opening on holds over another chord strikes it on the bar line`() {
        val hits = hitsOf(sections("| C | G |"), owners)
        hits.placedNear(0, 480, 960, 1200, 1440, 1680, 1920, 2400, 2880, 3120, 3360)
        hits.lastsAt(1680, 250)
        hits.lastsAt(1920, 500)
    }

    @Test
    fun `a bass tied over a change takes the new root once and keeps its roles over the same chord`() {
        val bass = "bass: R . . . . . . 5 | - - . . 5 . . ."
        val changed = hitsOf(sections("| C | G |"), bass)
        changed.placedNear(0, 1680, 1920, 2880)
        assertEquals(listOf(36, 43, 31, 38), changed.map { it.hit.notes.single() })
        changed.lastsAt(1920, 500)
        val same = hitsOf(sections("| C | C |"), bass)
        same.placedNear(0, 1680, 2880)
        assertEquals(listOf(36, 43, 43), same.map { it.hit.notes.single() })
        same.lastsAt(1680, 750)
    }

    @Test
    fun `the loop’s first bar holds on the sound its last bar ends on`() {
        val hits = hitsOf(sections("| C | C | C | C |"), "guitar: - - x x x x x x")
        hits.placedNear(*IntArray(24) { it / 6 * bar + (it % 6 + 2) * beat / 2 })
        (0 until 4).forEach { hits.lastsAt(it * bar + 7 * beat / 2, 750) }
        val changed = hitsOf(sections("| C | C | C | G |"), "guitar: - - x x x x x x")
        changed.lastsAt(0, 500)
        changed.lastsAt(3 * bar, 500)
    }

    @Test
    fun `whole bars of holds carry a sound on and a pad over one bar line only`() {
        val holds = "x - - - - - - - | - - - - - - - - | - - - - - - - -"
        val guitar = hitsOf(sections("| C | C | C |"), "guitar: $holds")
        guitar.placedNear(0)
        guitar.lastsAt(0, 6000)
        val pad = hitsOf(sections("| C | C | C |"), "pad: $holds")
        pad.placedNear(0, 2 * bar)
        pad.lastsAt(0, 4000)
        pad.lastsAt(2 * bar, 2000)
    }

    @Test
    fun `a short bar’s sound reaching its cut ties into the next bar`() =
        hitsOf(sections("| C . . . | C . | C . . . |"), "guitar: - - x x . . . x").lastsAt(bar + 3 * beat / 2, 750)

    @Test
    fun `a tie lasts to the swung end of the opening holds`() =
        hitsOf(sections("| C | C |"), "guitar: x . . . . . x - | - x . . . . . .", swing = " swing=\"1\"").lastsAt(3 * beat, 833)

    @Test
    fun `nothing is carried after a rest across a change of tempo or from a fill and never on a drum`() {
        val rested = hitsOf(sections("| C | C |"), "guitar: x . . . . . . - | - - x . . . . .")
        rested.placedNear(0, bar + beat)
        rested.lastsAt(0, 250)
        val tempos = arrange(sections("| C |", "| C |"), "guitar: - - x x x x x x", timings = listOf(120, 90)).tracks.single().hits
        assertTrue(tempos.none { it.tick % bar in 0..HUMANIZING_TICKS }, "hits: ${tempos.map { it.tick }}")
        tempos.lastsAt(7 * beat / 2, 250)
        val (guitar, fill) = arrange(sections("| C | C |", "| C |"), "guitar: - - x x x x x x", "fill guitar: x x x x x x x x").tracks
        assertTrue(guitar.hits.none { it.tick / bar == 1 || it.tick - 2 * bar in 0..HUMANIZING_TICKS }, "hits: ${guitar.hits.map { it.tick }}")
        fill.hits.lastsAt(bar + 7 * beat / 2, 250)
        hitsOf(sections("| C | C |"), "kick: - - x . . . . x").placedNear(beat, 7 * beat / 2, bar + beat, bar + 7 * beat / 2)
    }

    @Test
    fun `a held chord reaching its bar’s end ties into the next bar’s opening holds`() {
        val hits = hitsOf(sections("| C | C |"), "keys: ~ . . . . . . . | - - x . . . . .")
        hits.placedNear(0, bar + beat)
        hits.lastsAt(0, 2500)
    }

    private companion object {
        const val HUMANIZING_TICKS = 10
        const val DURATION_TOLERANCE = 20
    }
}
