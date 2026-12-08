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
import com.pandulapeter.campfire.data.model.importing.ImportChoices
import com.pandulapeter.campfire.data.model.importing.ImportConflictResolution
import com.pandulapeter.campfire.data.model.importing.ImportEntryKey
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportResult
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.domain.implementation.FakeGrooveRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Grooves planned against the library's and written after the songs, as a library backup brings them. */
class ImportGroovesTest {

    private val repository = FakeGrooveRepository()

    @Test
    fun `a groove the library lacks is new and written under its name`() = runTest {
        val plan = plan(file("folk_strum.groove", FOLK))

        assertEquals(listOf(ImportPlan.Status.NEW), plan.grooves.map { it.status })
        val result = write(plan)
        assertEquals(listOf("folk_strum.groove"), result.importedGrooveFileNames)
        assertEquals(FOLK, repository.files["folk_strum.groove"])
    }

    @Test
    fun `a groove the library holds under another name is the same groove`() = runTest {
        repository.files["mine.groove"] = FOLK

        val plan = plan(file("folk_strum.groove", FOLK))

        assertEquals("mine.groove", plan.grooves.single().fileName)
        assertEquals(ImportPlan.Status.IDENTICAL, plan.grooves.single().status)
        val result = write(plan)
        assertEquals(emptyList(), result.importedGrooveFileNames)
        assertEquals(listOf("mine.groove"), result.duplicateFileNames)
        assertEquals(setOf("mine.groove"), repository.files.keys)
    }

    @Test
    fun `a name the library gives another style is a conflict kept both by default`() = runTest {
        repository.files["folk_strum.groove"] = styleText("Folk strum", beats = 3)

        val plan = plan(file("folk_strum.groove", FOLK))

        assertEquals(ImportPlan.Status.CONFLICTING, plan.grooves.single().status)
        assertEquals(listOf("folk_strum_2.groove"), write(plan).importedGrooveFileNames)
        assertEquals(setOf("folk_strum.groove", "folk_strum_2.groove"), repository.files.keys)
    }

    @Test
    fun `replace writes over the library groove`() = runTest {
        repository.files["folk_strum.groove"] = styleText("Folk strum", beats = 3)
        val plan = plan(file("folk_strum.groove", FOLK))

        write(plan, ImportChoices(conflictResolution = ImportConflictResolution.REPLACE))

        assertEquals(mapOf("folk_strum.groove" to FOLK), repository.files)
    }

    @Test
    fun `a second groove of the batch wanting a library groove’s name is numbered rather than asked about`() = runTest {
        repository.files["folk_strum.groove"] = styleText("Folk strum", beats = 3)
        val waltz = styleText("Folk strum", beats = 6)

        val plan = plan(file("a/folk_strum.groove", FOLK), file("b/folk_strum.groove", waltz))

        assertEquals(listOf(ImportPlan.Status.CONFLICTING, ImportPlan.Status.NEW), plan.grooves.map { it.status })
        write(plan, ImportChoices(conflictResolution = ImportConflictResolution.REPLACE))
        assertEquals(mapOf("folk_strum.groove" to FOLK, "folk_strum_2.groove" to waltz), repository.files)
    }

    @Test
    fun `a groove wanting a library groove’s name is still asked about after a copy of that library groove`() = runTest {
        repository.files["folk_strum.groove"] = FOLK
        val waltz = styleText("Folk strum", beats = 6)

        val plan = plan(file("a/folk_strum.groove", FOLK), file("b/folk_strum.groove", waltz))

        assertEquals(listOf(ImportPlan.Status.IDENTICAL, ImportPlan.Status.CONFLICTING), plan.grooves.map { it.status })
    }

    @Test
    fun `an unticked groove is left alone`() = runTest {
        val plan = plan(file("folk_strum.groove", FOLK))

        val result = write(plan, ImportChoices(leftOut = setOf(ImportEntryKey(ImportEntryKey.Kind.GROOVE, 0))))

        assertEquals(listOf("folk_strum.groove"), result.leftOutFileNames)
        assertEquals(emptyMap(), repository.files)
    }

