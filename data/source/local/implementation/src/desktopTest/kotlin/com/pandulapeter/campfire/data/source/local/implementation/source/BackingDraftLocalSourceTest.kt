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
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.data.model.style.StoredBackingDraft
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.JvmFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.isInDeviceBackup
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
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
        val draft = StoredBackingDraft(text = "{key: G}\n{tempo: 96}\n{start_of_grid: label=\"Verse\"}\n| G . . . |\n{end_of_grid}\n", origin = null)

        localSource.saveBackingDraft(draft)

        assertEquals(draft, localSource.loadBackingDraft())
    }

    @Test
    fun `a library style’s origin is read back with the text its file held`() = runBlocking {
        val draft = StoredBackingDraft(text = "{tempo: 96}\n", origin = StyleOrigin.Library(fileName = "folk (2).style", text = "{x_campfire_start_of_style: label=\"Folk\"}\n"))

        localSource.saveBackingDraft(draft)

        assertEquals(draft, localSource.loadBackingDraft())
    }

    @Test
    fun `a built-in’s origin is replaced by none when the draft is saved without one`() = runBlocking {
        localSource.saveBackingDraft(StoredBackingDraft(text = "{tempo: 96}\n", origin = StyleOrigin.BuiltIn("rock")))
        assertEquals(StyleOrigin.BuiltIn("rock"), localSource.loadBackingDraft()?.origin)

        localSource.saveBackingDraft(StoredBackingDraft(text = "{tempo: 96}\n", origin = null))

        assertEquals(StoredBackingDraft(text = "{tempo: 96}\n", origin = null), localSource.loadBackingDraft())
    }

    @Test
    fun `the origins of the sections’ styles are read back with the song’s and without it`() = runBlocking {
        val styles = mapOf("Funk" to StyleOrigin.BuiltIn("funk"), "Mine" to StyleOrigin.Library(fileName = "mine.style", text = "{x_campfire_start_of_style: label=\"Mine\"}\n"))
        val draft = StoredBackingDraft(text = "{tempo: 96}\n", origin = StyleOrigin.BuiltIn("rock"), styleOrigins = styles)
        localSource.saveBackingDraft(draft)
        assertEquals(draft, localSource.loadBackingDraft())

        localSource.saveBackingDraft(draft.copy(origin = null))
        assertEquals(draft.copy(origin = null), localSource.loadBackingDraft())
    }

    @Test
    fun `the volumes of the tracks are read back with no origin kept beside them`() = runBlocking {
        val draft = StoredBackingDraft(text = "{tempo: 96}\n", origin = null, trackVolumes = mapOf("Folk" to listOf(1f, 0.25f)))
        localSource.saveBackingDraft(draft)
        assertEquals(draft, localSource.loadBackingDraft())

        localSource.saveBackingDraft(draft.copy(trackVolumes = emptyMap()))
        assertEquals(draft.copy(trackVolumes = emptyMap()), localSource.loadBackingDraft())
    }

    @Test
    fun `the chart last taken is read back with no origin kept beside it`() = runBlocking {
        val draft = StoredBackingDraft(text = "{tempo: 96}\n", origin = null, takenChart = "{tempo: 96}\n{start_of_grid}\n| G . . . |\n{end_of_grid}\n")
        localSource.saveBackingDraft(draft)
        assertEquals(draft, localSource.loadBackingDraft())
    }

    @Test
    fun `an unreadable origin costs only the origin`() = runBlocking {
        localSource.saveBackingDraft(StoredBackingDraft(text = "{tempo: 96}\n", origin = StyleOrigin.BuiltIn("rock")))
        val originName = fileStorage.listNames(StorageDirectory.PREFERENCES).single { it.endsWith(".json") }
        fileStorage.writeText(StorageDirectory.PREFERENCES, originName, "{not json")

        assertEquals(StoredBackingDraft(text = "{tempo: 96}\n", origin = null), localSource.loadBackingDraft())
    }

    @Test
    fun `a draft that cannot be read is set aside out of the backup and the next one is saved where it was`() = runBlocking {
        localSource.saveBackingDraft(StoredBackingDraft(text = "{tempo: 96}\n", origin = null))
        val unreadable = BackingDraftLocalSourceImpl(storageFailingToRead(fileStorage), Logger.Standard)

        assertNull(unreadable.loadBackingDraft())
        unreadable.saveBackingDraft(StoredBackingDraft(text = "{tempo: 120}\n", origin = null))

        assertEquals("{tempo: 120}\n", localSource.loadBackingDraft()?.text)
        val setAside = fileStorage.listNames(StorageDirectory.PREFERENCES).single { it.endsWith(".bad") }
        assertEquals("{tempo: 96}\n", fileStorage.readText(StorageDirectory.PREFERENCES, setAside))
        assertFalse(isInDeviceBackup(StorageDirectory.PREFERENCES, setAside))
    }

    @Test
    fun `a draft that can be neither read nor set aside is not taken for none`() = runBlocking<Unit> {
        localSource.saveBackingDraft(StoredBackingDraft(text = "{tempo: 96}\n", origin = null))
        val stuckStorage = object : FileStorage by storageFailingToRead(fileStorage) {
            override suspend fun moveInto(from: StorageDirectory, fromName: String, to: StorageDirectory, toName: String) =
                throw LibraryStorageException("Unmovable.")
        }

        assertFailsWith<LibraryStorageException> { BackingDraftLocalSourceImpl(stuckStorage, Logger.Standard).loadBackingDraft() }
        assertEquals("{tempo: 96}\n", localSource.loadBackingDraft()?.text)
    }

    /** [storage] with every read of a draft's text failing, as a file the device cannot read does. */
    private fun storageFailingToRead(storage: FileStorage) = object : FileStorage by storage {
        override suspend fun readText(directory: StorageDirectory, name: String) =
            if (name.endsWith(".cho")) throw LibraryStorageException("Unreadable.") else storage.readText(directory, name)
    }

    @Test
    fun `a blank file is no draft and saving none removes it`() = runBlocking {
        localSource.saveBackingDraft(StoredBackingDraft(text = " \n", origin = null))
        assertNull(localSource.loadBackingDraft())

        localSource.saveBackingDraft(null)

        assertTrue(fileStorage.listNames(StorageDirectory.PREFERENCES).isEmpty())
    }

    @Test
    fun `the draft and its origin are kept next to the preferences and never in the library`() = runBlocking {
        localSource.saveBackingDraft(StoredBackingDraft(text = "{tempo: 120}\n", origin = StyleOrigin.BuiltIn("rock")))

        assertEquals(2, fileStorage.listNames(StorageDirectory.PREFERENCES).size)
        StorageDirectory.entries.filter { it != StorageDirectory.PREFERENCES }.forEach { directory ->
            assertTrue(fileStorage.listNames(directory).isEmpty(), "$directory")
        }
    }
}
