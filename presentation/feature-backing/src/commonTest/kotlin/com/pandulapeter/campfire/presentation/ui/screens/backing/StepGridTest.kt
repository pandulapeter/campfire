/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingRole
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class StepGridTest {

    /** A style read from its lines, as the draft holds one. */
    private fun style(vararg tracks: String, time: String = "4/4") = ChordProBacking.stylesIn(
        (listOf("{x_campfire_style: name=\"Test\" time=\"$time\"}") + tracks.map { "{x_campfire_track: $it}" }).joinToString("\n"),
    ).single()

    private val rest = BackingStep.Rest
    private val hold = BackingStep.Hold
    private val hit = BackingStep.Hit(isAccent = false)
    private val root = BackingStep.Note(BackingRole.ROOT)

    @Test
    fun `the resolutions are eighths triplets and sixteenths of the meter`() {
        assertEquals(listOf(8, 12, 16), gridResolutionsOf(4, 4))
        assertEquals(listOf(6, 9, 12), gridResolutionsOf(3, 4))
        assertEquals(listOf(6, 9, 12), gridResolutionsOf(6, 8))
    }

    @Test
    fun `the grid takes the coarsest resolution the most tracks divide into`() {
        assertEquals(8, gridResolutionOf(style("bass: R . 5 .", "guitar: x x x x x x x x")))
        assertEquals(16, gridResolutionOf(style("hat: x x x x x x x x x x x x x x x x", "kick: x . . .")))
        assertEquals(12, gridResolutionOf(style("guitar: x x x x x x x x x x x x", "pad: ~")))
        assertEquals(8, gridResolutionOf(style("guitar: strum")))
    }

    @Test
    fun `a coarser melodic track is spread with holds and a drum with rests`() {
        assertEquals(listOf(listOf(root, hold, rest, hold)), spreadBars(listOf(listOf(root, rest)), 4, isDrum = false))
        assertEquals(listOf(listOf(hit, rest, rest, rest)), spreadBars(listOf(listOf(hit, rest)), 4, isDrum = true))
        assertEquals(listOf(List(4) { rest }), spreadBars(emptyList(), 4, isDrum = true))
    }

    @Test
    fun `a track that does not divide into the grid or follows the strum row or an unknown instrument is locked`() {
        val grid = stepGridOf(style("hat: x x x x x x x x", "guitar: x x x x x x x x x x x x", "guitar: strum", "theremin: x x"))
        assertEquals(8, grid.steps)
        assertEquals(listOf(true, false, false, false), grid.tracks.map { it.bars != null })
        assertNull(grid.tracks[3].instrument)
        assertEquals(BackingInstrument.HAT, grid.tracks[0].instrument)
    }

    @Test
    fun `a two bar pattern makes a row of two bars and a one bar track comes round on both`() {
        val grid = stepGridOf(style("kick: x . . . x . . . | x . x . x . . .", "bass: R . . . 5 . . .", "theremin: x x"))
        assertEquals(2, grid.bars)
        val kick = grid.tracks[0].rowOf(grid.bars)
        val bass = grid.tracks[1].rowOf(grid.bars)
        assertEquals(listOf(8, 8), kick?.map { it.size })
        assertEquals(hit, kick?.get(1)?.get(2))
        assertEquals(bass?.get(0), bass?.get(1))
        assertNull(grid.tracks[2].rowOf(grid.bars))
    }

    @Test
    fun `a drum cycles through a hit and an accent back to a rest`() {
        assertEquals(hit, rest.cycled(isDrum = true))
        assertEquals(BackingStep.Hit(isAccent = true), hit.cycled(isDrum = true))
        assertEquals(rest, BackingStep.Hit(isAccent = true).cycled(isDrum = true))
        assertEquals(hit, hold.cycled(isDrum = true))
    }

    @Test
    fun `a melodic step cycles through the roles the whole chord the held chord and a hold back to a rest`() {
        val seen = generateSequence(rest as BackingStep) { it.cycled(isDrum = false) }.take(10).toList()
        assertEquals(
            listOf(rest) + BackingRole.entries.map { BackingStep.Note(it) } + listOf(hit, BackingStep.Sustain, hold, rest),
            seen,
        )
        assertEquals(BackingStep.Sustain, BackingStep.Hit(isAccent = true).cycled(isDrum = false))
    }

    @Test
    fun `an edit writes the edited track at the grid resolution and leaves the others as they were`() {
        val original = style("bass: R . 5 .", "hat: x x x x x x x x")
        val grid = stepGridOf(original)
        val edited = original.withCellCycled(grid, track = 0, bar = 0, step = 2)
        assertEquals(BackingPattern.Steps(listOf(listOf(root, hold, root, hold, BackingStep.Note(BackingRole.FIFTH), hold, rest, hold))), edited.tracks[0].pattern)
        assertSame(original.tracks[1], edited.tracks[1])
    }

    @Test
    fun `an edit on the second page of a one bar track edits its one bar`() {
        val original = style("kick: x . . . x . . . | x . x . x . . .", "bass: R . . . 5 . . .")
        val edited = original.withCellCycled(stepGridOf(original), track = 1, bar = 1, step = 2)
        assertEquals(1, (edited.tracks[1].pattern as BackingPattern.Steps).bars.size)
        assertEquals(root, (edited.tracks[1].pattern as BackingPattern.Steps).bars[0][2])
    }

    @Test
    fun `a locked track is never edited`() {
        val original = BackingStyle(name = "Test", tracks = listOf(BackingTrack(name = null, instrument = "guitar", pattern = BackingPattern.Strum)))
        assertEquals(original, original.withCellCycled(stepGridOf(original), track = 0, bar = 0, step = 0))
    }
}
