/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.songs

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.library.ScreenData
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SongSelectionTest {

    private val library = listOf(song("a"), song("b"))

    @Test
    fun `a ticked song missing from a whole library is unticked`() = runTest {
        val screenData = MutableStateFlow(screenDataOf(library))
        val selection = selectionOf(screenData, "a", "gone")
        runCurrent()

        assertEquals(setOf("a.cho"), selection.selectedSongFileNames)
    }

    @Test
    fun `an emission of the same library under another filter keeps the selection`() = runTest {
        val screenData = MutableStateFlow(screenDataOf(library))
        val selection = selectionOf(screenData, "a", "b")
        runCurrent()
        screenData.value = screenDataOf(library, songs = listOf(library.first()))
        runCurrent()

        assertEquals(setOf("a.cho", "b.cho"), selection.selectedSongFileNames)
    }

    @Test
    fun `a song ticked between two emissions of the same library is still checked`() = runTest {
        val screenData = MutableStateFlow(screenDataOf(library))
        val selection = selectionOf(screenData, "a")
        runCurrent()
        selection.toggle("gone.cho")
        screenData.value = screenDataOf(library, songs = listOf(library.first()))
        runCurrent()

        assertEquals(setOf("a.cho"), selection.selectedSongFileNames)
    }

    @Test
    fun `a library not read whole prunes nothing`() = runTest {
        val screenData = MutableStateFlow(screenDataOf(library, isWholeLibrary = false))
        val selection = selectionOf(screenData, "a", "gone")
        runCurrent()

        assertEquals(setOf("a.cho", "gone.cho"), selection.selectedSongFileNames)
    }

    @Test
    fun `the selection is listed in the order the songs are sorted in - whatever order it was ticked in`() {
        val sorted = listOf(song("c"), song("a"), song("b"))

        assertEquals(listOf("c.cho", "a.cho"), setOf("a.cho", "c.cho").inListOrder(sorted))
    }

    @Test
    fun `a ticked song the sorted list does not hold comes after the listed ones`() {
        val sorted = listOf(song("b"), song("a"))

        assertEquals(listOf("b.cho", "a.cho", "hidden.cho"), setOf("hidden.cho", "a.cho", "b.cho").inListOrder(sorted))
    }

    @Test
    fun `a ticked song that a write takes off the list is unticked and the mode stays on`() = runTest {
        val groups = MutableStateFlow(groupsOf("a", "b", "c"))
        val selection = selectionOf(MutableStateFlow(screenDataOf(library + song("c"))), "a", "b", songGroups = groups)
        runCurrent()
        groups.value = groupsOf("b", "c")
        runCurrent()
        assertEquals(setOf("b.cho"), selection.selectedSongFileNames)

        groups.value = groupsOf("c")
        runCurrent()
        assertEquals(emptySet(), selection.selectedSongFileNames, "The mode stays on with nothing ticked")

        groups.value = groupsOf("a", "b", "c")
        runCurrent()
        assertEquals(emptySet(), selection.selectedSongFileNames, "A song listed again is not ticked again")
    }

    @Test
    fun `a change of the filter or the sorting or the search unticks nothing - nor does a write after it`() = runTest {
        val groups = MutableStateFlow(groupsOf("a", "b"))
        val selection = selectionOf(MutableStateFlow(screenDataOf(library)), "a", "b", songGroups = groups)
        runCurrent()
        groups.value = groupsOf("b", "c", filterKey = "another")
        runCurrent()
        assertEquals(setOf("a.cho", "b.cho"), selection.selectedSongFileNames)

        groups.value = groupsOf("b", filterKey = "another")
        runCurrent()
        assertEquals(setOf("a.cho", "b.cho"), selection.selectedSongFileNames)
    }

    @Test
    fun `a library still being read unticks nothing it has not reached`() = runTest {
        val groups = MutableStateFlow(groupsOf("a", "b"))
        val selection = selectionOf(MutableStateFlow(screenDataOf(library)), "a", "b", songGroups = groups)
        runCurrent()
        groups.value = groupsOf("a", isLibraryRead = false)
        runCurrent()
        groups.value = groupsOf("a", "b")
        runCurrent()

        assertEquals(setOf("a.cho", "b.cho"), selection.selectedSongFileNames)
    }

    private fun TestScope.selectionOf(
        screenData: StateFlow<DataState<ScreenData>>,
        vararg names: String,
        songGroups: StateFlow<SongGroups> = MutableStateFlow(groupsOf()),
    ) = SongSelection(
        scope = backgroundScope,
        backStack = listOf(CampfireDestination.Songs),
        screenData = screenData,
        songGroups = songGroups,
    ).apply {
        start(names.first() + ".cho")
        names.drop(1).forEach { toggle("$it.cho") }
    }

    private fun groupsOf(vararg names: String, filterKey: String = "", isLibraryRead: Boolean = true) = SongGroups(
        filterKey = filterKey,
        orderKey = "",
        groups = listOf(SongGroup(header = null, songs = names.map { song(it) })),
        isLibraryRead = isLibraryRead,
        areRandomPicksAwaited = false,
        librarySongCount = names.size,
        filteredSongCount = names.size,
    )

    private fun screenDataOf(
        unfilteredSongs: List<Song>,
        songs: List<Song> = unfilteredSongs,
        isWholeLibrary: Boolean = true,
    ): DataState<ScreenData> = DataState.Idle(
        ScreenData(
            setlists = emptyList(),
            songs = songs,
            songSections = emptyList(),
            tags = emptyList(),
            languages = emptyList(),
            unfilteredSongs = unfilteredSongs,
            isWholeLibrary = isWholeLibrary,
        ),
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
