/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.OutOfSpaceException
import com.pandulapeter.campfire.data.model.importing.ImportChoices
import com.pandulapeter.campfire.data.model.importing.ImportConflictResolution
import com.pandulapeter.campfire.data.model.importing.ImportEntryKey
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportResult
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.domain.implementation.FakeStyleRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Styles planned against the library's and written after the songs, as a library backup brings them. */
class ImportStylesTest {

    private val repository = FakeStyleRepository()

    @Test
    fun `a style the library lacks is new and written under its name`() = runTest {
        val plan = plan(file("folk_strum.style", FOLK))

        assertEquals(listOf(ImportPlan.Status.NEW), plan.styles.map { it.status })
        val result = write(plan)
        assertEquals(listOf("folk_strum.style"), result.importedStyleFileNames)
        assertEquals(FOLK, repository.files["folk_strum.style"])
    }

    @Test
    fun `a style the library holds under another name is the same style`() = runTest {
        repository.files["mine.style"] = FOLK

        val plan = plan(file("folk_strum.style", FOLK))

        assertEquals("mine.style", plan.styles.single().fileName)
        assertEquals(ImportPlan.Status.IDENTICAL, plan.styles.single().status)
        val result = write(plan)
        assertEquals(emptyList(), result.importedStyleFileNames)
        assertEquals(listOf("mine.style"), result.duplicateFileNames)
        assertEquals(setOf("mine.style"), repository.files.keys)
    }

    @Test
    fun `a name the library gives another style is a conflict kept both by default`() = runTest {
        repository.files["folk_strum.style"] = styleText("Folk strum", beats = 3)

        val plan = plan(file("folk_strum.style", FOLK))

        assertEquals(ImportPlan.Status.CONFLICTING, plan.styles.single().status)
        assertEquals(listOf("folk_strum_2.style"), write(plan).importedStyleFileNames)
        assertEquals(setOf("folk_strum.style", "folk_strum_2.style"), repository.files.keys)
    }

    @Test
    fun `replace writes over the library style`() = runTest {
        repository.files["folk_strum.style"] = styleText("Folk strum", beats = 3)
        val plan = plan(file("folk_strum.style", FOLK))

        write(plan, ImportChoices(conflictResolution = ImportConflictResolution.REPLACE))

        assertEquals(mapOf("folk_strum.style" to FOLK), repository.files)
    }

    @Test
    fun `a second style of the batch wanting a library style’s name is numbered rather than asked about`() = runTest {
        repository.files["folk_strum.style"] = styleText("Folk strum", beats = 3)
        val waltz = styleText("Folk strum", beats = 6)

        val plan = plan(file("a/folk_strum.style", FOLK), file("b/folk_strum.style", waltz))

        assertEquals(listOf(ImportPlan.Status.CONFLICTING, ImportPlan.Status.NEW), plan.styles.map { it.status })
        write(plan, ImportChoices(conflictResolution = ImportConflictResolution.REPLACE))
        assertEquals(mapOf("folk_strum.style" to FOLK, "folk_strum_2.style" to waltz), repository.files)
    }

    @Test
    fun `a library style the batch brings back is never offered to be replaced`() = runTest {
        repository.files["folk_strum.style"] = FOLK
        val waltz = styleText("Folk strum", beats = 6)
        val files = listOf(file("a/mine.style", FOLK), file("b/folk_strum.style", waltz))

        for (batch in listOf(files, files.reversed())) {
            repository.files.keys.retainAll(setOf("folk_strum.style"))
            write(plan(*batch.toTypedArray()), ImportChoices(conflictResolution = ImportConflictResolution.REPLACE))
            assertEquals(mapOf("folk_strum.style" to FOLK, "folk_strum_2.style" to waltz), repository.files)
        }
    }

    @Test
    fun `a style never replaces one the import has just written under the name of a library style gone meanwhile`() = runTest {
        repository.files["folk_strum.style"] = styleText("Folk strum", beats = 3)
        repository.files["folk_strum_2.style"] = styleText("Folk strum", beats = 5)
        val waltz = styleText("Folk strum", beats = 6)
        val plan = plan(file("folk_strum.style", FOLK), file("folk_strum_2.style", waltz))
        repository.files.remove("folk_strum_2.style")

        val keptBoth = ImportEntryKey(ImportEntryKey.Kind.STYLE, 0) to ImportConflictResolution.KEEP_BOTH
        write(plan, ImportChoices(conflictResolution = ImportConflictResolution.REPLACE, conflictResolutions = mapOf(keptBoth)))

        assertEquals(setOf(styleText("Folk strum", beats = 3), FOLK, waltz), repository.files.values.toSet())
    }

    @Test
    fun `an unticked style is left alone`() = runTest {
        val plan = plan(file("folk_strum.style", FOLK))

        val result = write(plan, ImportChoices(leftOut = setOf(ImportEntryKey(ImportEntryKey.Kind.STYLE, 0))))

        assertEquals(listOf("folk_strum.style"), result.leftOutFileNames)
        assertEquals(emptyMap(), repository.files)
    }