    @Test
    fun `the same style twice in one batch is written once`() = runTest {
        val plan = plan(file("a/folk_strum.groove", FOLK), file("b/folk_strum.groove", FOLK))

        assertEquals(listOf(ImportPlan.Status.NEW, ImportPlan.Status.IDENTICAL), plan.grooves.map { it.status })
        assertEquals(listOf("folk_strum.groove"), write(plan).importedGrooveFileNames)
    }

    @Test
    fun `a file picked by itself holding no style is skipped`() = runTest {
        val skipped = mutableListOf<String>()

        val grooves = GroovePlanner.plan(
            files = listOf(GroovePlanner.IncomingGroove(file("notes.groove", "Just words"), isFromArchive = false)),
            libraryGrooves = emptyList(),
            parse = repository::parseGroove,
            onSkipped = skipped::add,
        )

        assertEquals(emptyList(), grooves)
        assertEquals(listOf("notes.groove"), skipped)
    }

    @Test
    fun `a file of an archive holding no style is new and written with its text`() = runTest {
        val plan = planArchive(file("notes.groove", "Just words"))

        assertEquals(listOf("notes.groove" to ImportPlan.Status.NEW), plan.grooves.map { it.fileName to it.status })
        write(plan)
        assertEquals(mapOf("notes.groove" to "Just words"), repository.files)
    }

    @Test
    fun `two different styleless grooves of one archive are both written`() = runTest {
        val plan = planArchive(file("notes.groove", "Just words"), file("later.groove", "Other words"))

        assertEquals(listOf(ImportPlan.Status.NEW, ImportPlan.Status.NEW), plan.grooves.map { it.status })
        write(plan)
        assertEquals(mapOf("notes.groove" to "Just words", "later.groove" to "Other words"), repository.files)
    }

    @Test
    fun `a styleless groove the library holds is the same groove`() = runTest {
        repository.files["mine.groove"] = "Just words"

        val plan = planArchive(file("notes.groove", "Just words"))

        assertEquals(listOf("mine.groove" to ImportPlan.Status.IDENTICAL), plan.grooves.map { it.fileName to it.status })
    }

    @Test
    fun `an import whose library grooves could not be read numbers a taken name rather than replacing it`() = runTest {
        val mine = styleText("Folk strum", beats = 3)
        repository.files["folk_strum.groove"] = mine

        // An unreadable library is planned against no grooves at all, what PrepareImportUseCaseImpl's orEmpty() gives it.
        val plan = ImportPlan(
            grooves = GroovePlanner.plan(
                files = listOf(GroovePlanner.IncomingGroove(file("folk_strum.groove", FOLK), isFromArchive = true)),
                libraryGrooves = emptyList(),
                parse = repository::parseGroove,
                onSkipped = {},
            ),
        )
        write(plan, ImportChoices(conflictResolution = ImportConflictResolution.REPLACE))

        assertEquals(mapOf("folk_strum.groove" to mine, "folk_strum_2.groove" to FOLK), repository.files)
    }

    @Test
    fun `nothing is written after the songs failed`() = runTest {
        val plan = plan(file("folk_strum.groove", FOLK))

        val result = ImportGrooves(repository, Logger {})(plan, ImportChoices(), ImportResult(isFailed = true))

        assertEquals(listOf("folk_strum.groove"), result.unprocessedFileNames)
        assertEquals(emptyMap(), repository.files)
    }

    private suspend fun plan(vararg files: ImportedFile) = plan(files.toList(), isFromArchive = false)

    private suspend fun planArchive(vararg files: ImportedFile) = plan(files.toList(), isFromArchive = true)

    private suspend fun plan(files: List<ImportedFile>, isFromArchive: Boolean) = ImportPlan(
        grooves = GroovePlanner.plan(
            files = files.map { GroovePlanner.IncomingGroove(it, isFromArchive) },
            libraryGrooves = repository.loadGroovesIfNeeded(),
            parse = repository::parseGroove,
            onSkipped = {},
        ),
    )

    private suspend fun write(plan: ImportPlan, choices: ImportChoices = ImportChoices()) = ImportGrooves(repository, Logger {})(plan, choices, ImportResult())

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
