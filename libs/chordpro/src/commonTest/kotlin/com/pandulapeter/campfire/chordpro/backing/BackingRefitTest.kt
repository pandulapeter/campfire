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

class BackingRefitTest {

    private val hit = Hit(isAccent = false)
    private val root = Note(BackingRole.ROOT)

    private fun style(vararg tracks: BackingTrack) = BackingStyle(name = "A", tracks = tracks.toList())

    private fun track(instrument: String, vararg bars: List<BackingStep>) = BackingTrack(null, instrument, BackingPattern.Steps(bars.toList()))

    private fun BackingStyle.bars(index: Int) = (tracks[index].pattern as BackingPattern.Steps).bars

    @Test
    fun `a shorter bar is cut after its last beat`() {
        val refitted = style(track("kick", listOf(hit, Rest, hit, Rest, hit, Rest, hit, hit))).refitted(beats = 3, unit = 4)
        assertEquals(listOf(listOf(hit, Rest, hit, Rest, hit, Rest)), refitted.bars(0))
        assertEquals(3 to 4, refitted.beats to refitted.unit)
    }

    @Test
    fun `a longer bar is filled with rests at the same steps a beat`() {
        val refitted = style(track("bass", listOf(root, Rest, Rest, root, root, Rest))).copy(beats = 3).refitted(beats = 4, unit = 4)
        assertEquals(listOf(listOf(root, Rest, Rest, root, root, Rest, Rest, Rest)), refitted.bars(0))
    }

    @Test
    fun `a bar whose steps do not fall on its beats is spread first`() {
        val pad = style(track("pad", listOf(Sustain))).refitted(beats = 3, unit = 4)
        assertEquals(listOf(listOf(Sustain, Hold, Hold)), pad.bars(0))
        val kick = style(track("kick", listOf(hit, hit))).refitted(beats = 6, unit = 8)
        assertEquals(listOf(listOf(hit, Rest, hit, Rest, Rest, Rest)), kick.bars(0))
    }

    @Test
    fun `every bar of a longer pattern is refitted and a strum track is kept`() {
        val strum = BackingTrack(null, "guitar", BackingPattern.Strum)
        val refitted = style(track("snare", listOf(Rest, hit, Rest, hit), listOf(Rest, hit, hit, hit)), strum).refitted(beats = 2, unit = 4)
        assertEquals(listOf(listOf(Rest, hit), listOf(Rest, hit)), refitted.bars(0))
        assertEquals(BackingPattern.Strum, refitted.tracks[1].pattern)
    }

    @Test
    fun `a refitted style written reads back in its new meter`() {
        val refitted = style(track("kick", listOf(hit, Rest, hit, Rest))).refitted(beats = 3, unit = 4)
        val text = ChordProBacking.withStyle("{x_campfire_backing: A}\n", refitted)
        assertEquals(refitted.normalized(), ChordProBacking.styleIn(text, "A"))
    }
}
