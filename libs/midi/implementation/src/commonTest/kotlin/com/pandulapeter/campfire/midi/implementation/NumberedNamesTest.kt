/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.midi.implementation

import kotlin.test.Test
import kotlin.test.assertEquals

class NumberedNamesTest {

    @Test
    fun `only names that repeat are numbered`() {
        assertEquals(listOf("Synth", "Korg", "Synth 2", "Synth 3"), listOf("Synth", "Korg", "Synth", "Synth").numberedWhereAlike())
    }

    @Test
    fun `a number never makes a name another output has`() {
        assertEquals(listOf("Synth", "Synth 3", "Synth 2"), listOf("Synth", "Synth", "Synth 2").numberedWhereAlike())
    }
}
