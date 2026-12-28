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
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.source.local.api.StyleLocalSource
import com.pandulapeter.campfire.data.source.local.api.LibraryChanges
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** The cached list of styles follows every write, and a sync run's changes through [StyleRepositoryImpl.refresh]. */
class StyleRepositoryImplTest {

    private val localSource = FakeStyleLocalSource()
    private val repository = StyleRepositoryImpl(localSource, LibraryFileLock(), LibraryChanges(), Logger.Standard)

    @Test
    fun `a style saved renamed and deleted is listed as its file is`() = runTest {
        repository.loadStylesIfNeeded()

        val created = repository.createStyle("Folk")
        assertEquals(listOf("Folk"), names())
        repository.saveStyle(created.fileName, "Folk", expectedText = null)
        assertEquals(listOf("Folk"), names())

        val renamed = repository.renameStyle(created.fileName) { "Waltz" }
        assertEquals("waltz.style", renamed?.fileName)
        assertEquals(listOf("Waltz"), names())

        repository.deleteStyle("waltz.style")
        assertEquals(emptyList(), names())
        assertEquals(emptyMap(), localSource.files)
    }

    @Test
    fun `a save expecting the text its file no longer holds writes nothing`() = runTest {
        val created = repository.createStyle("Folk kick")
        localSource.files[created.fileName] = "Folk kick bass"

        assertNull(repository.saveStyle(created.fileName, "Folk snare", expectedText = "Folk kick"))
        assertEquals("Folk kick bass", localSource.files[created.fileName])

        assertEquals("Folk snare", repository.saveStyle(created.fileName, "Folk snare", expectedText = "Folk kick bass")?.text)
        assertEquals("Folk snare", localSource.files[created.fileName])
    }

    @Test
    fun `a save expecting a text of a style that is gone writes nothing`() = runTest {
        assertNull(repository.saveStyle("folk.style", "Folk", expectedText = "Folk kick"))
        assertEquals(emptyMap(), localSource.files)
    }

    @Test
    fun `a rename of a style that is gone writes nothing`() = runTest {
        assertNull(repository.renameStyle("folk.style") { "Waltz" })
        assertEquals(emptyMap(), localSource.files)
    }

    @Test
    fun `a rename renames the text the file holds when it is read under the lock`() = runTest {
        val created = repository.createStyle("Folk kick")
        localSource.files[created.fileName] = "Folk kick bass"
        val given = mutableListOf<String>()

        val renamed = repository.renameStyle(created.fileName) { text -> text.replace("Folk", "Waltz").also { given += text } }

        assertEquals(listOf("Folk kick bass"), given)
        assertEquals(mapOf("waltz kick bass.style" to "Waltz kick bass"), localSource.files)
        assertEquals("waltz kick bass.style", renamed?.fileName)
    }

    @Test
    fun `a rename whose old file cannot be deleted lists both files`() = runTest {
        val created = repository.createStyle("Folk")
        localSource.isUndeletable = true

        assertFailsWith<IllegalStateException> { repository.renameStyle(created.fileName) { "Waltz" } }

        assertEquals(listOf("Folk", "Waltz"), names())
        assertEquals(setOf("folk.style", "waltz.style"), localSource.files.keys)
    }

    @Test
    fun `a rename whose change gives nothing writes nothing`() = runTest {
        repository.createStyle("Folk")

        assertNull(repository.renameStyle("folk.style") { null })
        assertEquals(mapOf("folk.style" to "Folk"), localSource.files)
    }

    @Test
    fun `a refresh takes in what sync wrote and drops what it deleted`() = runTest {
        localSource.files["folk.style"] = "Folk"
        repository.loadStylesIfNeeded()

        localSource.files.remove("folk.style")
        localSource.files["waltz.style"] = "Waltz"
        repository.refresh(setOf("folk.style", "waltz.style"))

        assertEquals(listOf("Waltz"), names())
    }

    @Test
    fun `deleting every style empties the folder and the list`() = runTest {
        repository.createStyle("Folk")
        repository.createStyle("Waltz")

        repository.deleteAllStyles()

        assertEquals(emptyList(), names())
        assertEquals(emptyMap(), localSource.files)
    }

    private suspend fun names() = repository.styles.first().data.orEmpty().map { it.name }.sorted()

    /** Styles whose whole text is their name, named `<name>.style` in lowercase. */
    private class FakeStyleLocalSource : StyleLocalSource {

        val files = mutableMapOf<String, String>()

        private fun style(fileName: String, text: String) = LibraryStyle(fileName = fileName, name = text, text = text, size = text.length.toLong())

        private fun nameOf(text: String) = text.lowercase() + ".style"

        override suspend fun loadStyles() = files.map { (name, text) -> style(name, text) }

        override suspend fun loadStyle(fileName: String) = files[fileName]?.let { style(fileName, it) }

        override suspend fun createStyle(text: String) = saveStyle(nameOf(text), text)

        override suspend fun saveStyle(fileName: String, text: String): LibraryStyle {
            files[fileName] = text
            return style(fileName, text)
        }

        override suspend fun renameStyle(fileName: String, text: String): LibraryStyle {
            val renamed = saveStyle(nameOf(text), text)
            deleteStyle(fileName)
            return renamed
        }

        override suspend fun parseStyle(fileName: String, text: String) = style(nameOf(text), text)

        override suspend fun importStyle(style: LibraryStyle, shouldReplace: Boolean) = saveStyle(style.fileName, style.text)

        override suspend fun loadStyleFileSizes() = files.mapValues { it.value.length.toLong() }

        /** Set to make a deletion fail, as one of a file held open by another program would on Windows. */
        var isUndeletable = false

        override suspend fun deleteStyle(fileName: String) {
            if (isUndeletable) throw IllegalStateException("The file is in use.")
            files.remove(fileName)
        }
    }
}
