/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.groove.Groove
import com.pandulapeter.campfire.data.source.local.api.GrooveLocalSource
import com.pandulapeter.campfire.data.source.local.api.LibraryChanges
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The cached list of grooves follows every write, and a sync run's changes through [GrooveRepositoryImpl.refresh]. */
class GrooveRepositoryImplTest {

    private val localSource = FakeGrooveLocalSource()
    private val repository = GrooveRepositoryImpl(localSource, LibraryFileLock(), LibraryChanges(), Logger.Standard)

    @Test
    fun `a groove saved renamed and deleted is listed as its file is`() = runTest {
        repository.loadGroovesIfNeeded()

        val created = repository.createGroove("Folk")
        assertEquals(listOf("Folk"), names())
        repository.saveGroove(created.fileName, "Folk", expectedText = null)
        assertEquals(listOf("Folk"), names())

        val renamed = repository.renameGroove(created.fileName) { "Waltz" }
        assertEquals("waltz.groove", renamed?.fileName)
        assertEquals(listOf("Waltz"), names())

        repository.deleteGroove("waltz.groove")
        assertEquals(emptyList(), names())
        assertEquals(emptyMap(), localSource.files)
    }

    @Test
    fun `a save expecting the text its file no longer holds writes nothing`() = runTest {
        val created = repository.createGroove("Folk kick")
        localSource.files[created.fileName] = "Folk kick bass"

        assertNull(repository.saveGroove(created.fileName, "Folk snare", expectedText = "Folk kick"))
        assertEquals("Folk kick bass", localSource.files[created.fileName])

        assertEquals("Folk snare", repository.saveGroove(created.fileName, "Folk snare", expectedText = "Folk kick bass")?.text)
        assertEquals("Folk snare", localSource.files[created.fileName])
    }

    @Test
    fun `a save expecting a text of a groove that is gone writes nothing`() = runTest {
        assertNull(repository.saveGroove("folk.groove", "Folk", expectedText = "Folk kick"))
        assertEquals(emptyMap(), localSource.files)
    }

    @Test
    fun `a rename of a groove that is gone writes nothing`() = runTest {
        assertNull(repository.renameGroove("folk.groove") { "Waltz" })
        assertEquals(emptyMap(), localSource.files)
    }

    @Test
    fun `a rename renames the text the file holds when it is read under the lock`() = runTest {
        val created = repository.createGroove("Folk kick")
        localSource.files[created.fileName] = "Folk kick bass"
        val given = mutableListOf<String>()

        val renamed = repository.renameGroove(created.fileName) { text -> text.replace("Folk", "Waltz").also { given += text } }

        assertEquals(listOf("Folk kick bass"), given)
        assertEquals(mapOf("waltz kick bass.groove" to "Waltz kick bass"), localSource.files)
        assertEquals("waltz kick bass.groove", renamed?.fileName)
    }

    @Test
    fun `a rename whose change gives nothing writes nothing`() = runTest {
        repository.createGroove("Folk")

        assertNull(repository.renameGroove("folk.groove") { null })
        assertEquals(mapOf("folk.groove" to "Folk"), localSource.files)
    }

    @Test
    fun `a refresh takes in what sync wrote and drops what it deleted`() = runTest {
        localSource.files["folk.groove"] = "Folk"
        repository.loadGroovesIfNeeded()

        localSource.files.remove("folk.groove")
        localSource.files["waltz.groove"] = "Waltz"
        repository.refresh(setOf("folk.groove", "waltz.groove"))

        assertEquals(listOf("Waltz"), names())
    }

    @Test
    fun `deleting every groove empties the folder and the list`() = runTest {
        repository.createGroove("Folk")
        repository.createGroove("Waltz")

        repository.deleteAllGrooves()

        assertEquals(emptyList(), names())
        assertEquals(emptyMap(), localSource.files)
    }

    private suspend fun names() = repository.grooves.first().data.orEmpty().map { it.name }.sorted()

    /** Grooves whose whole text is their name, named `<name>.groove` in lowercase. */
    private class FakeGrooveLocalSource : GrooveLocalSource {

        val files = mutableMapOf<String, String>()

        private fun groove(fileName: String, text: String) = Groove(fileName = fileName, name = text, text = text, size = text.length.toLong())

        private fun nameOf(text: String) = text.lowercase() + ".groove"

        override suspend fun loadGrooves() = files.map { (name, text) -> groove(name, text) }

        override suspend fun loadGroove(fileName: String) = files[fileName]?.let { groove(fileName, it) }

        override suspend fun createGroove(text: String) = saveGroove(nameOf(text), text)

        override suspend fun saveGroove(fileName: String, text: String): Groove {
            files[fileName] = text
            return groove(fileName, text)
        }

        override suspend fun renameGroove(fileName: String, text: String): Groove {
            files.remove(fileName)
            return saveGroove(nameOf(text), text)
        }

        override suspend fun parseGroove(fileName: String, text: String) = groove(nameOf(text), text)

        override suspend fun importGroove(groove: Groove, shouldReplace: Boolean) = saveGroove(groove.fileName, groove.text)

        override suspend fun loadGrooveFileSizes() = files.mapValues { it.value.length.toLong() }

        override suspend fun deleteGroove(fileName: String) {
            files.remove(fileName)
        }
    }
}
