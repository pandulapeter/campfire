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

import com.pandulapeter.campfire.data.formats.zip.ZipEntry
import com.pandulapeter.campfire.data.formats.zip.ZipWriter
import com.pandulapeter.campfire.data.model.importing.SkippedFile
import com.pandulapeter.campfire.data.model.importing.namesOf
import kotlinx.coroutines.runBlocking
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals

/** An export unzipped by hand, its files reaching an empty library without the archive that held them together. */
class LooseFilesImportTest {

    private val song = """
        {title: River}
        {image: src=chart.png}
        {meta: attachment take.mp3 Rehearsal take}
        {meta: attachment sheet.pdf Sheet}
        {meta: attachment notes.txt Notes}
        {meta: attachment tab.gp Tab}
        [G]Down by the [D]river
    """.trimIndent().encodeToByteArray()
    private val exported = listOf(
        "river.cho" to song,
        "images/chart.png" to TestPictures.png(seed = 1, size = 2_000),
        "images/take.mp3" to ByteArray(300_000) { (it * 31).toByte() },
        "images/sheet.pdf" to "%PDF-1.4 sheet".encodeToByteArray(),
        "images/notes.txt" to "G   D\nSlowly at first\n".encodeToByteArray(),
        // A Guitar Pro file is a zip archive by its bytes.
        "images/tab.gp" to runBlocking { ZipWriter.write(listOf(ZipEntry("Content/score.gpif", byteArrayOf(1, 2, 3)))) },
    )

    @Test
    fun `an unzipped export imported at once or one file at a time is the library it came from`() = runBlocking {
        val (library, files) = ImportApp().use { app ->
            app.import(name = "river.zip", archive = ZipWriter.write(exported.map { (name, bytes) -> ZipEntry(name, bytes) }))
            app.library() to unzipped(app.exportLibrary())
        }
        assertEquals(exported.size, library.size, "The library: ${library.keys}")

        ImportApp().use { app ->
            val outcome = app.importPicked(files)
            assertEquals(null, outcome.failure)
            assertEquals(emptyList(), outcome.plan?.skippedFiles?.namesOf(SkippedFile.Reason.UNSUPPORTED))
            assertEquals(library, app.library(), "Imported at once")
        }
        ImportApp().use { app ->
            files.sortedByDescending { it.first.endsWith(".cho") }.forEach { (name, bytes) -> app.importPicked(name, bytes) }
            assertEquals(library, app.library(), "Imported one by one")
        }
        ImportApp().use { app ->
            app.importPicked(files.map { (name, bytes) -> (if (name.endsWith(".cho")) name else "copy of $name") to bytes })
            assertEquals(library, app.library(), "Imported under other names")
        }
    }

    private fun unzipped(archive: ByteArray) = ZipInputStream(archive.inputStream()).use { zip ->
        generateSequence { zip.nextEntry }.map { it.name.substringAfterLast('/') to zip.readBytes() }.toList()
    }
}
