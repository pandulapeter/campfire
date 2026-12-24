/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.deletion

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.library.LibraryFileSizes
import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.implementation.FakeRecentlyDeletedRepository
import com.pandulapeter.campfire.domain.implementation.ImageRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongRepositoryStub
import com.pandulapeter.campfire.domain.implementation.testSong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class GetRecentlyDeletedUseCaseImplTest {

    @Test
    fun `the size counts a picture two deletions share once and one the library still shows not at all`() = runTest {
        val recentlyDeleted = FakeRecentlyDeletedRepository()
        recentlyDeleted.addSong(song("a.cho", SHARED, SHOWN))
        recentlyDeleted.addSong(song("b.cho", SHARED))
        val getRecentlyDeleted = GetRecentlyDeletedUseCaseImpl(
            recentlyDeletedRepository = recentlyDeleted,
            songRepository = object : SongRepositoryStub() {
                override val songs = MutableStateFlow<DataState<List<Song>>>(DataState.Idle(listOf(testSong("c.cho").copy(imageNames = setOf(SHOWN)))))
            },
            imageRepository = object : ImageRepositoryStub() {
                override val librarySizes = MutableStateFlow<LibraryFileSizes?>(
                    LibraryFileSizes(picturesSize = 500, attachmentsSize = 0, fileSizes = mapOf(SHARED to 1_000, SHOWN to 500)),
                )
            },
        )

        val items = getRecentlyDeleted().first()

        assertEquals(listOf("b.cho", "a.cho"), items.entries.map { it.title })
        assertEquals(1_020, items.size)
    }

    private fun song(fileName: String, vararg pictures: String) = DeletedSong(
        fileName = fileName,
        text = pictures.joinToString("\n") { "{image: src=$it}" },
        setlists = emptyList(),
        overrides = SongOverrides(),
    )

    private companion object {
        const val SHARED = "0123456789abcdef.png"
        const val SHOWN = "fedcba9876543210.png"
    }
}
