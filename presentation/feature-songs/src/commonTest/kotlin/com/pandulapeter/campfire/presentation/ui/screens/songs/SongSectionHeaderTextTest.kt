/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songs

import com.pandulapeter.campfire.domain.api.library.SongSection
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroupHeader
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongSectionHeaderTextTest {

    @Test
    fun `only a header naming an artist is marked by the search`() {
        assertTrue(SongGroupHeader.Section(SongSection.Header.Artist(name = "Queen", initial = 'Q', key = "queen")).isSearched())
        assertFalse(SongGroupHeader.Section(SongSection.Header.Artist(name = "", initial = null, key = "")).isSearched())
        assertFalse(SongGroupHeader.Section(SongSection.Header.Letter('A')).isSearched())
        assertFalse(SongGroupHeader.Section(SongSection.Header.Symbols).isSearched())
        assertFalse(SongGroupHeader.Selection.isSearched())
        assertFalse(SongGroupHeader.RandomPicks.isSearched())
    }
}
