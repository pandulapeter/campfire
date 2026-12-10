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
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.implementation.InMemoryFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.FileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** A groove's file is named by its style's name, numbered beside a taken one, and follows a new name. */
class GrooveLocalSourceImplTest {

    private val storage = InMemoryFileStorage()
    private val localSource = GrooveLocalSourceImpl(storage, Logger.Standard)

    @Test
    fun `a new groove is named by its style and numbered beside a taken name`() = runTest {
        val first = localSource.createGroove(groove("Folk Strum"))
        val second = localSource.createGroove(groove("Folk strum"))

        assertEquals("folk_strum.groove", first.fileName)
        assertEquals("Folk Strum", first.name)
        assertEquals("folk_strum_2.groove", second.fileName)
        assertEquals(groove("Folk Strum"), storage.readText(StorageDirectory.GROOVES, "folk_strum.groove"))
        assertEquals(setOf("folk_strum.groove", "folk_strum_2.groove"), localSource.loadGrooves().map { it.fileName }.toSet())
    }

    @Test
    fun `only groove files are listed and one holding no style is listed by its file name`() = runTest {
        storage.writeText(StorageDirectory.GROOVES, "notes.txt", "Not a groove")
        storage.writeText(StorageDirectory.GROOVES, "._folk.groove", groove("Hidden"))
        storage.writeText(StorageDirectory.GROOVES, "empty.groove", "")

        assertEquals(listOf("empty"), localSource.loadGrooves().map { it.name })
    }

    @Test
    fun `a groove that cannot be read is left out and the rest are listed`() = runTest {
        storage.writeText(StorageDirectory.GROOVES, "folk.groove", groove("Folk"))
        storage.writeText(StorageDirectory.GROOVES, "broken.groove", groove("Broken"))
        storage.writeText(StorageDirectory.GROOVES, "waltz.groove", groove("Waltz"))
        val failingStorage = object : FileStorage by storage {
            override suspend fun readText(directory: StorageDirectory, name: String) =
                if (name == "broken.groove") throw LibraryStorageException("Unreadable.") else storage.readText(directory, name)

            override suspend fun readTexts(directory: StorageDirectory, names: List<String>) = super.readTexts(directory, names)
        }

        val grooves = GrooveLocalSourceImpl(failingStorage, Logger.Standard).loadGrooves()

        assertEquals(setOf("Folk", "Waltz"), grooves.map { it.name }.toSet())
    }

    @Test
    fun `a rename moves the file to the name the new style name gives`() = runTest {
        val created = localSource.createGroove(groove("Folk"))

        val renamed = localSource.renameGroove(created.fileName, groove("Waltz"))

        assertEquals("waltz.groove", renamed.fileName)
        assertEquals("Waltz", renamed.name)
        assertNull(localSource.loadGroove("folk.groove"))
        assertEquals(groove("Waltz"), localSource.loadGroove("waltz.groove")?.text)
    }

    @Test
    fun `a rename that only changes case moves nothing`() = runTest {
        val created = localSource.createGroove(groove("Folk"))

        val renamed = localSource.renameGroove(created.fileName, groove("FOLK"))

        assertEquals("folk.groove", renamed.fileName)
        assertEquals(listOf("folk.groove" to groove("FOLK")), localSource.loadGrooves().map { it.fileName to it.text })
    }

    @Test
    fun `a rename onto a taken name is numbered and leaves the other groove alone`() = runTest {
        val folk = localSource.createGroove(groove("Folk"))
        localSource.createGroove(groove("Waltz"))

        val renamed = localSource.renameGroove(folk.fileName, groove("Waltz") + "{x_campfire_track: pad: ~}\n")

        assertEquals("waltz_2.groove", renamed.fileName)
        assertEquals(groove("Waltz"), localSource.loadGroove("waltz.groove")?.text)
        assertEquals(setOf("waltz.groove", "waltz_2.groove"), localSource.loadGrooves().map { it.fileName }.toSet())
    }

    @Test
    fun `a groove past the text limit is left out of the list and refused alone`() = runTest {
        localSource.createGroove(groove("Folk"))
        storage.writeText(StorageDirectory.GROOVES, "huge.groove", "x".repeat(ImportLimits.MAX_TEXT_FILE_SIZE.toInt() + 1))

        assertEquals(listOf("folk.groove"), localSource.loadGrooves().map { it.fileName })
        assertFailsWith<LibraryStorageException> { localSource.loadGroove("huge.groove") }
    }

    @Test
    fun `a save under the same name writes over the file and moves nothing`() = runTest {
        val created = localSource.createGroove(groove("Folk"))
        val edited = groove("Folk") + "{x_campfire_track: bass: R . . .}\n"

        val renamed = localSource.renameGroove(created.fileName, edited)

        assertEquals("folk.groove", renamed.fileName)
        assertEquals(edited, localSource.loadGroove("folk.groove")?.text)
    }

    @Test
    fun `an incoming groove is named by its style`() = runTest {
        assertEquals("folk.groove", localSource.parseGroove("mine.groove", groove("Folk")).fileName)
    }

    @Test
    fun `an incoming groove holding no style or one without a name is named by its file`() = runTest {
        val styleless = "{title: A song}\n[G]Words"
        val nameless = groove("")

        val noStyle = localSource.parseGroove("later.groove", styleless)
        val noName = localSource.parseGroove("untitled_2.groove", nameless)

        assertEquals(listOf("later.groove", "later", styleless), listOf(noStyle.fileName, noStyle.name, noStyle.text))
        assertEquals(listOf("untitled_2.groove", "untitled_2", nameless), listOf(noName.fileName, noName.name, noName.text))
    }

    @Test
    fun `an import numbers a taken name unless it replaces`() = runTest {
        localSource.createGroove(groove("Folk"))
        val incoming = localSource.parseGroove("folk.groove", groove("Folk") + "{x_campfire_track: pad: ~}\n")

        assertEquals("folk_2.groove", localSource.importGroove(incoming, shouldReplace = false).fileName)
        assertEquals("folk.groove", localSource.importGroove(incoming, shouldReplace = true).fileName)
        assertEquals(incoming.text, localSource.loadGroove("folk.groove")?.text)
    }

    @Test
    fun `a deleted groove is gone`() = runTest {
        val created = localSource.createGroove(groove("Folk"))

        localSource.deleteGroove(created.fileName)

        assertEquals(emptyMap(), localSource.loadGrooveFileSizes())
    }

    private fun groove(name: String) = "{x_campfire_start_of_groove: label=\"$name\" time=\"4/4\"}\n{x_campfire_track: kick: x . x .}\n"
}
