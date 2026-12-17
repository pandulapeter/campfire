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

import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import kotlin.test.Test
import kotlin.test.assertEquals

class BackingTrackMixTest {

    @Test
    fun `a track it says nothing of plays at full volume`() {
        assertEquals(1f, BackingTrackMix().levelOf(3))
    }

    @Test
    fun `a solo silences every track not soloed and a mute silences even a soloed one`() {
        val mix = BackingTrackMix().withTrack(0) { copy(isSoloed = true) }.withTrack(2) { copy(volume = 0.4f, isSoloed = true) }
        assertEquals(listOf(1f, 0f, 0.4f), (0..2).map(mix::levelOf))
        val muted = mix.withTrack(0) { copy(isMuted = true) }
        assertEquals(listOf(0f, 0f, 0.4f), (0..2).map(muted::levelOf))
    }

    @Test
    fun `a mute keeps the volume for when it is taken off`() {
        val mix = BackingTrackMix().withTrack(1) { copy(volume = 0.3f) }.withTrack(1) { copy(isMuted = true) }
        assertEquals(0f, mix.levelOf(1))
        assertEquals(0.3f, mix.withTrack(1) { copy(isMuted = false) }.levelOf(1))
    }

    @Test
    fun `a track taken out moves the ones after it up a place`() {
        val mix = BackingTrackMix().withTrack(0) { copy(isMuted = true) }.withTrack(2) { copy(volume = 0.2f) }
        assertEquals(listOf(1f, 0.2f), (0..1).map(mix.withoutTrack(0)::levelOf))
    }

    @Test
    fun `a track back at its defaults leaves nothing behind`() {
        assertEquals(BackingTrackMix(), BackingTrackMix().withTrack(4) { copy(isMuted = true) }.withTrack(4) { copy(isMuted = false) })
    }

    @Test
    fun `a place inserted moves the later tracks’ levels along`() {
        val mix = BackingTrackMix().withTrack(0) { copy(isMuted = true) }.withTrack(1) { copy(volume = 0.2f) }
        assertEquals(listOf(0f, 1f, 0.2f), (0..2).map(mix.withTrackInserted(1)::levelOf))
    }

    @Test
    fun `an undone track removal gives the next track back its mute`() {
        val style = style("Rock", "bass", "guitar", "kick")
        val removed = style.copy(tracks = style.tracks.filterIndexed { index, _ -> index != 1 })
        // The kick muted after the guitar's removal, in the guitar's old place.
        val mix = BackingTrackMix().withTrack(1) { copy(isMuted = true) }
        val undone = mix.alignedTo(before = removed, after = style)
        assertEquals(listOf(true, true, false), (0..2).map(undone::isHeard))
    }

    @Test
    fun `a moved track keeps its mute and an undone move gives it back its place`() {
        val style = style("Rock", "bass", "guitar", "kick")
        val order = listOf(1, 0, 2)
        val moved = style.copy(tracks = order.map(style.tracks::get))
        val mix = BackingTrackMix().withTrack(0) { copy(isMuted = true) }
        val movedMix = mix.withTrackOrder(order)
        assertEquals(listOf(true, false, true), (0..2).map(movedMix::isHeard))
        assertEquals(mix, movedMix.alignedTo(before = moved, after = style))
    }

    @Test
    fun `an undone style pick clears the mix`() {
        val mix = BackingTrackMix().withTrack(0) { copy(isMuted = true) }
        assertEquals(BackingTrackMix(), mix.alignedTo(before = style("Rock", "bass"), after = style("Folk", "bass")))
        assertEquals(mix, mix.alignedTo(before = style("Rock", "bass"), after = style("Rock", "guitar")))
    }

    private fun style(name: String, vararg instruments: String) = BackingStyle(
        name = name,
        tracks = instruments.map { BackingTrack(name = null, instrument = it, pattern = BackingPattern.Strum) },
    )
}
