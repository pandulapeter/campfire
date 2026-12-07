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

class MetronomeNotificationTitleTest {

    private val click = MetronomePattern(bpm = 120)
    private val backing = click.copy(accompaniment = Accompaniment(tracks = emptyList(), bars = 1, countInBars = 1))

    private fun titleOf(pattern: MetronomePattern, songTitle: String? = null) = metronomeNotificationTitleOf(
        pattern = pattern,
        songTitle = songTitle,
        metronomeTitle = "Metronome",
        backingTitle = "Backing track",
    )

    @Test
    fun `the clicks alone are the metronome`() = assertEquals("Metronome", titleOf(click))

    @Test
    fun `a backing is named with its clicks on or off`() {
        assertEquals("Backing track", titleOf(backing))
        assertEquals("Backing track", titleOf(backing.copy(isClickSounding = false)))
    }

    @Test
    fun `a song names the click played for it`() = assertEquals("Song", titleOf(click, songTitle = "Song"))
}
