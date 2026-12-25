/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.document

import com.pandulapeter.campfire.chordpro.convert.ChordSheet
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.ProtectedDocumentException
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.normalizedToNfc
import com.pandulapeter.campfire.data.source.local.implementation.source.DocumentLocalSourceImpl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlinx.coroutines.runBlocking

class DocumentGoldenTest {
    @Test
    fun `campfire export imports accents and chords at their printed positions`() = runBlocking {
        val document = assertNotNull(DocumentLocalSourceImpl(Logger.Standard).extract(ImportedFile("campfire.pdf", resource("campfire.pdf"))))
        val songs = ChordSheetConverter.convert(document, String::normalizedToNfc)
        assertEquals(listOf(resource("campfire.cho").decodeToString()), songs)
    }

    @Test
    fun `campfire export of a right-to-left song imports back unchanged, a Latin word's chord included`() = runBlocking {
        val document = assertNotNull(DocumentLocalSourceImpl(Logger.Standard).extract(ImportedFile("campfire-hebrew.pdf", resource("campfire-hebrew.pdf"))))
        assertEquals(listOf(resource("campfire-hebrew.cho").decodeToString()), ChordSheetConverter.convert(document, String::normalizedToNfc))
    }

    @Test
    fun `campfire export of a right-to-left song imports its columns from the right`() = runBlocking {
        val document = assertNotNull(DocumentLocalSourceImpl(Logger.Standard).extract(ImportedFile("campfire-hebrew-columns.pdf", resource("campfire-hebrew-columns.pdf"))))
        val expected = "{title: \u05e9\u05d5\u05e8\u05d5\u05ea}\n\n{start_of_verse: Verse 1}\n" + (1..30).joinToString("\n") {
            "[Am]\u05e9\u05d5\u05e8\u05d4 ${it.toString().padStart(2, '0')} \u05e9\u05e8\u05d9\u05dd [F]\u05d1\u05d9\u05d7\u05d3."
        } + "\n{end_of_verse}\n"
        assertEquals(listOf(expected), ChordSheetConverter.convert(document, String::normalizedToNfc))
    }

    @Test
    fun `other producers' right-to-left lines drawn from the left import in reading order with their chords`() = runBlocking {
        for (name in listOf("reportlab-hebrew.pdf", "chrome-hebrew.pdf")) {
            val document = assertNotNull(DocumentLocalSourceImpl(Logger.Standard).extract(ImportedFile(name, resource(name))), name)
            val result = ChordSheetConverter.convert(document, String::normalizedToNfc)
            assertEquals(resource("${name.substringBeforeLast('.')}.cho").decodeToString(), result.joinToString("{new_song}\n"), name)
        }
    }

    @Test
    fun `a right-to-left plain-text sheet sets its chords where a right-to-left display shows them, as its PDF does`() {
        val text = resource("chrome-hebrew.txt").decodeToString()
        val result = ChordSheetConverter.convert(ChordSheet.ofPlainText(text), String::normalizedToNfc)
        assertEquals(resource("chrome-hebrew.cho").decodeToString(), result.joinToString("{new_song}\n"))
    }

    @Test
    fun `campfire export imports both columns as one song in reading order`() = runBlocking {
        val document = assertNotNull(DocumentLocalSourceImpl(Logger.Standard).extract(ImportedFile("campfire-columns.pdf", resource("campfire-columns.pdf"))))
        val expected = "{title: Column song}\n\n{start_of_verse: Verse 1}\n" +
            (1..30).joinToString("\n") { "[Am]Line ${it.toString().padStart(2, '0')} singing [F]together." } + "\n{end_of_verse}\n"
        assertEquals(listOf(expected), ChordSheetConverter.convert(document, String::normalizedToNfc))
    }

    @Test
    fun `campfire exports of three and four columns import as one song in reading order`() = runBlocking {
        for ((name, lineCount) in listOf("campfire-columns-3-landscape" to 28, "campfire-columns-4" to 68, "campfire-columns-4-landscape" to 44)) {
            val document = assertNotNull(DocumentLocalSourceImpl(Logger.Standard).extract(ImportedFile("$name.pdf", resource("$name.pdf"))), name)
            val expected = "{title: Column song}\n\n{start_of_verse: Verse 1}\n" +
                (1..lineCount).joinToString("\n") { "[Am]Line ${it.toString().padStart(3, '0')} [F]sung." } + "\n{end_of_verse}\n"
            assertEquals(listOf(expected), ChordSheetConverter.convert(document, String::normalizedToNfc), name)
        }
    }

    @Test
    fun `campfire export of four filled columns of the largest text imports in reading order with its chords`() = runBlocking {
        val document = assertNotNull(DocumentLocalSourceImpl(Logger.Standard).extract(ImportedFile("campfire-columns-dense.pdf", resource("campfire-columns-dense.pdf"))))
        // A line the column wrapped onto five rows comes back as two lines, each chord over its syllable; where a column or
        // a page breaks the line, the rows on either side of the break stay apart.
        val broken = mapOf(
            4 to "\nsinging all the [F]words\nof a long line together", 23 to "\nsinging all the [F]words\nof a long line together",
            11 to " singing all the [F]words\nof a long\nline together", 30 to " singing all the [F]words\nof a long\nline together",
            19 to " singing all\nthe [F]words\nof a long line together", 38 to " singing all\nthe [F]words\nof a long line together",
        )
        val expected = "{title: Dense}\n\n{start_of_verse: Verse 1}\n" + (1..40).joinToString("\n") {
            "[Am]Line ${it.toString().padStart(3, '0')}" + (broken[it] ?: " singing all the [F]words\nof a long line together")
        } + "\n{end_of_verse}\n"
        assertEquals(listOf(expected), ChordSheetConverter.convert(document, String::normalizedToNfc))
    }

    @Test
    fun `independent generator fixtures match their ChordPro golden files`() = runBlocking<Unit> {
        for (name in listOf("python-docx.docx", "libreoffice.docx", "reportlab.pdf", "libreoffice.pdf", "chrome.pdf", "reportlab-unicode.pdf", "two-column.pdf", "songbook.pdf", "songbook-numbered.pdf", "songbook-styled.pdf")) {
            val document = assertNotNull(DocumentLocalSourceImpl(Logger.Standard).extract(ImportedFile(name, resource(name))), name)
            val result = ChordSheetConverter.convert(document, String::normalizedToNfc)
            assertEquals(resource("${name.substringBeforeLast('.')}.cho").decodeToString(), result.joinToString("{new_song}\n"), name)
            assertEquals(result, ChordSheetConverter.convert(document, String::normalizedToNfc), name)
        }
        assertFailsWith<ProtectedDocumentException> { DocumentLocalSourceImpl(Logger.Standard).extract(ImportedFile("protected.pdf", resource("protected.pdf"))) }
    }

    private fun resource(name: String) = requireNotNull(javaClass.getResourceAsStream("/document/$name")) { name }.use { it.readBytes() }
}
