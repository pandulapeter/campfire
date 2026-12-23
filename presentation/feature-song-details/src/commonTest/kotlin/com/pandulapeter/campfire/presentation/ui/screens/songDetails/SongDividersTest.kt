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
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SongDividersTest {

    @Test
    fun `a song at rest has no divider`() = assertNull(songDividerX(pageOffsetFraction = 0f, width = 800f, isRightToLeft = false))

    @Test
    fun `the divider comes in from the end on the way to the next song`() =
        assertEquals(600f, songDividerX(pageOffsetFraction = 0.25f, width = 800f, isRightToLeft = false))

    @Test
    fun `the divider comes in from the start on the way to the previous song`() =
        assertEquals(200f, songDividerX(pageOffsetFraction = -0.25f, width = 800f, isRightToLeft = false))

    @Test
    fun `the divider is mirrored where songs are read from the right`() =
        assertEquals(200f, songDividerX(pageOffsetFraction = 0.25f, width = 800f, isRightToLeft = true))
}
