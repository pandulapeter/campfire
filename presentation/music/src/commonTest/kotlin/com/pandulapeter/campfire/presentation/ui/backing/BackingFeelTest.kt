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
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProGrids
import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentHit
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Step 10's fills, strum strokes, and swing, as the arranger places them in the loop's ticks. */
class BackingFeelTest {

    private val beat = Accompaniment.TICKS_PER_BEAT
    private val bar = 4 * beat

    /** Each grid of [grids] a section, its bars as the loop hears them. */
    private fun sections(vararg grids: String): List<List<GridPlayedBar>> =
        ChordProGrids.gridsOf(ChordProParser.parse(grids.joinToString("\n") { "{start_of_grid}\n$it\n{end_of_grid}" })).map { it.bars }

    /** A style of [tracks], each a track's value, or a fill's after `fill `. */
    private fun style(vararg tracks: String, swing: String = "") = ChordProBacking.stylesIn(
        (
            listOf("{x_campfire_start_of_groove: label=\"Test\" time=\"4/4\"$swing}") +
                tracks.map { if (it.startsWith("fill ")) "{x_campfire_fill: ${it.removePrefix("fill ")}}" else "{x_campfire_track: $it}" } +
                "{x_campfire_end_of_groove}"
            ).joinToString("\n"),
    ).single()

    private fun arrange(sections: List<List<GridPlayedBar>>, style: BackingStyle) = arrangeBacking(
        sections = sections,
        style = style,
        setting = BackingSetting(timeSignature = TimeSignature.COMMON_TIME, bpm = 120),
        guitarVoicingOf = { null },
    )!!

    /** Which bar of the loop each hit is in. */
    private fun List<AccompanimentHit>.bars() = map { it.tick / bar }

    /** Each hit's tick, humanizing taken off: a hit is moved at most a few ticks later. */
    private fun List<AccompanimentHit>.placedNear(vararg ticks: Int) {
        assertEquals(ticks.size, size, "hits: ${map { it.tick }}")
        zip(ticks.toList()).forEach { (hit, tick) -> assertTrue(hit.tick - tick in 0..HUMANIZING_TICKS, "${hit.tick} is not $tick") }
    }

    @Test
    fun `an upstroke is softer than a downstroke and struck from the top and a muted stroke is a short chuck`() {
        val (down, up, muted) = arrange(sections("| C |"), style("guitar: x u m .")).tracks.single().hits
        assertTrue(up.hit.level < down.hit.level)
        assertEquals(down.hit.notes.sorted(), down.hit.notes)
        assertEquals(down.hit.notes.reversed(), up.hit.notes)
        assertTrue(muted.hit.level < up.hit.level)
        assertTrue(muted.hit.durationMillis <= 40)
    }

    @Test
    fun `a fill plays in each section’s last bar in place of its track and the other tracks play on`() {
        val accompaniment = arrange(
            sections("| C | C | C |", "| G | G |"),
            style("kick: x . . .", "fill kick: x x x x", "snare: . . x ."),
        )
        val (kick, fill, snare) = accompaniment.tracks
        assertEquals(listOf(0, 1, 3), kick.hits.bars())
        assertEquals(listOf(2, 2, 2, 2, 4, 4, 4, 4), fill.hits.bars())
        assertEquals(listOf(0, 1, 2, 3, 4), snare.hits.bars())
    }

    @Test
    fun `a section heard for one bar plays no fill and a fill plays its first bar only`() {
        val (kick, fill) = arrange(sections("| C |", "| G | G |"), style("kick: x . . .", "fill kick: x x x x | x . . .")).tracks
        assertEquals(listOf(0, 1), kick.hits.bars())
        assertEquals(listOf(2, 2, 2, 2), fill.hits.bars())
    }

    @Test
    fun `a fill of no track plays alone in the last bar`() {
        val (kick, crash) = arrange(sections("| C | C |"), style("kick: x . . .", "fill crash: . . . x")).tracks
        assertEquals(listOf(0, 1), kick.hits.bars())
        crash.hits.placedNear(bar + 3 * beat)
    }

