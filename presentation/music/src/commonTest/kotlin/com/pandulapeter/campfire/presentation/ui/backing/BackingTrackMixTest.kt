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
}
