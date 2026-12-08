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
import com.pandulapeter.campfire.data.model.groove.Groove
import com.pandulapeter.campfire.data.model.library.LibraryFileSizes
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.library.ScreenData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LibrarySummaryTest {

    private val fileSizes = LibraryFileSizes(picturesSize = 1_000, attachmentsSize = 0)

    @Test
    fun `a library with grooves counts them and adds their size`() {
        val summary = librarySummaryOf(library(song("a.cho", 100)), fileSizes, DataState.Idle(listOf(groove("x.groove", 20), groove("y.groove", 30))))

        assertEquals(2, summary?.grooveCount)
        assertEquals(50L, summary?.groovesSize)
        assertEquals(1_150L, summary?.size)
    }

    @Test
    fun `a library of grooves alone is counted`() {
        val summary = librarySummaryOf(library(), fileSizes, DataState.Idle(listOf(groove("x.groove", 20))))

        assertEquals(0, summary?.songCount)
        assertEquals(1, summary?.grooveCount)
        assertEquals(false, summary?.isEmpty)
    }

    @Test
    fun `nothing is counted until the grooves have been read`() {
        assertNull(librarySummaryOf(library(song("a.cho", 100)), fileSizes, DataState.Loading(null)))
    }

    @Test
    fun `grooves that could not be read count as none`() {
        val summary = librarySummaryOf(library(song("a.cho", 100)), fileSizes, DataState.Failure(null))

        assertEquals(1, summary?.songCount)
        assertEquals(0, summary?.grooveCount)
        assertEquals(1_100L, summary?.size)
    }

    @Test
    fun `a rescan of the grooves keeps counting what was read before`() {
        assertEquals(1, librarySummaryOf(library(), fileSizes, DataState.Loading(listOf(groove("x.groove", 20))))?.grooveCount)
    }

    @Test
    fun `a library with an unreadable part is not counted whatever its grooves`() {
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

    private fun groove(fileName: String, size: Long) = Groove(fileName = fileName, name = fileName, text = "", size = size)
}
