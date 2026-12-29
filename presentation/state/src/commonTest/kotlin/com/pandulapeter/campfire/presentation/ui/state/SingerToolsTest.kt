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

import com.pandulapeter.campfire.data.model.preferences.TunerSettings
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlin.test.Test
import kotlin.test.assertEquals

class SingerToolsTest {

    @Test
    fun `only singing takes the chords and leaves every tool switched as it was and has the tuner read every note`() {
        val player = testPreferences().copy(isTunerEnabled = false, tunerSettings = TunerSettings(referencePitch = 432))
        assertEquals(
            player.copy(
                areChordsEnabled = false,
                areChordDiagramsEnabled = false,
                isChordLibraryEnabled = false,
                tunerSettings = TunerSettings(mode = TunerSettings.Mode.CHROMATIC, referencePitch = 432),
            ),
            player.withOnlySinging(isOnlySinging = true, playerTools = null),
        )
    }

    @Test
    fun `playing after all brings the chords back and the tools as the player had them`() {
        val player = testPreferences().copy(areScalesEnabled = false)
        val singer = player.withOnlySinging(isOnlySinging = true, playerTools = null)
            .copy(isMetronomeEnabled = false, isTunerEnabled = false, areScalesEnabled = true)
        assertEquals(player, singer.withOnlySinging(isOnlySinging = false, playerTools = player.singerTools))
        val chromaticPlayer = player.copy(tunerSettings = TunerSettings(mode = TunerSettings.Mode.CHROMATIC))
        assertEquals(chromaticPlayer, singer.withOnlySinging(isOnlySinging = false, playerTools = chromaticPlayer.singerTools))
    }

    @Test
    fun `playing after all leaves the switches alone and listens for the strings where nobody knows what the player had`() {
        val singer = testPreferences().withOnlySinging(isOnlySinging = true, playerTools = null).copy(isMetronomeEnabled = false)
        assertEquals(SingerTools(isMetronomeEnabled = false), singer.withOnlySinging(isOnlySinging = false, playerTools = null).singerTools)
    }
}
