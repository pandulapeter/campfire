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

import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroup
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroupHeader
import com.pandulapeter.campfire.presentation.ui.state.songs.SongGroups
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongRemovalTest {

    @Test
    fun `a song gone from the same list is a removal`() = assertTrue(listed("a", "c").isRemovalFrom(listed("a", "b", "c")))

    @Test
    fun `a filter or a search or a library still being read is not`() {
        assertFalse(listed("a").copy(filterKey = "tag").isRemovalFrom(listed("a", "b")))
        assertFalse(listed("a").copy(isLibraryRead = false).isRemovalFrom(listed("a", "b")))
        assertFalse(listed("a").copy(areLyricsAwaited = true).isRemovalFrom(listed("a", "b")))
    }

    @Test
    fun `the last song and a list with ticked songs leave to their own animations`() {
        assertFalse(listed().isRemovalFrom(listed("a")))
        assertFalse(listed("a").isRemovalFrom(listed("a", "b", header = SongGroupHeader.Selection)))
    }

    private fun listed(vararg names: String, header: SongGroupHeader? = null) = SongGroups(
        filterKey = "",
        orderKey = "",
        groups = listOf(SongGroup(header = header, songs = names.map(::song))),
        isLibraryRead = true,
        areRandomPicksAwaited = false,
        librarySongCount = names.size,
        filteredSongCount = names.size,
    )

    private fun song(name: String) = Song(
        fileName = "$name.cho",
        title = name,
        artist = "",
        key = null,
        transpose = 0,
        tags = emptyList(),
        languages = emptyList(),
        coverArtUrl = null,
        hasChords = true,
        canUpdateFileName = false,
        lastModified = 0,
        size = 0,
    )
}
