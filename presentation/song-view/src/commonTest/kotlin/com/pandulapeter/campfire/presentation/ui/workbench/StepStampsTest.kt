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
import com.pandulapeter.campfire.chordpro.backing.BackingRole
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StepStampsTest {

    /** A style of [tracks], each a track's value, or a fill's after `fill `. */
    private fun grid(vararg tracks: String) = stepGridOf(
        ChordProBacking.stylesIn(
            (
                listOf("{x_campfire_start_of_groove: label=\"Test\" time=\"4/4\"}") +
                    tracks.map { if (it.startsWith("fill ")) "{x_campfire_fill: ${it.removePrefix("fill ")}}" else "{x_campfire_track: $it}" } +
                    "{x_campfire_end_of_groove}"
                ).joinToString("\n"),
        ).single(),
    )

    private val rest = BackingStep.Rest
    private val hold = BackingStep.Hold
    private val hit = BackingStep.Hit(isAccent = false)
    private val accent = BackingStep.Hit(isAccent = true)
    private val root = BackingStep.Note(BackingRole.ROOT)
    private val fifth = BackingStep.Note(BackingRole.FIFTH)

    @Test
    fun `a tap writes the current value and a tap on a cell holding it rests it`() {
        val bass = BackingInstrument.BASS
        assertEquals(root, stampedStep(rest, root, bass))
        assertEquals(rest, stampedStep(root, root, bass))
        assertEquals(root, stampedStep(fifth, root, bass))
        assertEquals(root, stampedStep(hold, root, bass))
        assertEquals(rest, stampedStep(fifth, rest, bass))
        assertEquals(rest, stampedStep(rest, rest, bass))
    }

    @Test
    fun `an accent on a melodic track counts as the whole chord`() {
        assertEquals(rest, stampedStep(accent, hit, BackingInstrument.GUITAR))
    }

    @Test
    fun `a drum’s hit toggles a hit and a rest and an accent current toggles an accent`() {
        val kick = BackingInstrument.KICK
        assertEquals(hit, stampedStep(rest, hit, kick))
        assertEquals(rest, stampedStep(hit, hit, kick))
        assertEquals(rest, stampedStep(accent, hit, kick))
        assertEquals(hit, stampedStep(hold, hit, kick))
        assertEquals(accent, stampedStep(hit, accent, kick))
        assertEquals(rest, stampedStep(accent, accent, kick))
    }

    @Test
    fun `before any pick a tap writes a hit on a drum the root on a bass and the whole chord on anything else`() {
        assertEquals(hit, defaultStampOf(BackingInstrument.KICK))
        assertEquals(hit, defaultStampOf(BackingInstrument.HAT))
        assertEquals(root, defaultStampOf(BackingInstrument.BASS))
        assertEquals(hit, defaultStampOf(BackingInstrument.GUITAR))
        assertEquals(hit, defaultStampOf(BackingInstrument.KEYS))
        assertEquals(hit, defaultStampOf(BackingInstrument.PAD))
    }

    @Test
    fun `the strip serves the first editable track until another is touched`() {
        val stamps = StepStamps()
        val grid = grid("theremin: x . x .", "bass: R . 5 .", "guitar: x . x .")
        assertEquals(1, stamps.selectedIn(grid)?.index)
        stamps.touch(grid.tracks[2].key)
        assertEquals(2, stamps.selectedIn(grid)?.index)
        assertEquals(hit, stamps.stampOf(grid.tracks[2]))
        assertNull(stamps.selectedIn(grid("theremin: x . x .")))
    }

    @Test
    fun `a head tap selects an editable track the strip does not serve and opens the sheet of any other`() {
        val stamps = StepStamps()
        val grid = grid("theremin: x . x .", "bass: R . 5 .", "guitar: x . x .")
        val (theremin, bass, guitar) = grid.tracks
        assertFalse(stamps.headSelects(theremin, grid))
        assertFalse(stamps.headSelects(bass, grid))
        assertTrue(stamps.headSelects(guitar, grid))
        stamps.touch(guitar.key)
        assertFalse(stamps.headSelects(guitar, grid))
        assertTrue(stamps.headSelects(bass, grid))
    }

    @Test
    fun `a value picked is kept while a fill is switched on before its track and while a track before it is removed`() {
        val stamps = StepStamps()
        val before = grid("bass: R . 5 .", "guitar: x . x .")
        stamps.pick(before.tracks[1], BackingStep.Upstroke)
        val withFill = grid("bass: R . 5 .", "fill kick: x x x x", "guitar: x . x .")
        assertEquals(BackingStep.Upstroke, stamps.stampOf(withFill.tracks.single { it.written == "guitar" }))
        assertEquals("guitar", stamps.selectedIn(withFill)?.written)
        val withoutBass = grid("guitar: x . x .")
        assertEquals(BackingStep.Upstroke, stamps.stampOf(withoutBass.tracks[0]))
        assertEquals(root, stamps.stampOf(before.tracks[0]))
    }

    @Test
    fun `a value the track cannot hold falls back to its default`() {
        val stamps = StepStamps()
        val guitar = grid("guitar: x . x .").tracks[0]
        stamps.pick(guitar, BackingStep.Upstroke)
        assertEquals(root, stamps.stampOf(guitar.copy(instrument = BackingInstrument.BASS)))
    }
}
