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

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.groove.Groove
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.decodeLibraryText
import kotlinx.coroutines.yield

/**
 * The grooves of a batch held against the library's. A groove is compared by the style it holds, read as the Backing
 * screen reads it, never by its bytes: the same style saved on two devices may differ in a column's spacing. Nothing
 * points at a groove by name, so its plan never changes once the songs are written, unlike a setlist's.
 */
internal object GroovePlanner {

    /**
     * One entry per file of [files] that holds a style ([parse]); one that holds none is [onSkipped]. A style the library
     * or an earlier groove of the batch already holds is [ImportPlan.Status.IDENTICAL], a name the library gives another
     * style is [ImportPlan.Status.CONFLICTING] (once: a later groove of the batch wanting that file is new), and anything
     * else is new, numbered at the write where the library or an earlier groove of the batch took its name.
     */
    suspend fun plan(
        files: List<ImportedFile>,
        libraryGrooves: List<Groove>,
        parse: suspend (text: String) -> Groove?,
        onSkipped: (fileName: String) -> Unit,
    ): List<ImportPlan.GrooveEntry> {
        val library = libraryGrooves.map { it to stylesOf(it) }
        val planned = mutableListOf<Pair<ImportPlan.GrooveEntry, List<BackingStyle>>>()
        return files.mapNotNull { file ->
            yield()
            val groove = parse(file.bytes.decodeLibraryText()) ?: return@mapNotNull null.also { onSkipped(file.name) }
            val styles = stylesOf(groove)
            val sameInLibrary = library.firstOrNull { (_, libraryStyles) -> libraryStyles == styles }?.first?.fileName
            val sameInBatch = planned.firstOrNull { (_, batchStyles) -> batchStyles == styles }?.first?.fileName
            // The question is about one library file, so it is raised once: a later groove wanting the same file has
            // nothing left to replace, and goes in numbered, as a song does. A groove the library already holds raised
            // no question, so one after it still does.
            val takenBy = library.firstOrNull { (libraryGroove, _) -> LibraryFiles.isSameLibraryName(libraryGroove.fileName, groove.fileName) }
                ?.first
                ?.takeIf { taken -> planned.none { (entry, _) -> entry.status == ImportPlan.Status.CONFLICTING && LibraryFiles.isSameLibraryName(entry.fileName, taken.fileName) } }
            val entry = when {
                sameInLibrary != null -> entryOf(file, groove, sameInLibrary, ImportPlan.Status.IDENTICAL)
                sameInBatch != null -> entryOf(file, groove, sameInBatch, ImportPlan.Status.IDENTICAL)
                takenBy != null -> entryOf(file, groove, takenBy.fileName, ImportPlan.Status.CONFLICTING)
                else -> entryOf(file, groove, groove.fileName, ImportPlan.Status.NEW)
            }
            entry.also { planned += it to styles }
        }
    }

    private fun entryOf(file: ImportedFile, groove: Groove, fileName: String, status: ImportPlan.Status) = ImportPlan.GrooveEntry(
        fileName = fileName,
        groove = groove,
        status = status,
        sourceFileName = file.name,
    )

    private fun stylesOf(groove: Groove) = ChordProBacking.stylesIn(groove.text).map { it.normalized() }
}
