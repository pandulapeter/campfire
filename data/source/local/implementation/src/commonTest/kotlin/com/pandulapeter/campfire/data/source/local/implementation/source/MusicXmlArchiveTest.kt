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
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlScores
import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlScores.attributes
import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlScores.note
import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlScores.score
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** MusicXML scores as archives and as files in them. */
class MusicXmlArchiveTest {

    @Test
    fun `a compressed score is the one song its container names`() = runTest {
        val files = unpack("Tune.mxl", "META-INF/container.xml" to container("score.xml"), "score.xml" to MusicXmlScores.LEAD_SHEET, "score.pdf" to "%PDF-1.7", "notes.txt" to "Am\nwords")

        assertEquals(listOf("Lantern Song.cho"), files.map { it.name })
    }

    @Test
    fun `a score with no title is named by its archive`() = runTest {
        val files = unpack("Evening Waltz.mxl", "META-INF/container.xml" to container("score.xml"), "score.xml" to UNTITLED)

        assertEquals(listOf("Evening Waltz.cho"), files.map { it.name })
    }

    @Test
    fun `an opus is a song for each of its scores`() = runTest {
        val files = unpack(
            "Songs.mxl",
            "META-INF/container.xml" to container("book/opus.xml"),
            "book/opus.xml" to "<opus xmlns:xlink=\"http://www.w3.org/1999/xlink\"><score xlink:href=\"one.xml\"/><opus><score xlink:href=\"more/two.xml\"/></opus><score xlink:href=\"gone.xml\"/></opus>",
            "book/one.xml" to MusicXmlScores.LEAD_SHEET,
            "book/more/two.xml" to UNTITLED,
        )

        assertEquals(listOf("Lantern Song.cho", "two.cho", "gone.xml"), files.map { it.name })
        assertEquals(listOf(null, null, ImportedFile.UnreadReason.COULD_NOT_READ), files.map { it.unreadReason })
    }

    @Test
    fun `a score of an opus left unread for its size is reported as that`() = runTest {
        val files = unpack(
            "Songs.mxl",
            "META-INF/container.xml" to container("opus.xml"),
            "opus.xml" to "<opus><score href=\"one.xml\"/><score href=\"huge.xml\"/></opus>",
            "one.xml" to MusicXmlScores.LEAD_SHEET,
            "huge.xml" to " ".repeat(ImportLimits.MAX_TEXT_FILE_SIZE.toInt() + 1),
        )

        assertEquals(listOf("Lantern Song.cho" to null, "huge.xml" to ImportedFile.UnreadReason.TOO_LARGE), files.map { it.name to it.unreadReason })
    }

    @Test
    fun `a compressed score that cannot be read is reported by its name`() = runTest {
        val file = unpack("Tune.mxl", "META-INF/container.xml" to container("score.xml"), "score.xml" to MusicXmlScores.LEAD_SHEET.dropLast(300)).single()

        assertEquals("Tune.mxl", file.name)
        assertEquals(ImportedFile.UnreadReason.COULD_NOT_READ, file.unreadReason)
    }

    @Test
    fun `an archive whose container names no score is left to what else it holds`() = runTest {
        val files = unpack("Book.zip", "META-INF/container.xml" to container("package.opf"), "package.opf" to "<package/>", "song.cho" to "{title: Song}")

        assertEquals(true, "song.cho" in files.map { it.name })
    }

    @Test
    fun `scores in a zip are songs by their name and by what an xml file holds`() = runTest {
        val files = unpack("Scores.zip", "a.musicxml" to MusicXmlScores.LEAD_SHEET, "b.xml" to UNTITLED)

        assertEquals(setOf("Lantern Song.cho", "b.cho"), files.map { it.name }.toSet())
    }

    private suspend fun unpack(archiveName: String, vararg entries: Pair<String, String>) =
        ArchiveUnpacks().unpack(ZipWriter.write(entries.map { (name, text) -> ZipEntry(name, text.encodeToByteArray()) }), archiveName = archiveName)

    private fun container(path: String) =
        "<?xml version=\"1.0\"?><container><rootfiles><rootfile full-path=\"$path\"/><rootfile full-path=\"score.pdf\" media-type=\"application/pdf\"/></rootfiles></container>"

    private companion object {
        val UNTITLED = score(listOf(attributes() + note("C5", 16)), title = null)
    }
}
