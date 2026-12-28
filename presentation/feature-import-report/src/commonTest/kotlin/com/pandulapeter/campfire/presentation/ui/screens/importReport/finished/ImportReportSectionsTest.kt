/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.importReport.finished

import com.pandulapeter.campfire.presentation.ui.state.importing.followingLibraryFileNames
import com.pandulapeter.campfire.data.model.importing.ImportResult
import com.pandulapeter.campfire.data.model.importing.SkippedFile
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.screens.importReport.finished.ImportReportSection.Kind
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ImportReportSectionsTest {

    @Test
    fun `problems come before what arrived and empty groups are left out`() {
        val sections = importReportSections(
            result = ImportResult(
                importedSongFileNames = listOf("a.cho"),
                importedSetlistFileNames = emptyList(),
                skippedFiles = SkippedFile.all(listOf("photo.png"), SkippedFile.Reason.UNSUPPORTED) +
                    SkippedFile.all(listOf("broken.zip"), SkippedFile.Reason.UNOPENED_ARCHIVE) +
                    SkippedFile.all(listOf("later.setlist.json"), SkippedFile.Reason.NEWER_VERSION),
                duplicateFileNames = listOf("b.cho"),
                failure = ImportResult.Failure.OTHER,
                failedFileNames = listOf("c.txt"),
                unprocessedFileNames = listOf("d.txt"),
            ),
            songs = listOf(song("a"), song("b")),
            setlists = emptyList(),
        )
        assertEquals(listOf(Kind.FAILED, Kind.UNPROCESSED, Kind.SKIPPED, Kind.NEWER_VERSION, Kind.UNOPENED, Kind.SONGS, Kind.DUPLICATES), sections.map { it.kind })
        assertEquals(listOf("later.setlist.json"), sections.first { it.kind == Kind.NEWER_VERSION }.rows.map { it.fileName })
        assertEquals(listOf("broken.zip"), sections.first { it.kind == Kind.UNOPENED }.rows.map { it.fileName })
    }

    @Test
    fun `songs and setlists are named as the library names them`() {
        val sections = importReportSections(
            result = ImportResult(
                importedSongFileNames = listOf("a.cho", "gone.cho"),
                importedSetlistFileNames = listOf("set.setlist.json"),
                skippedFiles = emptyList(),
                duplicateFileNames = emptyList(),
                convertedSongFileNames = listOf("a.cho"),
            ),
            songs = listOf(song("a", artist = "Artist")),
            setlists = listOf(
                Setlist(
                    fileName = "set.setlist.json",
                    title = "Summer",
                    description = "",
                    date = LocalDate(2026, 1, 1),
                    isArchived = false,
                    entries = emptyList(),
                    size = 0L,
                ),
            ),
        )
        val (written, gone) = sections.first { it.kind == Kind.SONGS }.rows
        assertEquals("Title a", written.title)
        assertEquals("Artist", written.subtitle)
        assertTrue(written.isSong)
        assertTrue(written.isConverted)
        // A song something removed since cannot be opened, and is listed by the name the import gave it.
        assertEquals(null, gone.title)
        assertFalse(gone.isSong)
        assertEquals("Summer", sections.first { it.kind == Kind.SETLISTS }.rows.single().title)
    }

    @Test
    fun `a deleted or renamed library file is followed and what was left out is not`() {
        val result = ImportResult(
            importedSongFileNames = listOf("a.cho", "deleted.cho"),
            importedSetlistFileNames = listOf("deleted.setlist.json"),
            skippedFiles = SkippedFile.all(listOf("deleted.cho"), SkippedFile.Reason.UNSUPPORTED),
            duplicateFileNames = listOf("a.cho"),
            convertedSongFileNames = listOf("a.cho", "deleted.cho"),
            songsWithFilesLeftOut = listOf(
                ImportResult.SongWithFilesLeftOut("a.cho", pictureCount = 1, attachmentCount = 2),
                ImportResult.SongWithFilesLeftOut("deleted.cho", pictureCount = 1, attachmentCount = 0),
            ),
        ).followingLibraryFileNames { fileName ->
            when {
                fileName.startsWith("deleted") -> null
                fileName == "a.cho" -> "b.cho"
                else -> fileName
            }
        }
        assertEquals(
            ImportResult(
                importedSongFileNames = listOf("b.cho"),
                skippedFiles = SkippedFile.all(listOf("deleted.cho"), SkippedFile.Reason.UNSUPPORTED),
                duplicateFileNames = listOf("b.cho"),
                convertedSongFileNames = listOf("b.cho"),
                songsWithFilesLeftOut = listOf(ImportResult.SongWithFilesLeftOut("b.cho", pictureCount = 1, attachmentCount = 2)),
            ),
            result,
        )
    }

    @Test
    fun `songs that came without files they name are listed among the problems with what each lacks`() {
        val sections = importReportSections(
            result = ImportResult(
                importedSongFileNames = listOf("a.cho"),
                duplicateFileNames = listOf("b.cho"),
                songsWithFilesLeftOut = listOf(
                    ImportResult.SongWithFilesLeftOut("a.cho", pictureCount = 2, attachmentCount = 0),
                    ImportResult.SongWithFilesLeftOut("b.cho", pictureCount = 0, attachmentCount = 1),
                ),
            ),
            songs = listOf(song("a", artist = "Artist"), song("b")),
            setlists = emptyList(),
        )
        assertEquals(listOf(Kind.FILES_LEFT_OUT, Kind.SONGS, Kind.DUPLICATES), sections.map { it.kind })
        val (written, alreadyThere) = sections.first().rows
        assertEquals("Title a", written.title)
        assertEquals("Artist", written.subtitle)
        assertTrue(written.isSong)
        assertEquals(2 to 0, written.leftOutPictureCount to written.leftOutAttachmentCount)
        assertEquals(0 to 1, alreadyThere.leftOutPictureCount to alreadyThere.leftOutAttachmentCount)
    }

    @Test
    fun `a file listed twice keeps two rows with keys of their own`() {
        val rows = importReportSections(
            result = ImportResult(
                importedSongFileNames = emptyList(),
                importedSetlistFileNames = emptyList(),
                skippedFiles = SkippedFile.all(listOf("notes.png", "notes.png"), SkippedFile.Reason.UNSUPPORTED),
                duplicateFileNames = emptyList(),
            ),
            songs = emptyList(),
            setlists = emptyList(),
        ).single().rows
        assertEquals(2, rows.size)
        assertEquals(2, rows.map { it.key }.toSet().size)
    }

    @Test
    fun `a search keeps the rows whose name title or artist holds it and drops emptied sections`() {
        val sections = importReportSections(
            result = ImportResult(
                importedSongFileNames = listOf("a.cho", "b.cho"),
                importedSetlistFileNames = emptyList(),
                skippedFiles = SkippedFile.all(listOf("photo.png"), SkippedFile.Reason.UNSUPPORTED),
                duplicateFileNames = emptyList(),
            ),
            songs = listOf(song("a", artist = "Queen"), song("b")),
            setlists = emptyList(),
        )
        assertEquals(listOf("a.cho"), sections.matching("QUEEN", fold).single().rows.map { it.fileName })
        assertEquals(listOf("photo.png"), sections.matching(" photo ", fold).single().rows.map { it.fileName })
        assertEquals(sections, sections.matching("  ", fold))
        assertTrue(sections.matching("nothing like it", fold).isEmpty())
    }

    @Test
    fun `a search ignores spaces and punctuation the way the library searches do`() {
        val sections = importReportSections(
            result = ImportResult(
                importedSongFileNames = listOf("a.cho", "b.cho"),
                importedSetlistFileNames = emptyList(),
                skippedFiles = emptyList(),
                duplicateFileNames = emptyList(),
            ),
            songs = listOf(song("a", title = "Y.M.C.A."), song("b")),
            setlists = emptyList(),
        )
        assertEquals(listOf("Y.M.C.A."), sections.matching("ymca", fold).single().rows.map { it.title })
        assertEquals(listOf("Y.M.C.A."), sections.matching("y m c a", fold).single().rows.map { it.title })
        assertEquals(sections, sections.matching("...", fold))
    }

    /** A stand-in for the library's folding, which lives in the domain implementation this module cannot reach. */
    private val fold: (String) -> String = { it.lowercase().filter(Char::isLetterOrDigit) }

    private fun song(name: String, artist: String = "", title: String = "Title $name") = Song(
        fileName = "$name.cho", title = title, artist = artist, key = null, transpose = 0,
        tags = emptyList(), languages = emptyList(), coverArtUrl = null, hasChords = false,
        canUpdateFileName = false, lastModified = 0L, size = 0L,
    )
}