    @Test
    fun `swing moves only the off-beat eighths and a full swing moves them to the triplet’s`() {
        val straight = arrange(sections("| C |"), style("hat: x x x x x x x x")).tracks.single().hits
        straight.placedNear(*IntArray(8) { it * beat / 2 })
        val swung = arrange(sections("| C |"), style("hat: x x x x x x x x", swing = " swing=\"1\"")).tracks.single().hits
        swung.placedNear(*IntArray(8) { if (it % 2 == 0) it * beat / 2 else it / 2 * beat + 2 * beat / 3 })
        val half = arrange(sections("| C |"), style("hat: x x x x x x x x", swing = " swing=\"0.5\"")).tracks.single().hits
        half.placedNear(*IntArray(8) { if (it % 2 == 0) it * beat / 2 else it / 2 * beat + beat / 2 + beat / 12 })
    }

    @Test
    fun `swing moves the off-beat sixteenths of a style at sixteenths and a step after a held one on an off-beat`() {
        val swung = arrange(sections("| C |"), style("hat: x x x x x x x x x x x x x x x x", swing = " swing=\"1\"")).tracks.single().hits
        swung.placedNear(*IntArray(16) { if (it % 2 == 0) it * beat / 4 else it / 2 * beat / 2 + beat / 3 })
        val (held, offBeat) = arrange(sections("| C |"), style("pad: x - - x . . . .", swing = " swing=\"1\"")).tracks.single().hits
        listOf(held).placedNear(0)
        listOf(offBeat).placedNear(beat + 2 * beat / 3)
    }

    @Test
    fun `swing moves the off-beat eighths of a style at sixteenths that strikes no off-beat sixteenth`() {
        val eighths = style("hat: x . x . x . x . x . x . x . x .", "bass: R - . . . . R - - - . . . . . .", swing = " swing=\"1\"")
        val (hat, bass) = arrange(sections("| C |"), eighths).tracks
        hat.hits.placedNear(*IntArray(8) { if (it % 2 == 0) it * beat / 2 else it / 2 * beat + 2 * beat / 3 })
        bass.hits.placedNear(0, beat + 2 * beat / 3)
        val ghosted = style("hat: x . x . x . x . x . x . x . x .", "snare: . . . x . . . . . . . . . . . .", swing = " swing=\"1\"")
        val (straightHat, snare) = arrange(sections("| C |"), ghosted).tracks
        straightHat.hits.placedNear(*IntArray(8) { it * beat / 2 })
        snare.hits.placedNear(beat / 2 + beat / 3)
    }

    @Test
    fun `neither a fill nor a track of an unplayed instrument decides the subdivision swung`() {
        val swing = " swing=\"1\""
        assertEquals(2, swungStepsOf(style("hat: x . x . x . x . x . x . x . x .", "fill hat: x x x x x x x x x x x x x x x x", swing = swing)))
        val eighths = style("hat: x x x x x x x x", "fill hat: x x x x x x x x x x x x x x x x", swing = swing)
        assertEquals(2, swungStepsOf(eighths))
        arrange(sections("| C |"), eighths).tracks.first().hits.placedNear(*IntArray(8) { if (it % 2 == 0) it * beat / 2 else it / 2 * beat + 2 * beat / 3 })
        assertEquals(2, swungStepsOf(style("hat: x . x . x . x . x . x . x . x .", "sitar: x x x x x x x x x x x x x x x x", swing = swing)))
    }

    @Test
    fun `a fill finer than the subdivision swung moves in proportion`() {
        val style = style("hat: x . x . x . x . x . x . x . x .", "fill hat: x x x x x x x x x x x x x x x x", swing = " swing=\"1\"")
        val fill = arrange(sections("| C . . . | G . . . |"), style).tracks[1].hits
        fill.placedNear(*IntArray(16) { bar + it / 4 * beat + listOf(0, beat / 3, 2 * beat / 3, beat * 5 / 6)[it % 4] })
    }

    @Test
    fun `a style whose steps cannot swing plays straight whatever it says`() {
        val triplets = style("hat: x x x x x x x x x x x x", swing = " swing=\"1\"")
        assertFalse(canSwing(triplets))
        arrange(sections("| C |"), triplets).tracks.single().hits.placedNear(*IntArray(12) { it * beat / 3 })
        assertTrue(canSwing(style("hat: x x x x x x x x")))
    }

    private companion object {
        const val HUMANIZING_TICKS = 10
    }
}
