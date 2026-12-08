/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.groove.StoredSongBacking
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.JvmFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.isInDeviceBackup
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class SongBackingLocalSourceTest {

    private val root: File = Files.createTempDirectory("campfire-song-backing").toFile()
    private val fileStorage = JvmFileStorage(root)
    private val localSource = SongBackingLocalSourceImpl(fileStorage, Logger.Standard)
    private val stored = StoredSongBacking(
        fileName = "song.cho",
        fileText = "{title: Song}\n{start_of_chorus}\nWords\n{end_of_chorus}\n",
        openedText = "{title: Song}\n\n{start_of_grid: Verse}\n| . | . | . | . |\n{end_of_grid}\n\n{start_of_chorus}\nWords\n{end_of_chorus}\n",
        text = "{title: Song}\n\n{start_of_grid: Verse}\n| G | C | D | G |\n{end_of_grid}\n\n{start_of_chorus}\nWords\n{end_of_chorus}\n",
    )

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun `no file is no working text`() = runBlocking {
        assertNull(localSource.loadSongBacking())
    }

    @Test
    fun `a saved working text is read back with its song and the texts it opened with`() = runBlocking {
        localSource.saveSongBacking(stored)

        assertEquals(stored, localSource.loadSongBacking())
    }

    @Test
    fun `saving none removes it and an unreadable file is none`() = runBlocking {
        localSource.saveSongBacking(stored)
        localSource.saveSongBacking(null)
        assertNull(localSource.loadSongBacking())

        localSource.saveSongBacking(stored)
        val name = fileStorage.listNames(StorageDirectory.PREFERENCES).single()
        fileStorage.writeText(StorageDirectory.PREFERENCES, name, "{not json")
        assertNull(localSource.loadSongBacking())
    }

    @Test
    fun `the working text stays out of the device backup`() = runBlocking {
        localSource.saveSongBacking(stored)

        assertFalse(isInDeviceBackup(StorageDirectory.PREFERENCES, fileStorage.listNames(StorageDirectory.PREFERENCES).single()))
    }
}
