/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.setlistSongs

import kotlin.test.Test
import kotlin.test.assertEquals

class FirstShownRowTest {

    @Test
    fun `the list opens with the song before the one being read in sight`() {
        assertEquals(418, firstShownRow(420))
        assertEquals(0, firstShownRow(1))
        assertEquals(0, firstShownRow(0))
        assertEquals(0, firstShownRow(-1))
    }
}
