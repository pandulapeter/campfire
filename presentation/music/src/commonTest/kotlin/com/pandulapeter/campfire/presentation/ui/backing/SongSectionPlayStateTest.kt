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
        sung: Int? = null,
        heardSung: Int? = null,
        occurrence: Int? = null,
        heardOccurrence: Int = 0,
    ) = songSectionPlayStateOf(
        environments = environments,
        isThisSong = isThisSong,
        isPlaying = isPlaying,
        heardBeat = heardBeat,
        heard = heardEnvironment?.let { SongHeardBar(environment = it, line = 0, bar = 0, sung = heardSung, occurrence = heardOccurrence) },
        pending = pending,
        sung = sung,
        occurrence = occurrence,
    )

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

    @Test
    fun `a sung section stops the backing only while it is sung and its grid’s own chip does not`() {
        assertEquals(BackingPlayState.Playing, stateOf(emptyList(), heardBeat = beat(bar = 5), heardEnvironment = 0, sung = 1, heardSung = 1))
        assertEquals(BackingPlayState.Stopped, stateOf(emptyList(), heardBeat = beat(bar = 5), heardEnvironment = 0, sung = 2, heardSung = 1))
        assertEquals(BackingPlayState.Stopped, stateOf(verse, heardBeat = beat(bar = 5), heardEnvironment = 0, heardSung = 1))
        assertEquals(BackingPlayState.Stopped, stateOf(emptyList(), heardBeat = beat(bar = 5), heardEnvironment = 0, sung = 1))
    }

    @Test
    fun `a sung section drawn again for its recall stops the backing only on the drawing of the play heard`() {
        assertEquals(BackingPlayState.Playing, stateOf(emptyList(), heardBeat = beat(bar = 5), heardEnvironment = 0, sung = 1, heardSung = 1, occurrence = 1, heardOccurrence = 1))
        assertEquals(BackingPlayState.Stopped, stateOf(emptyList(), heardBeat = beat(bar = 5), heardEnvironment = 0, sung = 1, heardSung = 1, occurrence = 0, heardOccurrence = 1))
    }

    @Test
    fun `a sung section pressed shows the wait and a grid of the same environments does not`() {
        val pending = SongBackingSection(environments = emptyList(), firstBar = 8, sung = 0)
        assertEquals(BackingPlayState.Starting, stateOf(emptyList(), pending = pending, sung = 0))
        assertEquals(BackingPlayState.Stopped, stateOf(emptyList(), pending = pending, sung = 1))
    }

    @Test
    fun `a section of several tabs stops the backing while any of them is heard and waits as one`() {
        fun stateOf(tabs: List<Int>, heard: Int?, pending: SongBackingSection? = null) = songSectionPlayStateOf(
            environments = emptyList(),
            isThisSong = true,
            isPlaying = true,
            heardBeat = beat(bar = heard),
            heard = heard?.let { SongHeardBar(environment = it, line = 0, bar = 0, isTab = true) },
            pending = pending,
            tabs = tabs,
        )
        assertEquals(BackingPlayState.Playing, stateOf(listOf(0, 1), heard = 0))
        assertEquals(BackingPlayState.Playing, stateOf(listOf(0, 1), heard = 1))
        assertEquals(BackingPlayState.Stopped, stateOf(listOf(0, 1), heard = 2))
        val pending = SongBackingSection(environments = emptyList(), firstBar = 0, tabs = listOf(0, 1))
        assertEquals(BackingPlayState.Starting, stateOf(listOf(0, 1), heard = 2, pending = pending))
        assertEquals(BackingPlayState.Playing, stateOf(listOf(2), heard = 2, pending = pending))
    }

    @Test
    fun `a tune’s chip stops only its own tune and never a grid counted alike`() {
        val heardTune = SongHeardBar(environment = 0, line = 0, bar = 0, isTune = true)
        fun stateOf(environments: List<Int>, tune: Int?) = songSectionPlayStateOf(
            environments = environments,
            isThisSong = true,
            isPlaying = true,
            heardBeat = beat(bar = 3),
            heard = heardTune,
            pending = null,
            tune = tune,
        )
        assertEquals(BackingPlayState.Playing, stateOf(emptyList(), tune = 0))
        assertEquals(BackingPlayState.Stopped, stateOf(emptyList(), tune = 1))
        assertEquals(BackingPlayState.Stopped, stateOf(listOf(0), tune = null))
    }
}