    @Test
    fun `the same style twice in one batch is written once`() = runTest {
        val plan = plan(file("a/folk_strum.style", FOLK), file("b/folk_strum.style", FOLK))

        assertEquals(listOf(ImportPlan.Status.NEW, ImportPlan.Status.IDENTICAL), plan.styles.map { it.status })
        assertEquals(listOf("folk_strum.style"), write(plan).importedStyleFileNames)
    }

    @Test
    fun `a file picked by itself holding no style is skipped`() = runTest {
        val skipped = mutableListOf<String>()

        val styles = StylePlanner.plan(
            files = listOf(StylePlanner.IncomingStyle(file("notes.style", "Just words"), isFromArchive = false)),
            libraryStyles = emptyList(),
            parse = repository::parseStyle,
            onSkipped = skipped::add,
        )

        assertEquals(emptyList(), styles)
        assertEquals(listOf("notes.style"), skipped)
    }

    @Test
    fun `a file of an archive holding no style is new and written with its text`() = runTest {
        val plan = planArchive(file("notes.style", "Just words"))

        assertEquals(listOf("notes.style" to ImportPlan.Status.NEW), plan.styles.map { it.fileName to it.status })
        write(plan)
        assertEquals(mapOf("notes.style" to "Just words"), repository.files)
    }

    @Test
    fun `two different styleless styles of one archive are both written`() = runTest {
        val plan = planArchive(file("notes.style", "Just words"), file("later.style", "Other words"))

        assertEquals(listOf(ImportPlan.Status.NEW, ImportPlan.Status.NEW), plan.styles.map { it.status })
        write(plan)
        assertEquals(mapOf("notes.style" to "Just words", "later.style" to "Other words"), repository.files)
    }

    @Test
    fun `a styleless style the library holds is the same style`() = runTest {
        repository.files["mine.style"] = "Just words"

        val plan = planArchive(file("notes.style", "Just words"))

        assertEquals(listOf("mine.style" to ImportPlan.Status.IDENTICAL), plan.styles.map { it.fileName to it.status })
    }

    @Test
    fun `an import whose library styles could not be read numbers a taken name rather than replacing it`() = runTest {
        val mine = styleText("Folk strum", beats = 3)
        repository.files["folk_strum.style"] = mine

        // An unreadable library is planned against no styles at all, what PrepareImportUseCaseImpl's orEmpty() gives it.
        val plan = ImportPlan(
            styles = StylePlanner.plan(
                files = listOf(StylePlanner.IncomingStyle(file("folk_strum.style", FOLK), isFromArchive = true)),
                libraryStyles = emptyList(),
                parse = repository::parseStyle,
                onSkipped = {},
            ),
        )
        write(plan, ImportChoices(conflictResolution = ImportConflictResolution.REPLACE))

        assertEquals(mapOf("folk_strum.style" to mine, "folk_strum_2.style" to FOLK), repository.files)
    }

    @Test
    fun `a style the full disk refused says why the import stopped`() = runTest {
        repository.writeFailure = OutOfSpaceException()

        val result = write(plan(file("folk_strum.style", FOLK)))

        assertEquals(ImportResult.Failure.NO_SPACE, result.failure)
        assertEquals(listOf("folk_strum.style"), result.failedFileNames)
    }

    @Test
    fun `nothing is written after the songs failed`() = runTest {
        val plan = plan(file("folk_strum.style", FOLK))

        val result = ImportStyles(repository, Logger {})(plan, ImportChoices(), ImportResult(failure = ImportResult.Failure.OTHER))

        assertEquals(listOf("folk_strum.style"), result.unprocessedFileNames)
        assertEquals(emptyMap(), repository.files)
    }

    private suspend fun plan(vararg files: ImportedFile) = plan(files.toList(), isFromArchive = false)

    private suspend fun planArchive(vararg files: ImportedFile) = plan(files.toList(), isFromArchive = true)

    private suspend fun plan(files: List<ImportedFile>, isFromArchive: Boolean) = ImportPlan(
        styles = StylePlanner.plan(
            files = files.map { StylePlanner.IncomingStyle(it, isFromArchive) },
            libraryStyles = repository.loadStylesIfNeeded(),
            parse = repository::parseStyle,
            onSkipped = {},
        ),
    )

    private suspend fun write(plan: ImportPlan, choices: ImportChoices = ImportChoices()) = ImportStyles(repository, Logger {})(plan, choices, ImportResult())

    private fun file(name: String, text: String) = ImportedFile(name, text.encodeToByteArray())

    private companion object {
        fun styleText(name: String, beats: Int) = ChordProBacking.linesOf(
            BackingStyle(
                name = name,
                tracks = listOf(BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(emptyList()))),
                beats = beats,
            ),
        ).joinToString(separator = "\n", postfix = "\n")

        val FOLK = styleText("Folk strum", beats = 4)
    }
}
