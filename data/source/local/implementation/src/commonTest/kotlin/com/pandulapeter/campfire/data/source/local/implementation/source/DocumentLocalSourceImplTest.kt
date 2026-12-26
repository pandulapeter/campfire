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

import com.pandulapeter.campfire.data.formats.document.DocxTextExtractor
import com.pandulapeter.campfire.data.formats.zip.ZipEntry
import com.pandulapeter.campfire.data.formats.zip.ZipWriter
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.importing.DamagedDocumentException
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the import makes of a document around the extractors: which files are read at all, and what counts as none. */
class DocumentLocalSourceImplTest {

    private val localSource = DocumentLocalSourceImpl(Logger.Standard)

    @Test
    fun `a Word document is read by its extension in any case`() = runTest {
        val document = localSource.extract(ImportedFile("Song.DOCX", docx(paragraph("Readable"))))

        assertEquals("Readable", document?.pages?.single()?.lines?.single()?.spans?.single()?.text)
    }

    @Test
    fun `a file of another extension is not read whatever it holds`() = runTest {
        assertNull(localSource.extract(ImportedFile("song.doc", docx(paragraph("Readable")))))
        assertNull(localSource.extract(ImportedFile("song", docx(paragraph("Readable")))))
    }

    @Test
    fun `a document larger than the limit is not read`() = runTest {
        val oversized = docx(paragraph("Readable"), ZipEntry("word/media/padding.bin", Random(0).nextBytes(ImportLimits.MAX_DOCUMENT_FILE_SIZE.toInt())))
        assertTrue(oversized.size > ImportLimits.MAX_DOCUMENT_FILE_SIZE)
        // Readable as such, so that it is the size alone that keeps the import from reading it.
        assertEquals("Readable", DocxTextExtractor.extract(oversized).pages.single().lines.single().spans.single().text)

        assertNull(localSource.extract(ImportedFile("song.docx", oversized)))
        assertNull(localSource.extract(ImportedFile("song.docx", docx(paragraph("Readable")), unreadReason = ImportedFile.UnreadReason.TOO_LARGE)))
    }

    @Test
    fun `a document with no readable text is none`() = runTest {
        assertNull(localSource.extract(ImportedFile("empty.docx", docx("<w:p/>"))))
        assertNull(localSource.extract(ImportedFile("blank.docx", docx(paragraph("   ")))))
    }

    @Test
    fun `a file that is no document whatever its name says is damaged`() = runTest {
        listOf("song.pdf" to "not a pdf", "empty.pdf" to "", "song.docx" to "%PDF-1.7", "empty.docx" to "").forEach { (name, text) ->
            assertFailsWith<DamagedDocumentException>("$name holding \"$text\"") { localSource.extract(ImportedFile(name, text.encodeToByteArray())) }
        }
    }

    @Test
    fun `a PDF cut off on its way is damaged and a scan has no text`() = runTest {
        val whole = pdf("BT /F1 12 Tf 50 700 Td (Readable) Tj ET")
        assertEquals("Readable", localSource.extract(ImportedFile("song.pdf", whole))?.pages?.single()?.lines?.single()?.spans?.joinToString("") { it.text })

        listOf(whole.size / 2, whole.size / 10).forEach { length ->
            assertFailsWith<DamagedDocumentException>("Cut to $length bytes") { localSource.extract(ImportedFile("song.pdf", whole.copyOf(length))) }
        }
        assertNull(localSource.extract(ImportedFile("scan.pdf", pdf("q 612 0 0 792 0 0 cm Q"))))
    }

    @Test
    fun `a Word document cut off on its way is damaged`() = runTest {
        val whole = docx(paragraph("Readable"))
        listOf(whole.size / 2, whole.size - 1, 10).forEach { length ->
            assertFailsWith<DamagedDocumentException>("Cut to $length bytes") { localSource.extract(ImportedFile("song.docx", whole.copyOf(length))) }
        }
    }

    private fun paragraph(text: String) = "<w:p><w:r><w:t xml:space='preserve'>$text</w:t></w:r></w:p>"

    /** One page showing [content], without the table of where its objects are, which is found again by reading the file through. */
    private fun pdf(content: String) = """
        %PDF-1.4
        1 0 obj
        << /Length ${content.length} >>
        stream
        $content
        endstream
        endobj
        2 0 obj
        << /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>
        endobj
        3 0 obj
        << /Type /Page /Parent 4 0 R /MediaBox [0 0 612 792] /Contents 1 0 R /Resources << /Font << /F1 2 0 R >> >> >>
        endobj
        4 0 obj
        << /Type /Pages /Kids [3 0 R] /Count 1 >>
        endobj
        5 0 obj
        << /Type /Catalog /Pages 4 0 R >>
        endobj
        trailer
        << /Root 5 0 R >>
    """.trimIndent().encodeToByteArray()

    private suspend fun docx(body: String, vararg extraEntries: ZipEntry) = ZipWriter.write(
        listOf(ZipEntry("word/document.xml", "<w:document xmlns:w='urn:test'><w:body>$body</w:body></w:document>".encodeToByteArray())) +
            extraEntries,
    )
}
