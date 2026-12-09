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

import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import kotlin.test.Test
import kotlin.test.assertEquals

class SongSectionPlayStateTest {

    private val verse = listOf(0)
    private val chorus = listOf(1, 2)

    private fun beat(index: Int = 0, bar: Int?) =
        MetronomeBeat(beatIndex = index, barIndex = 0, level = BeatLevel.NORMAL, isSubdivision = false, accompanimentBar = bar)

    private fun stateOf(
        environments: List<Int>,
        heardBeat: MetronomeBeat? = null,
        heardEnvironment: Int? = null,
        pending: SongBackingSection? = null,
        isThisSong: Boolean = true,
        isPlaying: Boolean = true,
    ) = songSectionPlayStateOf(environments, isThisSong, isPlaying, heardBeat, heardEnvironment, pending)

    @Test
    fun `every chip plays while the song does not`() {
        assertEquals(BackingPlayState.Stopped, stateOf(verse, isPlaying = false))
        assertEquals(BackingPlayState.Stopped, stateOf(verse, heardBeat = beat(bar = 0), heardEnvironment = 0, isThisSong = false))
    }

    @Test
    fun `the chip pressed shows the wait and the count-in and the others play`() {
        val pending = SongBackingSection(chorus, firstBar = 4)
        assertEquals(BackingPlayState.Starting, stateOf(chorus, pending = pending))
        assertEquals(BackingPlayState.CountIn(3), stateOf(chorus, heardBeat = beat(index = 2, bar = null), pending = pending))
        assertEquals(BackingPlayState.Stopped, stateOf(verse, heardBeat = beat(index = 2, bar = null), pending = pending))
    }

    @Test
    fun `only the section heard stops the backing`() {
        assertEquals(BackingPlayState.Playing, stateOf(chorus, heardBeat = beat(bar = 5), heardEnvironment = 2))
        assertEquals(BackingPlayState.Stopped, stateOf(verse, heardBeat = beat(bar = 5), heardEnvironment = 2))
    }

    @Test
    fun `while a move waits for its bar line the section moved to waits and the one heard still stops`() {
        val pending = SongBackingSection(chorus, firstBar = 4)
        assertEquals(BackingPlayState.Starting, stateOf(chorus, heardBeat = beat(bar = 1), heardEnvironment = 0, pending = pending))
        assertEquals(BackingPlayState.Playing, stateOf(verse, heardBeat = beat(bar = 1), heardEnvironment = 0, pending = pending))
    }
}
