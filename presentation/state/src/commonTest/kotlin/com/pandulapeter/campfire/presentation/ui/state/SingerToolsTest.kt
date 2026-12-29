/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlin.test.Test
import kotlin.test.assertEquals

class SingerToolsTest {

    @Test
    fun `only singing takes the chords and leaves every tool as it was`() {
        val player = testPreferences().copy(isTunerEnabled = false)
        assertEquals(
            player.copy(areChordsEnabled = false, areChordDiagramsEnabled = false, isChordLibraryEnabled = false),
            player.withOnlySinging(isOnlySinging = true, playerTools = null),
        )
    }

    @Test
    fun `playing after all brings the chords back and the tools as the player had them`() {
        val player = testPreferences().copy(areScalesEnabled = false)
        val singer = player.withOnlySinging(isOnlySinging = true, playerTools = null)
            .copy(isMetronomeEnabled = false, isTunerEnabled = false, areScalesEnabled = true)
        assertEquals(player, singer.withOnlySinging(isOnlySinging = false, playerTools = player.singerTools))
    }

    @Test
    fun `playing after all leaves the tools alone where nobody knows what the player had`() {
        val singer = testPreferences().copy(areChordsEnabled = false, isMetronomeEnabled = false)
        assertEquals(singer.singerTools, singer.withOnlySinging(isOnlySinging = false, playerTools = null).singerTools)
    }
}
