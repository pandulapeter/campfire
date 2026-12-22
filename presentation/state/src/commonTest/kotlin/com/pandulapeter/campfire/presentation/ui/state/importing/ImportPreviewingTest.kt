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
import com.pandulapeter.campfire.data.model.importing.ImportConflictResolution
import com.pandulapeter.campfire.data.model.importing.ImportEntryKey
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.presentation.ui.navigation.ImportPreview
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImportPreviewingTest {

    @Test
    fun `a preview over the review pages through the rows it was opened on then what joined since`() {
        val plan = ImportPlan(songs = listOf(entry("a.cho"), entry("b.cho"), entry("c.cho"), entry("d.cho"), entry("e.cho", repeatedEntryIndex = 3)))
        val preview = ImportPreview(songIndices = listOf(1, 0), planSongCount = 2, isReviewPager = true, reviewId = "review")

        assertEquals(listOf(1, 0, 2, 3), importPreviewSongIndices(preview, plan))
    }

    @Test
    fun `a page names no library file and every entry of every review its own`() {
        val names = listOf(importPreviewFileName("a", 0), importPreviewFileName("a", 1), importPreviewFileName("b", 0))
        assertTrue(names.none { it.endsWith(".cho") })
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun `a page name is told from a library name and by its review`() {
        assertTrue(isImportPreviewFileName(importPreviewFileName("a", 0)))
        assertTrue(isImportPreviewFileName(importPreviewFileName("b", 3)))
        assertTrue(isImportPreviewFileName(importPreviewFileName("a", 0), reviewId = "a"))
        assertFalse(isImportPreviewFileName(importPreviewFileName("b", 0), reviewId = "a"))
        assertFalse(isImportPreviewFileName("a.cho"))
        assertFalse(isImportPreviewFileName("a.cho", reviewId = "a"))
    }

    @Test
    fun `a preview’s song is read from its text - titled by the file it came in where the text names no title`() {
        val song = importPreviewSongOf(entry("untitled.cho", text = "{key: G}\n{tempo: 96}\n[G]Hello", title = "Untitled"), importPreviewFileName("review", 0))

        assertEquals("Untitled", song.title)
        assertEquals("G", song.key)
        assertEquals(96, song.tempo)
        assertTrue(song.hasChords)
        assertNull(song.coverArtUrl)
        assertEquals(importPreviewFileName("review", 0), song.fileName)
    }

    @Test
    fun `a page’s choice follows the choices its row reads`() {
        val key = ImportEntryKey(ImportEntryKey.Kind.SONG, 0)
        val left = ImportChoices(leftOut = setOf(key))
        val replaced = ImportChoices(conflictResolutions = mapOf(key to ImportConflictResolution.REPLACE))

        assertEquals(ImportPreviewPageChoice.AlreadyInLibrary, importPreviewPageChoiceOf(entry("a.cho", status = ImportPlan.Status.IDENTICAL), key, left))
        assertEquals(ImportPreviewPageChoice.New(isChosen = false), importPreviewPageChoiceOf(entry("a.cho"), key, left))
        assertEquals(
            ImportPreviewPageChoice.NameTaken(isChosen = true, resolution = ImportConflictResolution.REPLACE),
            importPreviewPageChoiceOf(entry("a.cho", status = ImportPlan.Status.CONFLICTING), key, replaced),
        )
    }

    @Test
    fun `the preview of a free name has one button which Ctrl S presses`() {
        val actions = importPreviewActionsOf(review(entry("a.cho")), isReviewPager = false)

        assertEquals(ImportPreviewActions(ImportPreviewAction.IMPORT), actions)
        assertEquals(ImportPreviewAction.IMPORT, actions?.saveShortcutAction)
    }

    @Test
    fun `the preview of a taken name offers the copy first and Replace beside it`() {
        val actions = importPreviewActionsOf(review(entry("a.cho", status = ImportPlan.Status.CONFLICTING)), isReviewPager = false)

        assertEquals(ImportPreviewActions(ImportPreviewAction.IMPORT_AS_COPY, ImportPreviewAction.REPLACE), actions)
        assertEquals(ImportPreviewAction.IMPORT_AS_COPY, actions?.saveShortcutAction)
    }

    @Test
    fun `a shared link imported here before offers Replace first which Ctrl S never presses`() {
        val actions = importPreviewActionsOf(review(entry("a.cho", status = ImportPlan.Status.CONFLICTING), sharedLinkUpdateCount = 1), isReviewPager = false)

        assertEquals(ImportPreviewActions(ImportPreviewAction.REPLACE, ImportPreviewAction.IMPORT_AS_COPY), actions)
        assertNull(actions?.saveShortcutAction)
    }

    @Test
    fun `a followable link offers Follow beside every import and never through Ctrl S`() {
        val free = importPreviewActionsOf(review(entry("a.cho")), isReviewPager = false, canFollow = true)
        val taken = importPreviewActionsOf(review(entry("a.cho", status = ImportPlan.Status.CONFLICTING)), isReviewPager = false, canFollow = true)

        assertEquals(ImportPreviewActions(ImportPreviewAction.IMPORT, offersFollow = true), free)
        assertEquals(ImportPreviewAction.IMPORT, free?.saveShortcutAction)
        assertEquals(ImportPreviewActions(ImportPreviewAction.IMPORT_AS_COPY, ImportPreviewAction.REPLACE, offersFollow = true), taken)
        assertEquals(false, importPreviewActionsOf(review(entry("a.cho"), entry("b.cho")), isReviewPager = true, canFollow = true)?.offersFollow)
    }

    @Test
    fun `a preview over the review has the review’s Import and none where nothing can be ticked`() {
        assertEquals(ImportPreviewActions(ImportPreviewAction.IMPORT_REVIEW), importPreviewActionsOf(review(entry("a.cho"), entry("b.cho")), isReviewPager = true))
        assertNull(importPreviewActionsOf(review(entry("a.cho", status = ImportPlan.Status.IDENTICAL)), isReviewPager = true))
    }

    @Test
    fun `a song brought with a style the library lacks is reviewed so the style is listed before it is written`() {
        val newStyle = style("swing.style", ImportPlan.Status.NEW)

        assertFalse(ImportPlan(songs = listOf(entry("a.cho")), styles = listOf(newStyle)).isPreviewed)
        assertFalse(ImportPlan(songs = listOf(entry("a.cho", status = ImportPlan.Status.IDENTICAL)), styles = listOf(newStyle)).isInLibrary)
        assertFalse(
            ImportPlan(songs = listOf(entry("a.cho", status = ImportPlan.Status.IDENTICAL, isRestoringFiles = true)), styles = listOf(newStyle)).isInLibrary,
        )
        assertFalse(
            ImportPlan(
                songs = listOf(entry("a.cho", status = ImportPlan.Status.IDENTICAL)),
                setlists = listOf(setlistEntry()),
                styles = listOf(newStyle),
            ).isInLibrary,
        )
    }

    @Test
    fun `a style the library already holds as it is changes nothing about how its song is shown`() {
        val identicalStyle = style("swing.style", ImportPlan.Status.IDENTICAL)

        assertTrue(ImportPlan(songs = listOf(entry("a.cho")), styles = listOf(identicalStyle)).isPreviewed)
        assertTrue(ImportPlan(songs = listOf(entry("a.cho", status = ImportPlan.Status.IDENTICAL)), styles = listOf(identicalStyle)).isInLibrary)
        assertTrue(
            ImportPlan(
                songs = listOf(entry("a.cho", status = ImportPlan.Status.IDENTICAL)),
                setlists = listOf(setlistEntry()),
                styles = listOf(identicalStyle),
            ).isInLibrary,
        )
    }

    private fun style(fileName: String, status: ImportPlan.Status) = ImportPlan.StyleEntry(
        fileName = fileName,
        style = LibraryStyle(fileName = fileName, name = fileName, text = "", size = 0),
        status = status,
        sourceFileName = fileName,
    )

    private fun setlistEntry() = ImportPlan.SetlistEntry(
        fileName = "set.setlist.json",
        setlist = Setlist(
            fileName = "set.setlist.json",
            title = "Set",
            description = "",
            date = LocalDate(2026, 1, 1),
            isArchived = false,
            entries = listOf(Setlist.Entry(songFileName = "a.cho")),
            size = 0,
        ),
        status = ImportPlan.Status.IDENTICAL,
        sourceFileName = "set.setlist.json",
    )

    private fun review(vararg entries: ImportPlan.SongEntry, sharedLinkUpdateCount: Int = 0) = ImportReport.Review(
        plan = ImportPlan(songs = entries.toList()),
        choices = ImportChoices(),
        isDemoLibrary = false,
        sharedLinkUpdateCount = sharedLinkUpdateCount,
        isSongPreview = entries.size == 1,
    )

    private fun entry(
        fileName: String,
        status: ImportPlan.Status = ImportPlan.Status.NEW,
        text: String = "{title: $fileName}",
        title: String = fileName,
        repeatedEntryIndex: Int? = null,
        isRestoringFiles: Boolean = false,
    ) = ImportPlan.SongEntry(
        fileName = fileName,
        text = text,
        status = status,
        sourceFileName = fileName,
        repeatedEntryIndex = repeatedEntryIndex,
        title = title,
        isRestoringFiles = isRestoringFiles,
    )
}
