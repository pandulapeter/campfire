/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import com.pandulapeter.campfire.data.model.library.ExportedContent
import com.pandulapeter.campfire.data.model.library.ExportedFile
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PutExportedFileTest {

    private val folder = createTempDirectory("put-exported-file")

    @AfterTest
    fun cleanUp() {
        folder.toFile().deleteRecursively()
    }

    @Test
    fun `an export is saved at the chosen place and its temporary file is removed`() {
        val temporary = folder.resolve("temporary.zip").apply { writeText("new") }
        val target = folder.resolve("library.zip")

        exportOf(temporary).putAt(target.toFile())

        assertEquals("new", target.readText())
        assertFalse(temporary.exists())
    }

    @Test
    fun `an export replaces a file already there with a new one rather than writing into it`() {
        exports().forEach { (kind, export) ->
            val target = folder.resolve("library.zip").apply { writeText("old") }
            // A second name of the old file, which shows what is written into it on every platform.
            val oldFile = Files.createLink(folder.resolve("old.zip"), target)

            export().putAt(target.toFile(), isReplacedByNewFile = true)

            assertEquals("new", target.readText(), kind)
            assertEquals("old", oldFile.readText(), kind)
            Files.delete(oldFile)
        }
    }

    /**
     * The Store build's own folder can be encrypted, and whoever else opens a file that kept that is refused. Encrypted
     * here by Windows' own tool, so only Windows (an edition with encryption) can tell.
     */
    @Test
    fun `an export is never encrypted as its temporary file and an earlier export at its place were`() {
        exports().forEach { (kind, export) ->
            val target = folder.resolve("library.zip").apply { writeText("old") }
            val file = export()
            val temporary = (file.content as? ExportedContent.TemporaryFile)?.let { Path.of(it.path) }
            if (!target.encryptOnWindows() || temporary?.encryptOnWindows() == false) return

            file.putAt(target.toFile())

            assertEquals("new", target.readText(), kind)
            assertFalse(target.isEncryptedByWindows, kind)
        }
    }

    /** An export of each kind, the bytes of a song or a picture and the temporary file of an archive, each holding "new". */
    private fun exports() = listOf(
        "bytes" to { ExportedFile(name = "library.zip", mimeType = ExportedFile.ZIP_MIME_TYPE, bytes = "new".encodeToByteArray()) },
        "temporary file" to { exportOf(folder.resolve("temporary.zip").apply { writeText("new") }) },
    )

    private fun exportOf(temporary: Path) = ExportedFile(
        name = "library.zip",
        mimeType = ExportedFile.ZIP_MIME_TYPE,
        content = ExportedContent.TemporaryFile(path = temporary.toString(), size = Files.size(temporary), storedName = "library.zip"),
    )
}
