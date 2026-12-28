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
import com.pandulapeter.campfire.data.model.importing.ImportedImage
import com.pandulapeter.campfire.data.model.importing.SkippedFile
import com.pandulapeter.campfire.data.model.importing.namesOf
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ImportPlanAdditionTest {

    @Test
    fun `an added batch comes after every entry under review which keep their places`() {
        val plan = plan(songs = listOf(song("a.cho"), song("b.cho")), sourceNames = listOf("first.zip"))
        val added = plan(songs = listOf(song("c.cho", origin = 0)), sourceNames = listOf("second.zip"))
        val merged = plan.withAdded(added)
        assertEquals(listOf("a.cho", "b.cho", "c.cho"), merged.songs.map { it.fileName })
        assertEquals(1, merged.songs[2].origin)
        assertEquals(listOf("first.zip", "second.zip"), merged.sourceNames)
    }

    @Test
    fun `the same batch added again changes nothing`() {
        val plan = plan(
            songs = listOf(song("a.cho"), song("b.cho", status = ImportPlan.Status.IDENTICAL)),
            setlists = listOf(setlist("set.setlist.json", "a.cho")),
            skipped = listOf("cover.jpg"),
            sourceNames = listOf("backup.zip"),
        )
        assertSame(plan, plan.withAdded(plan))
    }

    @Test
    fun `a song already under review under another file name is not listed again`() {
        val plan = plan(songs = listOf(song("a.cho", text = "{title: A}")))
        val merged = plan.withAdded(plan(songs = listOf(song("a.cho", text = "{title: A}", sourceFileName = "A (copy).cho"), song("b.cho"))))
        assertEquals(listOf("a.cho", "b.cho"), merged.songs.map { it.fileName })
    }

    @Test
    fun `a song already under review takes the files it lacks from the same song added`() {
        fun picture(source: String, isBrought: Boolean) =
            ImportPlan.SongImage(source, name = source.takeIf { isBrought }, content = null, problem = if (isBrought) null else ImportedImage.Problem.MISSING)
        val plan = plan(songs = listOf(song("a.cho").copy(images = listOf(picture("one.png", isBrought = false), picture("two.png", isBrought = true)))))
        val added = plan(songs = listOf(song("a.cho").copy(images = listOf(picture("one.png", isBrought = true), picture("two.png", isBrought = false), picture("three.png", isBrought = true)))))
        val merged = plan.withAdded(added)
        assertEquals(setOf("one.png", "two.png", "three.png"), merged.songs.single().images.map { it.name }.toSet())
        assertEquals(3, merged.songs.single().images.size)
        assertSame(merged, merged.withAdded(added))
    }

    @Test
    fun `a repeat within the added batch follows its first copy to its new place`() {
        val plan = plan(songs = listOf(song("a.cho")))
        val added = plan(songs = listOf(song("b.cho"), song("b.cho", status = ImportPlan.Status.IDENTICAL, repeatedEntryIndex = 0)))
        assertEquals(listOf(null, null, 1), plan.withAdded(added).songs.map { it.repeatedEntryIndex })
    }

    @Test
    fun `a song an added setlist names stays as an unlisted repeat of the entry it matches`() {
        val plan = plan(songs = listOf(song("a.cho", sourceFileName = "A.cho")))
        val added = plan(songs = listOf(song("a.cho", sourceFileName = "Song A.cho")), setlists = listOf(setlist("set.setlist.json", "Song A.cho")))
        val merged = plan.withAdded(added)
        assertEquals(2, merged.songs.size)
        assertEquals(0, merged.songs[1].repeatedEntryIndex)
        assertEquals(ImportPlan.Status.IDENTICAL, merged.songs[1].status)
        assertEquals(1, merged.setlists.size)
    }

    @Test
    fun `an encore an added setlist names stays a song of its own beside the one under review`() {
        val plan = plan(songs = listOf(song("a.cho")))
        val added = plan(
            songs = listOf(song("a.cho"), song("a.cho", sourceFileName = "a_2.cho")),
            setlists = listOf(setlist("set.setlist.json", "a.cho", "a_2.cho")),
        )
        val merged = plan.withAdded(added)
        assertEquals(listOf(null, 0, null), merged.songs.map { it.repeatedEntryIndex })
        assertSame(merged, merged.withAdded(added))
    }

    @Test
    fun `a name the review already asks about is asked about once - the added song going in numbered`() {
        val plan = plan(songs = listOf(song("a.cho", text = "{title: A}\none", status = ImportPlan.Status.CONFLICTING)))
        val merged = plan.withAdded(plan(songs = listOf(song("a.cho", text = "{title: A}\ntwo", status = ImportPlan.Status.CONFLICTING))))
        assertEquals(listOf(ImportPlan.Status.CONFLICTING, ImportPlan.Status.NEW), merged.songs.map { it.status })
    }

    @Test
    fun `a question about a library file the added batch brings back unchanged is no longer asked`() {
        val plan = plan(songs = listOf(song("a.cho", text = "{title: A}\nother", status = ImportPlan.Status.CONFLICTING)))
        val merged = plan.withAdded(plan(songs = listOf(song("a.cho", text = "{title: A}", status = ImportPlan.Status.IDENTICAL))))
        assertEquals(listOf(ImportPlan.Status.NEW, ImportPlan.Status.IDENTICAL), merged.songs.map { it.status })
        assertFalse(merged.isConflicting(ImportEntryKey(ImportEntryKey.Kind.SONG, 0)))
    }

    @Test
    fun `a setlist under review is not listed again and a second question about a setlist name goes in numbered`() {
        val plan = plan(setlists = listOf(setlist("set.setlist.json", "a.cho", status = ImportPlan.Status.CONFLICTING)))
        val added = plan(
            setlists = listOf(
                setlist("set.setlist.json", "a.cho", status = ImportPlan.Status.CONFLICTING),
                setlist("set.setlist.json", "b.cho", status = ImportPlan.Status.CONFLICTING),
            ),
        )
        val merged = plan.withAdded(added)
        assertEquals(listOf(ImportPlan.Status.CONFLICTING, ImportPlan.Status.NEW), merged.setlists.map { it.status })
        assertTrue(merged.isConflicting(ImportEntryKey(ImportEntryKey.Kind.SETLIST, 0)))
    }

    @Test
    fun `a question about a setlist the batch brought twice is still asked once something is added`() {
        val question = setlist("set.setlist.json", "a.cho", status = ImportPlan.Status.CONFLICTING)
        val plan = plan(setlists = listOf(question, question.copy(status = ImportPlan.Status.IDENTICAL)))
        val merged = plan.withAdded(plan(songs = listOf(song("b.cho"))))
        assertEquals(plan.setlists, merged.setlists)
    }

    @Test
    fun `questions about two setlists titled alike are both kept`() {
        val plan = plan(setlists = listOf(setlist("set.setlist.json", "a.cho", status = ImportPlan.Status.CONFLICTING)))
        val second = setlist("set.setlist.json", "b.cho", status = ImportPlan.Status.CONFLICTING).copy(replacesFileName = "set_2.setlist.json")
        assertEquals(listOf(null, "set_2.setlist.json"), plan.withAdded(plan(setlists = listOf(second))).setlists.map { it.replacesFileName })
    }

    @Test
    fun `rows a batch adds after Replace for all start on Keep both - a shared link’s own names on Replace`() {
        val review = ImportReport.Review(
            plan = plan(songs = listOf(song("a.cho", status = ImportPlan.Status.CONFLICTING))),
            choices = ImportChoices(conflictResolution = ImportConflictResolution.REPLACE),
            isDemoLibrary = false,
        )
        val grown = review.plan.withAdded(
            plan(songs = listOf(song("b.cho", status = ImportPlan.Status.CONFLICTING), song("c.cho", status = ImportPlan.Status.CONFLICTING))),
        )

        val choices = review.withPlanGrown(grown, recorded = setOf("${LibraryCollections.SONGS.id}/c.cho")).choices

        assertEquals(ImportConflictResolution.REPLACE, choices.resolutionOf(ImportEntryKey(ImportEntryKey.Kind.SONG, 0)))
        assertEquals(ImportConflictResolution.KEEP_BOTH, choices.resolutionOf(ImportEntryKey(ImportEntryKey.Kind.SONG, 1)))
        assertEquals(ImportConflictResolution.REPLACE, choices.resolutionOf(ImportEntryKey(ImportEntryKey.Kind.SONG, 2)))
    }

    @Test
    fun `a second question about a style’s name goes in numbered`() {
        val plan = plan(styles = listOf(style("rock.style", "one", ImportPlan.Status.CONFLICTING)))
        val grown = plan.withAdded(
            plan(styles = listOf(style("Rock.style", "two", ImportPlan.Status.CONFLICTING), style("waltz.style", "three", ImportPlan.Status.CONFLICTING))),
        )
        assertEquals(listOf(ImportPlan.Status.CONFLICTING, ImportPlan.Status.NEW, ImportPlan.Status.CONFLICTING), grown.styles.map { it.status })
    }

    @Test
    fun `only file names not skipped already are added to the skipped ones`() {
        val plan = plan(skipped = listOf("cover.jpg"))
        assertEquals(listOf("cover.jpg", "notes.pdf"), plan.withAdded(plan(skipped = listOf("cover.jpg", "notes.pdf"))).skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED))
        assertSame(plan, plan.withAdded(plan()))
    }

    private fun plan(
        songs: List<ImportPlan.SongEntry> = emptyList(),
        setlists: List<ImportPlan.SetlistEntry> = emptyList(),
        styles: List<ImportPlan.StyleEntry> = emptyList(),
        skipped: List<String> = emptyList(),
        sourceNames: List<String> = emptyList(),
    ) = ImportPlan(songs = songs, setlists = setlists, styles = styles, skippedFiles = SkippedFile.all(skipped, SkippedFile.Reason.UNSUPPORTED), sourceNames = sourceNames)

    private fun song(
        fileName: String,
        text: String = "{title: $fileName}",
        status: ImportPlan.Status = ImportPlan.Status.NEW,
        sourceFileName: String = fileName,
        repeatedEntryIndex: Int? = null,
        origin: Int? = null,
    ) = ImportPlan.SongEntry(
        fileName = fileName,
        text = text,
        status = status,
        sourceFileName = sourceFileName,
        repeatedEntryIndex = repeatedEntryIndex,
        origin = origin,
    )

    private fun style(fileName: String, text: String, status: ImportPlan.Status) = ImportPlan.StyleEntry(
        fileName = fileName,
        style = LibraryStyle(fileName = fileName, name = fileName, text = text, size = 0),
        status = status,
        sourceFileName = fileName,
    )

    private fun setlist(fileName: String, vararg songFileNames: String, status: ImportPlan.Status = ImportPlan.Status.NEW) = ImportPlan.SetlistEntry(
        fileName = fileName,
        setlist = Setlist(
            fileName = fileName,
            title = fileName,
            description = "",
            date = LocalDate(2026, 10, 25),
            isArchived = false,
            entries = songFileNames.map { Setlist.Entry(songFileName = it) },
            size = 0,
        ),
        status = status,
        sourceFileName = fileName,
    )
}
