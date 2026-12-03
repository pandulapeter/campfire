/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.importing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SongFileReferenceTest {

    @Test
    fun `a file is found at one place however its folder and its name are written`() {
        val key = assertNotNull(songFilePathKey("/x/A", "cover.jpg"))

        assertEquals(key, songFilePathKey("/x/A/", "./COVER.jpg"))
    }

    @Test
    fun `a path climbing out of a folder leads to the file of the other folder`() {
        val key = assertNotNull(songFilePathKey("/x/B", "c.png"))

        assertEquals(key, songFilePathKey("/x/A", "..\\B\\c.png"))
    }

    @Test
    fun `a path above the root and an absolute one and an address lead nowhere`() {
        assertNull(songFilePathKey("/x", "../../../c.png"))
        assertNull(songFilePathKey("/x", "/etc/c.png"))
        assertNull(songFilePathKey("/x", "C:\\c.png"))
        assertNull(songFilePathKey("/x", "https://a/c.png"))
    }
}
