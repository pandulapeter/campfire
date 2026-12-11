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

/** A style's file is named by its style's name, numbered beside a taken one, and follows a new name. */
class StyleLocalSourceImplTest {

    private val storage = InMemoryFileStorage()
    private val localSource = StyleLocalSourceImpl(storage, Logger.Standard)

    @Test
    fun `a new style is named by its style and numbered beside a taken name`() = runTest {
        val first = localSource.createStyle(style("Folk Strum"))
        val second = localSource.createStyle(style("Folk strum"))

        assertEquals("folk_strum.style", first.fileName)
        assertEquals("Folk Strum", first.name)
        assertEquals("folk_strum_2.style", second.fileName)
        assertEquals(style("Folk Strum"), storage.readText(StorageDirectory.STYLES, "folk_strum.style"))
        assertEquals(setOf("folk_strum.style", "folk_strum_2.style"), localSource.loadStyles().map { it.fileName }.toSet())
    }

    @Test
    fun `only style files are listed and one holding no style is listed by its file name`() = runTest {
        storage.writeText(StorageDirectory.STYLES, "notes.txt", "Not a style")
        storage.writeText(StorageDirectory.STYLES, "._folk.style", style("Hidden"))
        storage.writeText(StorageDirectory.STYLES, "empty.style", "")

        assertEquals(listOf("empty"), localSource.loadStyles().map { it.name })
    }

    @Test
    fun `a style that cannot be read is left out and the rest are listed`() = runTest {
        storage.writeText(StorageDirectory.STYLES, "folk.style", style("Folk"))
        storage.writeText(StorageDirectory.STYLES, "broken.style", style("Broken"))
        storage.writeText(StorageDirectory.STYLES, "waltz.style", style("Waltz"))
        val failingStorage = object : FileStorage by storage {
            override suspend fun readText(directory: StorageDirectory, name: String) =
                if (name == "broken.style") throw LibraryStorageException("Unreadable.") else storage.readText(directory, name)

            override suspend fun readTexts(directory: StorageDirectory, names: List<String>) = super.readTexts(directory, names)
        }

        val styles = StyleLocalSourceImpl(failingStorage, Logger.Standard).loadStyles()

        assertEquals(setOf("Folk", "Waltz"), styles.map { it.name }.toSet())
    }

    @Test
    fun `a rename moves the file to the name the new style name gives`() = runTest {
        val created = localSource.createStyle(style("Folk"))

        val renamed = localSource.renameStyle(created.fileName, style("Waltz"))

        assertEquals("waltz.style", renamed.fileName)
        assertEquals("Waltz", renamed.name)
        assertNull(localSource.loadStyle("folk.style"))
        assertEquals(style("Waltz"), localSource.loadStyle("waltz.style")?.text)
    }

    @Test
    fun `a rename that only changes case moves nothing`() = runTest {
        val created = localSource.createStyle(style("Folk"))

        val renamed = localSource.renameStyle(created.fileName, style("FOLK"))

        assertEquals("folk.style", renamed.fileName)
        assertEquals(listOf("folk.style" to style("FOLK")), localSource.loadStyles().map { it.fileName to it.text })
    }

    @Test
    fun `a rename onto a taken name is numbered and leaves the other style alone`() = runTest {
        val folk = localSource.createStyle(style("Folk"))
        localSource.createStyle(style("Waltz"))

        val renamed = localSource.renameStyle(folk.fileName, style("Waltz") + "{x_campfire_track: pad: ~}\n")

        assertEquals("waltz_2.style", renamed.fileName)
        assertEquals(style("Waltz"), localSource.loadStyle("waltz.style")?.text)
        assertEquals(setOf("waltz.style", "waltz_2.style"), localSource.loadStyles().map { it.fileName }.toSet())
    }

    @Test
    fun `a style past the text limit is left out of the list and refused alone`() = runTest {
        localSource.createStyle(style("Folk"))
        storage.writeText(StorageDirectory.STYLES, "huge.style", "x".repeat(ImportLimits.MAX_TEXT_FILE_SIZE.toInt() + 1))

        assertEquals(listOf("folk.style"), localSource.loadStyles().map { it.fileName })
        assertFailsWith<LibraryStorageException> { localSource.loadStyle("huge.style") }
    }

    @Test
    fun `a save under the same name writes over the file and moves nothing`() = runTest {
        val created = localSource.createStyle(style("Folk"))
        val edited = style("Folk") + "{x_campfire_track: bass: R . . .}\n"

        val renamed = localSource.renameStyle(created.fileName, edited)

        assertEquals("folk.style", renamed.fileName)
        assertEquals(edited, localSource.loadStyle("folk.style")?.text)
    }

    @Test
    fun `an incoming style is named by its style`() = runTest {
        assertEquals("folk.style", localSource.parseStyle("mine.style", style("Folk")).fileName)
    }

    @Test
    fun `an incoming style holding no style or one without a name is named by its file`() = runTest {
        val styleless = "{title: A song}\n[G]Words"
        val nameless = style("")

        val noStyle = localSource.parseStyle("later.style", styleless)
        val noName = localSource.parseStyle("untitled_2.style", nameless)

        assertEquals(listOf("later.style", "later", styleless), listOf(noStyle.fileName, noStyle.name, noStyle.text))
        assertEquals(listOf("untitled_2.style", "untitled_2", nameless), listOf(noName.fileName, noName.name, noName.text))
    }

    @Test
    fun `an import numbers a taken name unless it replaces`() = runTest {
        localSource.createStyle(style("Folk"))
        val incoming = localSource.parseStyle("folk.style", style("Folk") + "{x_campfire_track: pad: ~}\n")

        assertEquals("folk_2.style", localSource.importStyle(incoming, shouldReplace = false).fileName)
        assertEquals("folk.style", localSource.importStyle(incoming, shouldReplace = true).fileName)
        assertEquals(incoming.text, localSource.loadStyle("folk.style")?.text)
    }

    @Test
    fun `a deleted style is gone`() = runTest {
        val created = localSource.createStyle(style("Folk"))

        localSource.deleteStyle(created.fileName)

        assertEquals(emptyMap(), localSource.loadStyleFileSizes())
    }

    private fun style(name: String) = "{x_campfire_start_of_style: label=\"$name\" time=\"4/4\"}\n{x_campfire_track: kick: x . x .}\n"
}
