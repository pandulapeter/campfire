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

import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.presentation.ui.components.WindowSize
import kotlin.test.Test
import kotlin.test.assertEquals

class ShownSongLayoutTest {

    @Test
    fun `an automatic layout is one column on a phone held upright and pages on an unfolded one`() {
        assertEquals(SongLayout.CONTINUOUS, automaticIn(width = 360))
        assertEquals(SongLayout.CONTINUOUS, automaticIn(width = 599))
        assertEquals(SongLayout.PAGES, automaticIn(width = 600))
        assertEquals(SongLayout.PAGES, automaticIn(width = 680))
        assertEquals(SongLayout.PAGES, automaticIn(width = 1_280))
    }

    @Test
    fun `a layout picked by hand is the same in every window`() = WindowSize.entries.forEach { windowSize ->
        assertEquals(SongLayout.PAGES, SongLayout.PAGES.shownIn(windowSize))
        assertEquals(SongLayout.CONTINUOUS, SongLayout.CONTINUOUS.shownIn(windowSize))
    }

    private fun automaticIn(width: Int) = SongLayout.AUTOMATIC.shownIn(WindowSize.fromWidth(width.dp))
}
