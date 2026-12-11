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

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.model.library.LibraryFileSizes
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.library.ScreenData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LibrarySummaryTest {

    private val fileSizes = LibraryFileSizes(picturesSize = 1_000, attachmentsSize = 0)

    @Test
    fun `a library with styles counts them and adds their size`() {
        val summary = librarySummaryOf(library(song("a.cho", 100)), fileSizes, DataState.Idle(listOf(style("x.style", 20), style("y.style", 30))))

        assertEquals(2, summary?.styleCount)
        assertEquals(50L, summary?.stylesSize)
        assertEquals(1_150L, summary?.size)
    }

    @Test
    fun `a library of styles alone is counted`() {
        val summary = librarySummaryOf(library(), fileSizes, DataState.Idle(listOf(style("x.style", 20))))

        assertEquals(0, summary?.songCount)
        assertEquals(1, summary?.styleCount)
        assertEquals(false, summary?.isEmpty)
    }

    @Test
    fun `nothing is counted until the styles have been read`() {
        assertNull(librarySummaryOf(library(song("a.cho", 100)), fileSizes, DataState.Loading(null)))
    }

    @Test
    fun `styles that could not be read count as none`() {
        val summary = librarySummaryOf(library(song("a.cho", 100)), fileSizes, DataState.Failure(null))

        assertEquals(1, summary?.songCount)
        assertEquals(0, summary?.styleCount)
        assertEquals(1_100L, summary?.size)
    }

    @Test
    fun `a rescan of the styles keeps counting what was read before`() {
        assertEquals(1, librarySummaryOf(library(), fileSizes, DataState.Loading(listOf(style("x.style", 20))))?.styleCount)
    }

    @Test
    fun `a library with an unreadable part is not counted whatever its styles`() {
        assertNull(librarySummaryOf(library(song("a.cho", 100), isWholeLibrary = false), fileSizes, DataState.Idle(emptyList())))
    }

    private fun library(vararg songs: Song, isWholeLibrary: Boolean = true): DataState<ScreenData> = DataState.Idle(
        ScreenData(
            setlists = emptyList(),
            songs = songs.toList(),
            songSections = emptyList(),
            tags = emptyList(),
            languages = emptyList(),
            unfilteredSongs = songs.toList(),
            isWholeLibrary = isWholeLibrary,
        ),
    )

    private fun song(fileName: String, size: Long) = Song(
        fileName = fileName, title = fileName, artist = "", key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
        coverArtUrl = null, hasChords = true, canUpdateFileName = false, lastModified = 0, size = size,
    )

    private fun style(fileName: String, size: Long) = LibraryStyle(fileName = fileName, name = fileName, text = "", size = size)
}
