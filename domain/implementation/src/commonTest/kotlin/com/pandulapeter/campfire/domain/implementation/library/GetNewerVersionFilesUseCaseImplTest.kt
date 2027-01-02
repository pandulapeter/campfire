/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.library

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.library.NewerVersionFiles
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.implementation.SetlistRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongRepositoryStub
import com.pandulapeter.campfire.domain.implementation.testSetlist
import com.pandulapeter.campfire.domain.implementation.testSong
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
internal class GetNewerVersionFilesUseCaseImplTest {

    @Test
    fun `the files are named once the whole library is read`() = runTest {
        val songs = MutableStateFlow<DataState<List<Song>>>(DataState.Loading(emptyList()))
        val setlists = MutableStateFlow<DataState<List<Setlist>>>(DataState.Idle(listOf(testSetlist("old.setlist.json"), testSetlist("new.setlist.json").copy(needsNewerVersion = true))))
        val useCase = GetNewerVersionFilesUseCaseImpl(
            songRepository = object : SongRepositoryStub() {
                override val songs = songs
            },
            setlistRepository = object : SetlistRepositoryStub() {
                override val setlists = setlists
                override val newerFileNames = MutableStateFlow(setOf("unreadable.setlist.json"))
            },
        )
        val named = mutableListOf<NewerVersionFiles>()
        backgroundScope.launch { useCase().collect { named += it } }
        runCurrent()
        assertEquals(0, named.size)

        songs.value = DataState.Idle(listOf(testSong("old.cho"), testSong("new.cho").copy(needsNewerVersion = true)))
        runCurrent()

        assertEquals(listOf(NewerVersionFiles(unreadableSetlists = setOf("unreadable.setlist.json"), partlyRead = setOf("new.cho", "new.setlist.json"))), named)
    }
}
