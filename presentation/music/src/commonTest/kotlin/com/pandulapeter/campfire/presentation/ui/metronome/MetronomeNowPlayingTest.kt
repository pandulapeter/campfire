/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import kotlin.test.Test
import kotlin.test.assertEquals

class MetronomeNowPlayingTest {

    private val click = MetronomePattern(bpm = 120)
    private val backing = click.copy(accompaniment = Accompaniment(tracks = emptyList(), bars = 1, countInBars = 1))

    private fun nowPlayingOf(pattern: MetronomePattern?, songTitle: String? = null, songArtist: String? = null) = metronomeNowPlayingOf(
        pattern = pattern,
        songTitle = songTitle,
        songArtist = songArtist,
        tempoAndMeter = pattern?.let { "120 BPM · 4/4" },
        metronomeTitle = "Metronome",
        backingTitle = "Backing track",
    )

    @Test
    fun `the clicks alone are the tempo by the metronome`() =
        assertEquals(MetronomeNowPlaying(title = "120 BPM · 4/4", artist = "Metronome", isBacking = false), nowPlayingOf(click))

    @Test
    fun `a backing is named as what plays the tempo with its clicks on or off`() {
        assertEquals(MetronomeNowPlaying(title = "120 BPM · 4/4", artist = "Backing track", isBacking = true), nowPlayingOf(backing))
        assertEquals(MetronomeNowPlaying(title = "120 BPM · 4/4", artist = "Backing track", isBacking = true), nowPlayingOf(backing.copy(isClickSounding = false)))
    }

    @Test
    fun `a song is named by its artist`() =
        assertEquals(MetronomeNowPlaying(title = "Song", artist = "The Band", isBacking = true), nowPlayingOf(backing, songTitle = "Song", songArtist = "The Band"))

    @Test
    fun `a song with no artist is named by what plays it`() {
        assertEquals(MetronomeNowPlaying(title = "Song", artist = "Backing track", isBacking = true), nowPlayingOf(backing, songTitle = "Song", songArtist = ""))
        assertEquals(MetronomeNowPlaying(title = "Song", artist = "Metronome", isBacking = false), nowPlayingOf(click, songTitle = "Song", songArtist = " "))
    }

    @Test
    fun `the backing of a song still starting or paused is named by its song before anything is heard`() {
        assertEquals(MetronomeNowPlaying(title = "Song", artist = "The Band", isBacking = true), nowPlayingOf(null, songTitle = "Song", songArtist = "The Band"))
        assertEquals(MetronomeNowPlaying(title = "Song", artist = "Backing track", isBacking = true), nowPlayingOf(null, songTitle = "Song"))
        assertEquals(MetronomeNowPlaying(title = "Backing track", artist = "Backing track", isBacking = true), nowPlayingOf(null))
    }
}
