/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.importing

import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportResult
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.SkippedFile
import com.pandulapeter.campfire.data.model.setlist.Setlist
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImportOutcomeTest {

    @Test
    fun `an import the user started is shown on the import screen while it is read`() {
        assertTrue(requestOf("a.cho", "b.cho", shouldOpenSong = false).isReportedWhileRead(areSongsEnabled = true))
    }

    @Test
    fun `a single song file is read behind no screen - wherever it came from`() {
        assertFalse(requestOf("a.cho", shouldOpenSong = true).isReportedWhileRead(areSongsEnabled = true))
        assertFalse(requestOf("a.cho", shouldOpenSong = false).isReportedWhileRead(areSongsEnabled = true))
    }

    @Test
    fun `an archive or a document is shown on the import screen while it is read`() {
        assertTrue(requestOf("library.zip", shouldOpenSong = true).isReportedWhileRead(areSongsEnabled = true))
        assertTrue(requestOf("sheet.pdf", shouldOpenSong = false).isReportedWhileRead(areSongsEnabled = true))
    }

    @Test
    fun `pictures alone are read behind no screen and a picture beside anything else is shown`() {
        assertFalse(requestOf("photo.jpg", shouldOpenSong = true).isReportedWhileRead(areSongsEnabled = true))
        assertFalse(requestOf("page 1.PNG", "page 2.jpeg", shouldOpenSong = false).isReportedWhileRead(areSongsEnabled = true))
        assertTrue(requestOf("photo.jpg", "a.cho", shouldOpenSong = false).isReportedWhileRead(areSongsEnabled = true))
        assertTrue(requestOf("photo.jpg", shouldOpenSong = true).isReportedWhileRead(areSongsEnabled = false))
    }

    @Test
    fun `a text pasted as a new song is shown on the import screen while it is read - untitled by its file name`() {
        val request = requestOf("Song.txt", shouldOpenSong = false, isNewSongFromText = true)
        assertTrue(request.isReportedWhileRead(areSongsEnabled = true))
        assertEquals(ImportReport.Loading(sourceName = null, isText = true), request.loadingReport)
    }

    @Test
    fun `an import that asks for no review is not shown while it is read`() {
        assertFalse(requestOf("library.zip", shouldOpenSong = false, shouldReview = false).isReportedWhileRead(areSongsEnabled = true))
    }

    @Test
    fun `with the songs switched off a single song file is shown on the import screen - the demo library still not`() {
        assertTrue(requestOf("a.cho", shouldOpenSong = true).isReportedWhileRead(areSongsEnabled = false))
        assertFalse(requestOf("library.zip", shouldOpenSong = false, shouldReview = false).isReportedWhileRead(areSongsEnabled = false))
    }

    @Test
    fun `an import with everything written is clean - duplicates included`() {
        assertTrue(ImportResult(importedSongFileNames = listOf("a.cho"), duplicateFileNames = listOf("b.cho")).isClean)
    }

    @Test
    fun `an import that left a file out or failed is not clean`() {
        assertFalse(ImportResult(leftOutFileNames = listOf("a.cho")).isClean)
        assertFalse(ImportResult(skippedFiles = SkippedFile.all(listOf("a.txt"), SkippedFile.Reason.UNSUPPORTED)).isClean)
        assertFalse(ImportResult(skippedFiles = SkippedFile.all(listOf("a.pdf"), SkippedFile.Reason.OVERSIZED)).isClean)
        assertFalse(ImportResult(skippedFiles = SkippedFile.all(listOf("a.docx"), SkippedFile.Reason.UNREADABLE_DOCUMENT)).isClean)
        assertFalse(ImportResult(skippedFiles = SkippedFile.all(listOf("a.zip"), SkippedFile.Reason.UNOPENED_ARCHIVE)).isClean)
        assertFalse(ImportResult(failure = ImportResult.Failure.OTHER).isClean)
        assertFalse(ImportResult(songsWithFilesLeftOut = listOf(ImportResult.SongWithFilesLeftOut("a.cho", pictureCount = 1, attachmentCount = 0))).isClean)
    }

    @Test
    fun `a plan counts every file it has something to say about`() {
        val plan = ImportPlan(
            skippedFiles = SkippedFile.all(listOf("a.txt"), SkippedFile.Reason.UNSUPPORTED) +
                SkippedFile.all(listOf("b.pdf", "c.pdf"), SkippedFile.Reason.OVERSIZED) +
                SkippedFile.all(listOf("d.docx"), SkippedFile.Reason.UNREADABLE_DOCUMENT) +
                SkippedFile.all(listOf("e.zip"), SkippedFile.Reason.UNOPENED_ARCHIVE),
        )

        assertEquals(5, plan.entryCount)
    }

    @Test
    fun `a batch of one new song is previewed - a taken name included`() {
        assertTrue(ImportPlan(songs = listOf(entry(ImportPlan.Status.NEW))).isPreviewed)
        assertTrue(ImportPlan(songs = listOf(entry(ImportPlan.Status.CONFLICTING))).isPreviewed)
        assertNull(ImportPlan(songs = listOf(entry(ImportPlan.Status.CONFLICTING))).librarySong)
    }

    @Test
    fun `a batch of one song the library holds as it is is opened rather than previewed`() {
        val plan = ImportPlan(songs = listOf(entry(ImportPlan.Status.IDENTICAL)))

        assertFalse(plan.isPreviewed)
        assertEquals(plan.songs.single(), plan.librarySong)
    }

    @Test
    fun `a batch that only puts back missing files is not reviewed`() {
        val restoring = entry(ImportPlan.Status.IDENTICAL).copy(isRestoringFiles = true)

        assertTrue(ImportPlan(songs = listOf(restoring, restoring), skippedFiles = SkippedFile.all(listOf("other.mp3"), SkippedFile.Reason.UNSUPPORTED)).isInLibrary)
        assertFalse(ImportPlan(songs = listOf(restoring, entry(ImportPlan.Status.NEW))).isInLibrary)
        assertFalse(ImportPlan(songs = listOf(entry(ImportPlan.Status.IDENTICAL), entry(ImportPlan.Status.IDENTICAL))).isInLibrary)
    }

    @Test
    fun `a batch of one setlist the library holds as it is - songs and all - is the library’s setlist`() {
        val setlist = setlistEntry(ImportPlan.Status.IDENTICAL)

        assertEquals(setlist, ImportPlan(songs = listOf(entry(ImportPlan.Status.IDENTICAL)), setlists = listOf(setlist)).librarySetlist)
        assertNull(ImportPlan(songs = listOf(entry(ImportPlan.Status.CONFLICTING)), setlists = listOf(setlist)).librarySetlist)
        assertNull(ImportPlan(songs = listOf(entry(ImportPlan.Status.NEW)), setlists = listOf(setlist)).librarySetlist)
        assertNull(ImportPlan(setlists = listOf(setlistEntry(ImportPlan.Status.CONFLICTING))).librarySetlist)
        assertNull(ImportPlan(setlists = listOf(setlist, setlist)).librarySetlist)
        assertNull(ImportPlan(setlists = listOf(setlist), skippedFiles = SkippedFile.all(listOf("a.txt"), SkippedFile.Reason.UNSUPPORTED)).librarySetlist)
    }

    @Test
    fun `a batch of one song with anything else in it is reviewed rather than previewed`() {
        assertFalse(ImportPlan(songs = listOf(entry(ImportPlan.Status.NEW), entry(ImportPlan.Status.NEW))).isPreviewed)
        assertFalse(ImportPlan(songs = listOf(entry(ImportPlan.Status.NEW)), skippedFiles = SkippedFile.all(listOf("a.txt"), SkippedFile.Reason.UNSUPPORTED)).isPreviewed)
        assertNull(ImportPlan(songs = listOf(entry(ImportPlan.Status.IDENTICAL)), skippedFiles = SkippedFile.all(listOf("b.pdf"), SkippedFile.Reason.UNREADABLE_DOCUMENT)).librarySong)
    }

    private fun entry(status: ImportPlan.Status) = ImportPlan.SongEntry(fileName = "a.cho", text = "{title: A}", status = status, sourceFileName = "a.cho")

    private fun setlistEntry(status: ImportPlan.Status) = ImportPlan.SetlistEntry(
        fileName = "gig.setlist.json",
        setlist = Setlist(
            fileName = "gig.setlist.json",
            title = "Gig",
            description = "",
            date = LocalDate(2026, 11, 4),
            isArchived = false,
            entries = listOf(Setlist.Entry(songFileName = "a.cho")),
            size = 0,
        ),
        status = status,
        sourceFileName = "gig.setlist.json",
    )

    private fun requestOf(
        vararg names: String,
        shouldOpenSong: Boolean,
        shouldReview: Boolean = true,
        isNewSongFromText: Boolean = false,
    ) = ImportRequest(
        source = ImportSource.Files(names.map { ImportedFile(name = it, bytes = ByteArray(0)) }),
        shouldAnnounceResult = true,
        shouldOpenSong = shouldOpenSong,
        shouldReview = shouldReview,
        isNewSongFromText = isNewSongFromText,
    )
}
