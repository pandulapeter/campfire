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

import com.pandulapeter.campfire.presentation.ui.screens.importReport.finished.sections
import androidx.compose.ui.state.ToggleableState
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.model.importing.ImportChoices
import com.pandulapeter.campfire.data.model.importing.ImportConflictResolution
import com.pandulapeter.campfire.data.model.importing.ImportEntryKey
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.SkippedFile
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReviewSection.Kind
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImportReviewSectionsTest {

    @Test
    fun `the groups come in order and a repeat is counted on the row it follows rather than listed`() {
        val sections = importReviewSections(PLAN, LIBRARY_SONGS, emptyList(), fold)

        assertEquals(listOf(Kind.CONFLICTS, Kind.SONGS, Kind.SETLISTS, Kind.DUPLICATES, Kind.SKIPPED), sections.map { it.kind })
        val songs = sections.first { it.kind == Kind.SONGS }.rows
        assertEquals(listOf("One", "Two"), songs.map { it.title })
        assertEquals(listOf(1, 0), songs.map { it.repeatCount })
        assertEquals(1, sections.first { it.kind == Kind.DUPLICATES }.rows.size)
    }

    @Test
    fun `an archive that could not be opened is listed and counted under a reason of its own`() {
        val plan = PLAN.copy(skippedFiles = PLAN.skippedFiles + SkippedFile("broken.zip", SkippedFile.Reason.UNOPENED_ARCHIVE))

        val sections = importReviewSections(plan, LIBRARY_SONGS, emptyList(), fold)

        assertEquals(listOf(Kind.SKIPPED, Kind.UNOPENED), sections.map { it.kind }.takeLast(2))
        assertEquals(listOf("broken.zip"), sections.last().rows.map { it.fileName })
        assertEquals(listOf("cover.jpg"), sections.first { it.kind == Kind.SKIPPED }.rows.map { it.fileName })
        assertEquals(1, importReviewSummary(plan, ImportChoices()).unopenedCount)
    }

    @Test
    fun `a file of a newer version is listed and counted under a reason of its own`() {
        val plan = PLAN.copy(skippedFiles = PLAN.skippedFiles + SkippedFile("later.setlist.json", SkippedFile.Reason.NEWER_VERSION))

        val sections = importReviewSections(plan, LIBRARY_SONGS, emptyList(), fold)

        assertEquals(listOf("later.setlist.json"), sections.single { it.kind == Kind.NEWER_VERSION }.rows.map { it.fileName })
        assertEquals(listOf("cover.jpg"), sections.single { it.kind == Kind.SKIPPED }.rows.map { it.fileName })
        val summary = importReviewSummary(plan, ImportChoices())
        assertEquals(1, summary.newerVersionCount)
        assertEquals(1, summary.skippedCount)
    }

    @Test
    fun `a file that could not be read is listed and counted under a reason of its own`() {
        val plan = PLAN.copy(skippedFiles = PLAN.skippedFiles + SkippedFile("offline.cho", SkippedFile.Reason.UNREADABLE_FILE))

        val sections = importReviewSections(plan, LIBRARY_SONGS, emptyList(), fold)

        assertEquals(listOf("offline.cho"), sections.single { it.kind == Kind.NOT_READ }.rows.map { it.fileName })
        assertEquals(listOf("cover.jpg"), sections.single { it.kind == Kind.SKIPPED }.rows.map { it.fileName })
        assertEquals(1, importReviewSummary(plan, ImportChoices()).notReadCount)
    }

    @Test
    fun `a taken name names the library song it is about and what is already there has no box`() {
        val sections = importReviewSections(PLAN, LIBRARY_SONGS, emptyList(), fold)

        val conflict = sections.first { it.kind == Kind.CONFLICTS }.rows.single()
        assertEquals(ImportEntryKey(ImportEntryKey.Kind.SONG, 2), conflict.key)
        assertEquals("taken.cho", conflict.libraryFileName)
        assertEquals("The one you have", conflict.libraryTitle)
        val duplicate = sections.first { it.kind == Kind.DUPLICATES }.rows.single()
        assertNull(duplicate.key)
        assertEquals("Library title", duplicate.title)
        assertTrue(sections.first { it.kind == Kind.SKIPPED }.rows.all { it.key == null })
    }

    @Test
    fun `styles are listed in a group of their own and counted as written`() {
        val plan = ImportPlan(
            styles = listOf(
                style("folk_strum.style", "Folk strum", ImportPlan.Status.NEW),
                style("waltz.style", "Waltz", ImportPlan.Status.CONFLICTING),
                style("mine.style", "Mine", ImportPlan.Status.IDENTICAL),
            ),
        )

        val sections = importReviewSections(plan, emptyList(), emptyList(), fold)

        assertEquals(listOf(Kind.CONFLICTS, Kind.STYLES, Kind.DUPLICATES), sections.map { it.kind })
        assertEquals(listOf("Folk strum"), sections.first { it.kind == Kind.STYLES }.rows.map { it.title })
        assertEquals("waltz.style", sections.first { it.kind == Kind.CONFLICTS }.rows.single().libraryFileName)
        val summary = importReviewSummary(plan, ImportChoices())
        assertEquals(2, summary.importCount)
        assertEquals(1, summary.alreadyThereCount)
        assertTrue(summary.hasStyles)
        assertTrue(summary.hasNameTaken)
        assertTrue(plan.hasEntriesToChoose)
    }

    @Test
    fun `a setlist says how many of its songs arrive with it`() {
        val row = importReviewSections(PLAN, LIBRARY_SONGS, emptyList(), fold).first { it.kind == Kind.SETLISTS }.rows.single()

        assertEquals(2, row.setlistSongCount)
        assertEquals(1, row.setlistSongsInImport)
    }

    @Test
    fun `a preview pages through the songs listed - in their order - the one already there included and no setlist`() {
        val sections = importReviewSections(PLAN, LIBRARY_SONGS, emptyList(), fold)

        assertEquals(listOf(2, 0, 1, 3), sections.previewSongIndices)
        assertEquals(listOf(1), sections.matchingReview("two") { it.lowercase() }.previewSongIndices)
    }

    @Test
    fun `each group lists its rows by title with numbers by value rather than in the order the batch brought them`() {
        val titles = listOf("Song 10", "song 2", "Ábc", "Song 1", "Zed", "The Boxer")
        val plan = ImportPlan(
            songs = titles.mapIndexed { index, title -> song(fileName = "$index.cho", title = title, status = ImportPlan.Status.NEW) } +
                song(fileName = "taken.cho", title = "Taken 10", status = ImportPlan.Status.CONFLICTING) +
                song(fileName = "taken2.cho", title = "Taken 9", status = ImportPlan.Status.CONFLICTING),
            skippedFiles = SkippedFile.all(listOf("track 12.mp3", "track 3.mp3"), SkippedFile.Reason.UNSUPPORTED),
        )
        val folded: (String) -> String = { it.lowercase().replace('á', 'a') }

        val sections = importReviewSections(plan, emptyList(), emptyList(), folded)

        assertEquals(listOf(Kind.CONFLICTS, Kind.SONGS, Kind.SKIPPED), sections.map { it.kind })
        assertEquals(listOf("Taken 9", "Taken 10"), sections.first { it.kind == Kind.CONFLICTS }.rows.map { it.title })
        assertEquals(listOf("Ábc", "The Boxer", "Song 1", "song 2", "Song 10", "Zed"), sections.first { it.kind == Kind.SONGS }.rows.map { it.title })
        assertEquals(listOf("track 3.mp3", "track 12.mp3"), sections.first { it.kind == Kind.SKIPPED }.rows.map { it.fileName })
        assertEquals(listOf(7, 6, 2, 5, 3, 1, 0, 4), sections.previewSongIndices)
    }

    @Test
    fun `every row has a key of its own`() {
        val keys = importReviewSections(PLAN, LIBRARY_SONGS, emptyList(), fold).flatMap { it.rows }.map { it.rowKey }

        assertEquals(keys.distinct(), keys)
    }

    @Test
    fun `with everything ticked the summary counts what is written and what is already there`() {
        assertEquals(
            ImportReviewSummary(
                songCount = 3,
                setlistCount = 1,
                styleCount = 0,
                replacedCount = 0,
                numberedCount = 1,
                alreadyThereCount = 1,
                leftOutCount = 0,
                skippedCount = 1,
                newerVersionCount = 0,
                oversizedCount = 0,
                unreadableCount = 0,
                protectedCount = 0,
                sheetMusicCount = 0,
                unopenedCount = 0,
                notReadCount = 0,
                hasStyles = false,
                hasNameTaken = true,
                hasEntriesToChoose = true,
            ),
            importReviewSummary(PLAN, ImportChoices()),
        )
        assertEquals(4, importReviewSummary(PLAN, ImportChoices()).importCount)
    }

    @Test
    fun `a protected document is counted apart from an unreadable one and listed with it`() {
        val plan = ImportPlan(
            skippedFiles = SkippedFile.all(listOf("locked.pdf"), SkippedFile.Reason.PROTECTED_DOCUMENT) +
                SkippedFile.all(listOf("scan.pdf"), SkippedFile.Reason.UNREADABLE_DOCUMENT),
        )

        val summary = importReviewSummary(plan, ImportChoices())
        val section = importReviewSections(plan, emptyList(), emptyList(), fold).single()

        assertEquals(1, summary.protectedCount)
        assertEquals(1, summary.unreadableCount)
        assertEquals(Kind.UNREADABLE, section.kind)
        assertEquals(listOf("locked.pdf", "scan.pdf"), section.rows.map { it.fileName })
    }

    @Test
    fun `an unticked conflict is left out rather than numbered`() {
        val summary = importReviewSummary(PLAN, ImportChoices(leftOut = setOf(CONFLICT)))

        assertEquals(2, summary.songCount)
        assertEquals(0, summary.numberedCount)
        assertEquals(1, summary.leftOutCount)
    }

    @Test
    fun `a conflict replaced is counted as replaced and named by the confirmation`() {
        val choices = ImportChoices(conflictResolutions = mapOf(CONFLICT to ImportConflictResolution.REPLACE))

        assertEquals(1, importReviewSummary(PLAN, choices).replacedCount)
        assertEquals(1, replaceCount(PLAN, choices))
        assertEquals(0, replaceCount(PLAN, choices.copy(leftOut = setOf(CONFLICT))))
    }

    @Test
    fun `the setlist alone writes one file`() {
        val choices = ImportChoices(leftOut = (0..2).map { ImportEntryKey(ImportEntryKey.Kind.SONG, it) }.toSet())

        val summary = importReviewSummary(PLAN, choices)
        assertEquals(1, summary.importCount)
        assertEquals(3, summary.leftOutCount)
    }

    @Test
    fun `which counts the summary has a line for does not change with the ticks`() {
        val everything = importReviewSummary(PLAN, ImportChoices())
        val nothing = importReviewSummary(PLAN, ImportChoices(leftOut = PLAN.songs.indices.map { ImportEntryKey(ImportEntryKey.Kind.SONG, it) }.toSet()))

        assertEquals(everything.hasNameTaken, nothing.hasNameTaken)
        assertEquals(everything.hasEntriesToChoose, nothing.hasEntriesToChoose)
    }

    @Test
    fun `a group’s box is ticked or empty or in between by the rows it holds`() {
        val rows = importReviewSections(PLAN, LIBRARY_SONGS, emptyList(), fold).first { it.kind == Kind.SONGS }.rows

        assertEquals(ToggleableState.On, groupBoxState(rows, ImportChoices()))
        assertEquals(ToggleableState.Indeterminate, groupBoxState(rows, ImportChoices(leftOut = setOf(rows.first().key!!))))
        assertEquals(ToggleableState.Off, groupBoxState(rows, ImportChoices(leftOut = rows.mapNotNull { it.key }.toSet())))
    }

    @Test
    fun `a search narrows a group and its box speaks for the rows it shows`() {
        val sections = importReviewSections(PLAN, LIBRARY_SONGS, emptyList(), fold).matchingReview("two", fold)

        val songs = sections.single { it.kind == Kind.SONGS }.rows
        assertEquals(listOf("Two"), songs.map { it.title })
        val leftOut = ImportChoices(leftOut = setOf(ImportEntryKey(ImportEntryKey.Kind.SONG, 0)))
        assertEquals(ToggleableState.On, groupBoxState(songs, leftOut))
    }

    @Test
    fun `the group’s choice is what every row comes to`() {
        val rows = listOf(conflictRow(FIRST_TAKEN), conflictRow(SECOND_TAKEN))
        val replace = ImportConflictResolution.REPLACE

        assertEquals(ImportConflictResolution.KEEP_BOTH, groupConflictResolution(rows, ImportChoices()))
        assertNull(groupConflictResolution(rows, ImportChoices(conflictResolutions = mapOf(FIRST_TAKEN to replace))))
        assertEquals(replace, groupConflictResolution(rows, ImportChoices(conflictResolutions = mapOf(FIRST_TAKEN to replace, SECOND_TAKEN to replace))))
        assertEquals(replace, groupConflictResolution(rows.take(1), ImportChoices(conflictResolutions = mapOf(FIRST_TAKEN to replace))))
    }

    @Test
    fun `choosing for the whole group drops the rows’ own choices`() {
        val choices = ImportChoices(conflictResolutions = mapOf(FIRST_TAKEN to ImportConflictResolution.REPLACE))
            .withGroupResolution(keys = listOf(FIRST_TAKEN, SECOND_TAKEN), isFiltered = false, resolution = ImportConflictResolution.KEEP_BOTH)

        assertEquals(ImportConflictResolution.KEEP_BOTH, choices.resolutionOf(FIRST_TAKEN))
        assertEquals(ImportConflictResolution.KEEP_BOTH, choices.resolutionOf(SECOND_TAKEN))
        assertTrue(choices.conflictResolutions.isEmpty())
    }

    @Test
    fun `choosing for a narrowed group sets only the matching rows`() {
        val choices = ImportChoices().withGroupResolution(keys = listOf(FIRST_TAKEN), isFiltered = true, resolution = ImportConflictResolution.REPLACE)

        assertEquals(ImportConflictResolution.REPLACE, choices.resolutionOf(FIRST_TAKEN))
        assertEquals(ImportConflictResolution.KEEP_BOTH, choices.resolutionOf(SECOND_TAKEN))
    }

    @Test
    fun `a plan of nothing but files already there has nothing to choose`() {
        assertTrue(PLAN.hasEntriesToChoose)
        assertFalse(ImportPlan(songs = listOf(PLAN.songs[3]), skippedFiles = SkippedFile.all(listOf("x.mp3"), SkippedFile.Reason.UNSUPPORTED)).hasEntriesToChoose)
    }

    @Test
    fun `a setlist whose name is taken is told from the library’s by the days of both`() {
        val taken = PLAN.setlists.single().copy(status = ImportPlan.Status.CONFLICTING, replacesFileName = "gig_2.setlist.json")
        val library = listOf(
            taken.setlist.copy(date = LocalDate(2026, 1, 1)),
            taken.setlist.copy(fileName = "gig_2.setlist.json", date = LocalDate(2026, 2, 2)),
        )
        fun rowOf(entry: ImportPlan.SetlistEntry) = importReviewSections(ImportPlan(setlists = listOf(entry)), songs = emptyList(), setlists = library, normalize = fold).single().rows.single()

        rowOf(taken).let { row ->
            assertEquals("gig_2.setlist.json", row.libraryFileName)
            assertEquals(LocalDate(2026, 10, 13) to LocalDate(2026, 2, 2), row.setlistDate to row.librarySetlistDate)
        }
        // A file naming no day has only the one it is imported on.
        assertEquals(null, rowOf(taken.copy(isDated = false)).setlistDate)
    }

    private val fold: (String) -> String = { it.lowercase().filter(Char::isLetterOrDigit) }

    private companion object {
        val CONFLICT = ImportEntryKey(ImportEntryKey.Kind.SONG, 2)
        val FIRST_TAKEN = ImportEntryKey(ImportEntryKey.Kind.SONG, 0)
        val SECOND_TAKEN = ImportEntryKey(ImportEntryKey.Kind.SONG, 1)

        fun conflictRow(key: ImportEntryKey) = ImportReviewRow(key = key, rowKey = "song_${key.index}", fileName = "taken_${key.index}.cho")

        val PLAN = ImportPlan(
            songs = listOf(
                song(fileName = "one.cho", title = "One", status = ImportPlan.Status.NEW),
                song(fileName = "two.cho", title = "Two", status = ImportPlan.Status.NEW),
                song(fileName = "taken.cho", title = "Taken", status = ImportPlan.Status.CONFLICTING),
                song(fileName = "there.cho", title = "There", status = ImportPlan.Status.IDENTICAL),
                song(fileName = "one.cho", title = "One", status = ImportPlan.Status.IDENTICAL, sourceFileName = "copy of one.cho", repeatedEntryIndex = 0),
            ),
            setlists = listOf(
                ImportPlan.SetlistEntry(
                    fileName = "gig.setlist.json",
                    setlist = Setlist(
                        fileName = "gig.setlist.json",
                        title = "Gig",
                        description = "",
                        date = LocalDate(2026, 10, 13),
                        isArchived = false,
                        entries = listOf(Setlist.Entry("one.cho"), Setlist.Entry("elsewhere.cho")),
                        size = 0,
                    ),
                    status = ImportPlan.Status.NEW,
                    sourceFileName = "gig.setlist.json",
                ),
            ),
            skippedFiles = SkippedFile.all(listOf("cover.jpg"), SkippedFile.Reason.UNSUPPORTED),
        )

        val LIBRARY_SONGS = listOf(librarySong("taken.cho", "The one you have"), librarySong("there.cho", "Library title"))

        fun song(
            fileName: String,
            title: String,
            status: ImportPlan.Status,
            sourceFileName: String = fileName,
            repeatedEntryIndex: Int? = null,
        ) = ImportPlan.SongEntry(
            fileName = fileName,
            text = "{title: $title}",
            status = status,
            sourceFileName = sourceFileName,
            repeatedEntryIndex = repeatedEntryIndex,
            title = title,
        )

        fun librarySong(fileName: String, title: String) = Song(
            fileName = fileName, title = title, artist = "", key = null, transpose = 0,
            tags = emptyList(), languages = emptyList(), coverArtUrl = null, hasChords = false,
            canUpdateFileName = false, lastModified = 0L, size = 0L,
        )

        fun style(fileName: String, name: String, status: ImportPlan.Status) = ImportPlan.StyleEntry(
            fileName = fileName,
            style = LibraryStyle(fileName = fileName, name = name, text = "", size = 0),
            status = status,
            sourceFileName = fileName,
        )
    }
}
