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

import com.pandulapeter.campfire.data.model.importing.ImportChoices
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.importing.SkippedFile
import com.pandulapeter.campfire.data.model.setlist.Setlist
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ImportReportTest {

    @Test
    fun `the import screen draws its own progress only while it reads or writes the files`() {
        assertTrue(ImportReport.Loading(sourceName = "songs.zip").drawsItsOwnProgress)
        assertTrue(ImportReport.Importing.drawsItsOwnProgress)
        assertFalse(ImportReport.Failed(reason = ImportFailure.UNREADABLE, sourceName = null).drawsItsOwnProgress)
        assertFalse(ImportReport.Review(plan = ImportPlan(), choices = ImportChoices(), isDemoLibrary = false).drawsItsOwnProgress)
        assertFalse(ImportReport.Finished(null).drawsItsOwnProgress)
        assertFalse((null as ImportReport?).drawsItsOwnProgress)
    }

    @Test
    fun `a shared link’s review is named by the setlist or the one song it holds not by its download`() {
        val setlist = Setlist(
            fileName = "night.setlist.json", title = "Campfire night", description = "", date = LocalDate(2026, 10, 21),
            isArchived = false, entries = emptyList(), size = 0,
        )
        val songs = listOf(song("a.cho", "Riverlight"), song("b.cho", "Wonderwall"))
        val withSetlist = ImportPlan(
            songs = songs,
            setlists = listOf(ImportPlan.SetlistEntry("night.setlist.json", setlist, ImportPlan.Status.NEW, "night.setlist.json")),
            sourceNames = listOf("abcdefghijklmnop.zip"),
        )
        assertEquals("Campfire night", review(withSetlist, sharedLinkTitle = "Old title").subtitleName)
        assertEquals("Riverlight", review(ImportPlan(songs = songs.take(1)), sharedLinkTitle = "Old title").subtitleName)
        assertEquals("Old title", review(ImportPlan(songs = songs), sharedLinkTitle = "Old title").subtitleName)
        assertEquals("abcdefghijklmnop.zip", review(withSetlist, sharedLinkTitle = null).subtitleName)
    }

    @Test
    fun `a pasted text’s review names no file`() {
        val plan = ImportPlan(songs = listOf(song("a.cho", "Riverlight"), song("b.cho", "Wonderwall")), sourceNames = listOf("untitled.txt"))
        val files = ImportSource.Files(listOf(ImportedFile(name = "untitled.txt", bytes = ByteArray(0))))
        fun ImportRequest.subtitle() = reviewOf(plan = plan, recorded = null, sharedLinkTitle = null, isSongPreview = false).subtitleName
        assertNull(ImportRequest(source = files, isNewSongFromText = true).subtitle())
        assertEquals("untitled.txt", ImportRequest(source = files).subtitle())
    }

    @Test
    fun `a review of several files counts them - the skipped ones included - rather than naming them`() {
        val plan = ImportPlan(songs = listOf(song("a.cho", "Riverlight")), skippedFiles = SkippedFile.all(listOf("cover.jpg"), SkippedFile.Reason.UNSUPPORTED), sourceNames = listOf("a.cho", "cover.jpg"))
        assertNull(review(plan, sharedLinkTitle = null).subtitleName)
        assertEquals(2, review(plan, sharedLinkTitle = null).sourceCount)
        assertEquals("a.cho", review(plan.copy(sourceNames = listOf("a.cho")), sharedLinkTitle = null).subtitleName)
    }

    @Test
    fun `what waits behind the onboarding is named while it is read and reviewed and not once it failed`() {
        assertEquals("Campfire night", ImportReport.Loading(sourceName = "Campfire night").waitingName)
        assertNull(ImportReport.Loading(sourceName = "a.cho", sourceCount = 2).waitingName)
        assertNull(ImportReport.Loading(sourceName = "untitled.txt", isText = true).waitingName)
        val review = review(ImportPlan(songs = listOf(song("a.cho", "Riverlight"))), sharedLinkTitle = "Campfire night")
        assertEquals("Riverlight", review.waitingName)
        assertNull(review.copy(isDemoLibrary = true).waitingName)
        assertNull(ImportReport.Failed(reason = ImportFailure.UNREADABLE, sourceName = "Campfire night").waitingName)
    }

    private fun review(plan: ImportPlan, sharedLinkTitle: String?) =
        ImportReport.Review(plan = plan, choices = ImportChoices(), isDemoLibrary = false, sharedLinkTitle = sharedLinkTitle)

    private fun song(fileName: String, title: String) =
        ImportPlan.SongEntry(fileName = fileName, text = "", status = ImportPlan.Status.NEW, sourceFileName = fileName, title = title)
}
