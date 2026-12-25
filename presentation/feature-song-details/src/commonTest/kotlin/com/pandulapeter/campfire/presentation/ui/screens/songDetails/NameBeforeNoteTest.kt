/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NameBeforeNoteTest {

    @Test
    fun `a name that fits is drawn however short it is`() {
        assertTrue(hasRoomForName(room = 12, nameWidth = 12, minWidth = 36, noteWidth = 80))
    }

    @Test
    fun `a name cut short is drawn while a few letters are left of it`() {
        assertTrue(hasRoomForName(room = 36, nameWidth = 200, minWidth = 36, noteWidth = 80))
        assertFalse(hasRoomForName(room = 35, nameWidth = 200, minWidth = 36, noteWidth = 80))
    }

    @Test
    fun `a name with no note beside it is drawn whatever is left of it`() {
        assertTrue(hasRoomForName(room = 20, nameWidth = 200, minWidth = 36, noteWidth = 0))
    }
}
