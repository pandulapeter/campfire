/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings.midi

import com.pandulapeter.campfire.data.model.preferences.MidiDevice
import kotlin.test.Test
import kotlin.test.assertEquals

class MidiDeviceKindTest {

    @Test
    fun `the Korg preset brings its channel and takes it away again`() {
        val korg = MidiDevice(name = "Pa").withKind(MidiDevice.Kind.KORG_PA_SONG_BOOK)
        assertEquals(15, korg.channel)
        assertEquals(0, korg.withKind(MidiDevice.Kind.PROGRAM).channel)
    }

    @Test
    fun `a channel the player picked stays whatever the preset`() {
        val korg = MidiDevice(name = "Pa", channel = 3).withKind(MidiDevice.Kind.KORG_PA_SONG_BOOK)
        assertEquals(3, korg.channel)
        assertEquals(3, korg.withKind(MidiDevice.Kind.BANK_AND_PROGRAM).channel)
    }
}
