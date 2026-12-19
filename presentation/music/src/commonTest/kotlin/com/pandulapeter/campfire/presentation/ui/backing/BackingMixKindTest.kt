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

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.data.model.preferences.BackingChannel
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class BackingMixKindTest {

    @Test
    fun `a kind never set plays at 80 percent and the melody at full volume`() = BackingMixKind.entries.forEach { kind ->
        assertEquals(if (kind == BackingMixKind.MELODY) 1f else 0.8f, BackingMixer().levelOf(kind), kind.id)
    }

    @Test
    fun `a kind turned up to full volume is kept and one back at its default is not`() {
        val full = BackingMixer().withChannel(BackingMixKind.DRUMS) { copy(volume = 1f) }
        assertEquals(mapOf("drums" to BackingChannel(volume = 1f)), full.channels)
        assertEquals(BackingMixer(), full.withChannel(BackingMixKind.DRUMS) { copy(volume = 0.8f) })
    }

    @Test
    fun `only the tabs and the melody are parts the song writes out and every instrument of a style is the band’s`() {
        assertEquals(setOf(BackingMixKind.TAB, BackingMixKind.MELODY), BackingMixKind.entries.filter { it.isWrittenInSong }.toSet())
        BackingInstrument.entries.forEach { instrument -> assertFalse(BackingMixKind.of(instrument).isWrittenInSong, instrument.name) }
    }
}
