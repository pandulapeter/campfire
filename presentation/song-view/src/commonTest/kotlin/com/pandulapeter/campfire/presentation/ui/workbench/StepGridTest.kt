/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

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
    /** A style of [tracks], each a track's value, or a fill's after `fill `. */
    private fun style(vararg tracks: String, time: String = "4/4") = ChordProBacking.stylesIn(
        (
            listOf("{x_campfire_start_of_style: label=\"Test\" time=\"$time\"}") +
                tracks.map { if (it.startsWith("fill ")) "{x_campfire_fill: ${it.removePrefix("fill ")}}" else "{x_campfire_track: $it}" } +
                "{x_campfire_end_of_style}"
            ).joinToString("\n"),
    ).single()

    @Test
    fun `no track of a style needing a newer version can be edited`() {
        val readOnly = ChordProBacking.stylesIn("{x_campfire_start_of_style: label=\"T\" requires=\"tuplets\"}\n{x_campfire_track: kick: x . x .}").single()
        assertEquals(listOf(null), stepGridOf(readOnly).tracks.map { it.bars })
    }

    private val rest = BackingStep.Rest
    private val hold = BackingStep.Hold
    private val hit = BackingStep.Hit(isAccent = false)
    private val root = BackingStep.Note(BackingRole.ROOT)

    @Test
    fun `the grid takes the coarsest resolution the most tracks divide into`() {
        assertEquals(8, stepGridOf(style("bass: R . 5 .", "guitar: x x x x x x x x")).steps)
        assertEquals(16, stepGridOf(style("hat: x x x x x x x x x x x x x x x x", "kick: x . . .")).steps)
        assertEquals(12, stepGridOf(style("guitar: x x x x x x x x x x x x", "pad: ~")).steps)
        assertEquals(8, stepGridOf(style("guitar: strum")).steps)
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
    fun `a track holding a step this version cannot read is not editable`() {
        val grid = stepGridOf(style("kick: x f . o", "snare: . x . x"))
        assertEquals(listOf(false, true), grid.tracks.map { it.bars != null })
        assertEquals(BackingInstrument.KICK, grid.tracks[0].instrument)
        assertEquals("f", stepMarkOf(BackingStep.Unknown("f")))
    }

    @Test
    fun `a strummed track’s cells draw its strokes as arrows and every other track’s as their tokens`() {
        val strokes = listOf(BackingStep.Hit(isAccent = false), BackingStep.Hit(isAccent = true), BackingStep.Upstroke, BackingStep.MutedStroke)
        assertEquals(listOf("↓", "↓", "↑", "×"), strokes.map { stepCellMarkOf(it, BackingInstrument.UKULELE) })
        assertEquals(listOf("x", "X", "u", "m"), strokes.map { stepCellMarkOf(it, BackingInstrument.KEYS) })
        assertEquals("x", stepCellMarkOf(BackingStep.Hit(isAccent = false), BackingInstrument.SNARE))
        assertEquals("R", stepCellMarkOf(BackingStep.Note(BackingRole.ROOT), BackingInstrument.GUITAR))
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
    fun `tracks of two and three bars make a grid of six where every column is the bar each track plays`() {
        val grid = stepGridOf(style("kick: x . . . | . x . .", "snare: x . . . | . x . . | . . x ."))
        assertEquals(6, grid.bars)
        val (kick, snare) = grid.tracks
        assertEquals(listOf(true, true), listOf(kick.fitsGrid, snare.fitsGrid))
        assertEquals(List(6) { kick.bars!![it % 2] }, kick.rowOf(grid.bars))
        assertEquals(List(6) { snare.bars!![it % 3] }, snare.rowOf(grid.bars))
    }

    @Test
    fun `the grid spans the least common multiple of the patterns and the longest one past its limit`() {
        assertEquals(1, gridBarsOf(emptyList()))
        assertEquals(4, gridBarsOf(listOf(1, 2, 4)))
        assertEquals(12, gridBarsOf(listOf(3, 4, 6)))
        assertEquals(48, gridBarsOf(listOf(3, 16)))
        assertEquals(16, gridBarsOf(listOf(5, 16)))
        assertEquals(40, gridBarsOf(listOf(40, 20)))
    }

    @Test
    fun `an edit on a repeated bar of a two bar track in a grid of six keeps how it loops`() {
        val original = style("kick: x . . . | . x . .", "snare: x . . . | . x . . | . . x .")
        val grid = stepGridOf(original)
        val edited = original.withCell(grid, track = 0, bar = 3, step = 3, change = { hit })
        val bars = (edited.tracks[0].pattern as BackingPattern.Steps).bars
        assertEquals(6, bars.size)
        assertEquals(listOf(rest, hit, rest, hit), bars[3])
        assertEquals((0..5).filter { it != 3 }.map { grid.tracks[0].bars!![it % 2] }, bars.filterIndexed { index, _ -> index != 3 })
    }

    @Test
    fun `a repeated bar of a track the grid does not fit edits its pattern’s own bar`() {
        val sixteen = (1..16).joinToString(" | ") { "x . . ." }
        val five = (0 until 5).joinToString(" | ") { bar -> List(4) { if (it == bar % 4) "x" else "." }.joinToString(" ") }
        val original = style("kick: $sixteen", "snare: $five")
        val grid = stepGridOf(original)
        assertEquals(16, grid.bars)
        assertEquals(listOf(true, false), grid.tracks.map { it.fitsGrid })
        val edited = original.withCell(grid, track = 1, bar = 7, step = 3, change = { hit })
        val bars = (edited.tracks[1].pattern as BackingPattern.Steps).bars
        assertEquals(5, bars.size)
        assertEquals(listOf(rest, rest, hit, hit), bars[2])
    }

    @Test
    fun `a drum’s list offers a rest a hit and an accent`() {
        assertEquals(listOf(rest, hit, BackingStep.Hit(isAccent = true)), stepChoicesOf(BackingInstrument.KICK))
        assertEquals(BackingStep.Hit(isAccent = true), stepChoiceOf(BackingStep.Hit(isAccent = true), BackingInstrument.SNARE))
        assertNull(stepChoiceOf(hold, BackingInstrument.SNARE))
    }

    @Test
    fun `a melodic dropdown offers the roles the whole chord the held chord and a hold after a rest`() {
        assertEquals(
            listOf(rest) + BackingRole.entries.map { BackingStep.Note(it) } + listOf(hit, BackingStep.Sustain, hold),
            stepChoicesOf(BackingInstrument.BASS),
        )
        assertEquals(
            listOf("R", "2", "3", "4", "5", "6", "7", "8"),
            stepChoicesOf(BackingInstrument.BASS).filterIsInstance<BackingStep.Note>().map(::stepMarkOf),
        )
        assertEquals(12, stepChoicesOf(BackingInstrument.BASS).size)
        assertEquals(hit, stepChoiceOf(BackingStep.Hit(isAccent = true), BackingInstrument.PAD))
        assertEquals(root, stepChoiceOf(root, BackingInstrument.PAD))
    }

    @Test
    fun `a strummed track’s dropdown adds an upstroke and a muted stroke after the whole chord`() {
        val strummed = listOf(rest) + BackingRole.entries.map { BackingStep.Note(it) } +
            listOf(hit, BackingStep.Upstroke, BackingStep.MutedStroke, BackingStep.Sustain, hold)
        listOf(BackingInstrument.GUITAR, BackingInstrument.UKULELE, BackingInstrument.MANDOLIN, BackingInstrument.BANJO).forEach {
            assertEquals(strummed, stepChoicesOf(it))
        }
        assertEquals(14, stepChoicesOf(BackingInstrument.GUITAR).size)
        assertEquals(BackingStep.Upstroke, stepChoiceOf(BackingStep.Upstroke, BackingInstrument.GUITAR))
        assertNull(stepChoiceOf(BackingStep.Upstroke, BackingInstrument.KEYS))
    }

    @Test
    fun `a fill’s one bar is drawn under every bar of the grid and named for the track it fills`() {
        val grid = stepGridOf(style("rhythm guitar: x . u . | x . x .", "fill rhythm guitar: u u m m", "fill kick: x x x x"))
        val (guitar, guitarFill, kickFill) = grid.tracks
        assertEquals(2, grid.bars)
        assertEquals(2, guitar.rowOf(grid.bars)!!.size)
        assertEquals(List(2) { listOf(BackingStep.Upstroke, BackingStep.Upstroke, BackingStep.MutedStroke, BackingStep.MutedStroke) }, guitarFill.rowOf(grid.bars))
        assertEquals(true, guitarFill.isFill)
        assertEquals(BackingInstrument.GUITAR, guitarFill.instrument)
        assertEquals("rhythm", guitarFill.name)
        assertEquals(BackingInstrument.KICK, kickFill.instrument)
        assertNull(kickFill.name)
    }

    @Test
    fun `the track a fill plays in place of is marked filled and the fills are not`() {
        val (guitar, guitarFill, kickFill) = stepGridOf(style("rhythm guitar: x . u . | x . x .", "fill rhythm guitar: u u m m", "fill kick: x x x x")).tracks
        assertEquals(listOf(true, false, false), listOf(guitar.isFilled, guitarFill.isFilled, kickFill.isFilled))
    }

    @Test
    fun `an edit writes the edited track at the grid resolution and leaves the others as they were`() {
        val original = style("bass: R . 5 .", "hat: x x x x x x x x")
        val grid = stepGridOf(original)
        val edited = original.withCell(grid, track = 0, bar = 0, step = 2, change = { root })
        assertEquals(BackingPattern.Steps(listOf(listOf(root, hold, root, hold, BackingStep.Note(BackingRole.FIFTH), hold, rest, hold))), edited.tracks[0].pattern)
        assertSame(original.tracks[1], edited.tracks[1])
    }

    @Test
    fun `an edit on a repeated bar writes the short track out and changes that bar alone`() {
        val original = style("kick: x . . . x . . . | x . x . x . . .", "bass: R . . . 5 . . .")
        val grid = stepGridOf(original)
        val edited = original.withCell(grid, track = 1, bar = 1, step = 2, change = { root })
        val bars = (edited.tracks[1].pattern as BackingPattern.Steps).bars
        assertEquals(2, bars.size)
        assertEquals(grid.tracks[1].bars?.single(), bars[0])
        assertEquals(root, bars[1][2])
        assertSame(original.tracks[0], edited.tracks[0])
    }

    @Test
    fun `an edit of any copy of a fill edits its one bar`() {
        val original = style("kick: x . . . | . . x .", "fill kick: x . . .")
        val edited = original.withCell(stepGridOf(original), track = 1, bar = 1, step = 1, change = { hit })
        assertEquals(listOf(listOf(hit, hit, rest, rest)), (edited.tracks[1].pattern as BackingPattern.Steps).bars)
    }

    @Test
    fun `an edit on a short track’s own bar keeps it short`() {
        val original = style("kick: x . . . x . . . | x . x . x . . .", "bass: R . . . 5 . . .")
        val edited = original.withCell(stepGridOf(original), track = 1, bar = 0, step = 2, change = { root })
        assertEquals(1, (edited.tracks[1].pattern as BackingPattern.Steps).bars.size)
    }

    @Test
    fun `a locked track is never edited`() {
        val original = BackingStyle(name = "Test", tracks = listOf(BackingTrack(name = null, instrument = "guitar", pattern = BackingPattern.Strum)))
        assertEquals(original, original.withCell(stepGridOf(original), track = 0, bar = 0, step = 0, change = { root }))
    }

    @Test
    fun `two taps on a drum cell each toggle the step the other left`() {
        val original = style("kick: x . . .")
        val once = original.withCell(stepGridOf(original), track = 0, bar = 0, step = 1, change = { stampedStep(it, hit, BackingInstrument.KICK) })
        val twice = once.withCell(stepGridOf(once), track = 0, bar = 0, step = 1, change = { stampedStep(it, hit, BackingInstrument.KICK) })
        assertEquals(hit, (once.tracks[0].pattern as BackingPattern.Steps).bars[0][1])
        assertEquals(rest, (twice.tracks[0].pattern as BackingPattern.Steps).bars[0][1])
    }

    @Test
    fun `a written track name reaches the grid`() {
        val grid = stepGridOf(style("rhythm guitar: x . x .", "lead guitar: R . . .", "bass: R . . ."))
        assertEquals(listOf("rhythm", "lead", null), grid.tracks.map { it.name })
    }

    @Test
    fun `a second track of an instrument is numbered and the first is not`() {
        val tracks = style("guitar: x . x .", "bass: R . . .", "guitar: R . . .", "guitar: x x x x").tracks
        assertEquals(listOf(0, 0, 1, 2), tracks.indices.map { sameInstrumentIndexOf(tracks, it) })
    }
}
