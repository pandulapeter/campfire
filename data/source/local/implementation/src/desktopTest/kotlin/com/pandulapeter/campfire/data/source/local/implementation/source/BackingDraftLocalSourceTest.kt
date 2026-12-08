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
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.JvmFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackingDraftLocalSourceTest {

    private val root: File = Files.createTempDirectory("campfire-backing-draft").toFile()
    private val fileStorage = JvmFileStorage(root)
    private val localSource = BackingDraftLocalSourceImpl(fileStorage, Logger.Standard)

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun `no file is no draft`() = runBlocking {
        assertNull(localSource.loadBackingDraft())
    }

    @Test
    fun `a saved draft is read back as it was written`() = runBlocking {
        val draft = "{key: G}\n{tempo: 96}\n{start_of_grid: label=\"Verse\"}\n| G . . . |\n{end_of_grid}\n"

        localSource.saveBackingDraft(draft)

        assertEquals(draft, localSource.loadBackingDraft())
    }

    @Test
    fun `a blank file is no draft and saving none removes it`() = runBlocking {
        localSource.saveBackingDraft(" \n")
        assertNull(localSource.loadBackingDraft())

        localSource.saveBackingDraft(null)

        assertTrue(fileStorage.listNames(StorageDirectory.PREFERENCES).isEmpty())
    }

    @Test
    fun `the draft is kept next to the preferences and never in the library`() = runBlocking {
        localSource.saveBackingDraft("{tempo: 120}\n")

        assertEquals(1, fileStorage.listNames(StorageDirectory.PREFERENCES).size)
        StorageDirectory.entries.filter { it != StorageDirectory.PREFERENCES }.forEach { directory ->
            assertTrue(fileStorage.listNames(directory).isEmpty(), "$directory")
        }
    }
}
