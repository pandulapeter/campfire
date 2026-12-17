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

import androidx.lifecycle.SavedStateHandle
import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.song.SongLanguage
import com.pandulapeter.campfire.data.model.song.Tag
import com.pandulapeter.campfire.domain.api.library.ScreenData
import com.pandulapeter.campfire.presentation.ui.search.SongSearchSnapshot
import com.pandulapeter.campfire.presentation.ui.state.LibraryState
import com.pandulapeter.campfire.presentation.ui.state.SavedStateStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class SongPickerStateTest {

    @Test
    fun `no tags and no language are dropped from the picker once no song is without one`() = runTest {
        val screenData = MutableStateFlow<DataState<ScreenData>>(DataState.Idle(screenDataOf(isEverySongLabelled = false)))
        val state = SongPickerState(
            scope = backgroundScope,
            savedStateStore = SavedStateStore(SavedStateHandle(), backgroundScope),
            indexedSongs = MutableStateFlow(
                LibraryState.IndexedSongs(sections = emptyList(), search = SongSearchSnapshot.Empty, filterKey = "", orderKey = "", sorted = emptyList(), isLibraryRead = true),
            ),
            screenData = screenData,
        )
        listOf(Tag.NONE, "Rock").forEach(state::toggleSongPickerTag)
        listOf(SongLanguage.UNKNOWN, "en").forEach(state::toggleSongPickerLanguage)
        runCurrent()
        assertEquals(setOf(Tag.NONE, "rock"), state.songPickerSelectedTags.value)

        screenData.value = DataState.Idle(screenDataOf(isEverySongLabelled = true))
        runCurrent()
        assertEquals(setOf("rock"), state.songPickerSelectedTags.value)
        assertEquals(setOf("en"), state.songPickerSelectedLanguages.value)
    }

    private fun screenDataOf(isEverySongLabelled: Boolean) = ScreenData(
        setlists = emptyList(),
        songs = emptyList(),
        songSections = emptyList(),
        tags = emptyList(),
        languages = emptyList(),
        libraryTags = listOf(Tag("Rock", 1), Tag(Tag.NONE, 1)).filterNot { isEverySongLabelled && it.isNone },
        libraryLanguages = listOf(SongLanguage("en", 1), SongLanguage(SongLanguage.UNKNOWN, 1)).filterNot { isEverySongLabelled && it.isNone },
        unfilteredSongs = emptyList(),
    )
}
