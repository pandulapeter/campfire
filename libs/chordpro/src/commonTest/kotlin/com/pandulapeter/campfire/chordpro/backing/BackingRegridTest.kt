/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

import com.pandulapeter.campfire.chordpro.backing.BackingStep.Hit
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Hold
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Note
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Rest
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Sustain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackingRegridTest {

    private val hit = Hit(isAccent = false)
    private val root = Note(BackingRole.ROOT)
    private val fifth = Note(BackingRole.FIFTH)

    private fun style(vararg tracks: BackingTrack) = BackingStyle(name = "A", tracks = tracks.toList())

    private fun track(instrument: String, vararg bars: List<BackingStep>) = BackingTrack(null, instrument, BackingPattern.Steps(bars.toList()))

    private fun BackingStyle.bars(index: Int) = (tracks[index].pattern as BackingPattern.Steps).bars

    @Test
    fun `a finer grid keeps every step at its time and fills between as the grid spreads a track`() {
        val boomChuck = style(track("bass", listOf(root, Rest, fifth, Rest)), track("guitar", listOf(Rest, hit, Rest, hit)), track("kick", listOf(hit, Rest, hit, Rest)))
        val eighths = boomChuck.atResolution(8)
        assertEquals(listOf(listOf(root, Hold, Rest, Hold, fifth, Hold, Rest, Hold)), eighths.bars(0))
        assertEquals(listOf(listOf(Rest, Hold, hit, Hold, Rest, Hold, hit, Hold)), eighths.bars(1))
        assertEquals(listOf(listOf(hit, Rest, Rest, Rest, hit, Rest, Rest, Rest)), eighths.bars(2))
        assertEquals(8, eighths.resolution())
        assertFalse(boomChuck.dropsSoundingStepAt(8))
    }

    @Test
    fun `a coarser grid keeps the steps on its times and drops the rest`() {
        val eighths = style(track("hat", listOf(hit, hit, hit, hit, hit, hit, hit, hit)), track("bass", listOf(root, Hold, Hold, Hold, fifth, Hold, Hold, Hold)))
        val quarters = eighths.atResolution(4)
        assertEquals(listOf(listOf(hit, hit, hit, hit)), quarters.bars(0))
        assertEquals(listOf(listOf(root, Hold, fifth, Hold)), quarters.bars(1))
        assertEquals(4, quarters.resolution())
        assertTrue(eighths.dropsSoundingStepAt(4))
        assertFalse(style(eighths.tracks[1]).dropsSoundingStepAt(4))
    }

    @Test
    fun `a sideways change keeps the beats and drops what falls between`() {
        val eighths = style(track("guitar", listOf(root, fifth, root, fifth, root, fifth, root, fifth)))
        val triplets = eighths.atResolution(12)
        assertEquals(listOf(listOf(root, Hold, Hold, root, Hold, Hold, root, Hold, Hold, root, Hold, Hold)), triplets.bars(0))
        assertTrue(eighths.dropsSoundingStepAt(12))
    }

    @Test
    fun `finer then back again gives the style as it was`() {
        val original = style(track("kick", listOf(hit, Rest, hit, hit), listOf(Rest, hit, Rest, hit)), track("pad", listOf(Sustain, Hold, Hold, Hold)))
        val sixteenths = original.atResolution(16)
        assertEquals(16, sixteenths.resolution())
        assertFalse(sixteenths.dropsSoundingStepAt(4))
        assertEquals(original, sixteenths.atResolution(4))
    }

    @Test
    fun `a track the grid cannot edit is left as written`() {
        val strum = BackingTrack(null, "guitar", BackingPattern.Strum)
        val unknown = track("theremin", listOf(hit, hit, hit))
        val unreadable = track("kick", listOf(hit, BackingStep.Unknown("f"), Rest, hit))
        val silent = track("snare")
        val offGrid = track("rim", listOf(hit, hit, hit, hit, hit))
        val original = style(track("hat", listOf(hit, hit, hit, hit, hit, hit, hit, hit)), strum, unknown, unreadable, silent, offGrid)
        val regridded = original.atResolution(16)
        assertEquals(original.tracks.drop(1), regridded.tracks.drop(1))
        assertEquals(16, regridded.bars(0).single().size)
        assertFalse(style(unknown, unreadable, offGrid).dropsSoundingStepAt(4))
    }

    @Test
    fun `a style at another resolution written reads back at it`() {
        val regridded = style(track("bass", listOf(root, Rest, fifth, Rest))).atResolution(12)
        val text = ChordProBacking.withStyle("{x_campfire_backing: A}\n", regridded)
        assertEquals(12, ChordProBacking.styleIn(text, "A")?.resolution())
    }
}
