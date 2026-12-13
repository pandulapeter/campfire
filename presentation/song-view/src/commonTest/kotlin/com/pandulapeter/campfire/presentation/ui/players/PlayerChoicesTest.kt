/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.players

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlayerChoicesTest {

    @Test
    fun `a line with no selector is for any instrument`() {
        assertTrue(isWrittenFor(written = null, choice = null))
        assertFalse(isWrittenFor(written = null, choice = "guitar"))
    }

    @Test
    fun `a selector is the choice of the instrument it names by any of its names`() {
        assertTrue(isWrittenFor(written = "guitar", choice = "guitar"))
        assertTrue(isWrittenFor(written = "piano", choice = "keyboard"))
        assertFalse(isWrittenFor(written = "guitar", choice = null))
    }

    @Test
    fun `a negated or unknown selector is no choice and names no instrument`() {
        assertFalse(isWrittenFor(written = "guitar!", choice = "guitar"))
        assertFalse(isWrittenFor(written = "guitar!", choice = null))
        assertFalse(isWrittenFor(written = "kazoo", choice = null))
        assertNull(instrumentWrittenFor("guitar!"))
        assertNull(instrumentWrittenFor("kazoo"))
        assertNull(instrumentWrittenFor("other"))
        assertEquals(UserPreferences.Instrument.UKULELE, instrumentWrittenFor("ukulele"))
    }
}
