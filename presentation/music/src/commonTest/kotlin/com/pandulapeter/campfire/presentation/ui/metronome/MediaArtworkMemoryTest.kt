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

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MediaArtworkMemoryTest {

    private val memory = MediaArtworkMemory()
    private val color = UserPreferences.ThemeColor.entries.first()

    @Test
    fun `a composition started again over the same song recalls the picture it showed`() {
        memory.keep(URL, color, "cover".encodeToByteArray())
        assertEquals("cover", memory.recall(URL, color)?.decodeToString())
    }

    @Test
    fun `another song or another logo color recalls nothing`() {
        memory.keep(URL, color, "cover".encodeToByteArray())
        assertNull(memory.recall("https://covers/b.jpg", color))
        assertNull(memory.recall(null, color))
        assertNull(memory.recall(URL, UserPreferences.ThemeColor.entries.last()))
    }

    @Test
    fun `nothing is recalled before a picture is known`() {
        assertNull(memory.recall(null, color))
    }

    private companion object {
        const val URL = "https://covers/a.jpg"
    }
}
