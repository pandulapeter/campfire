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

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.groove.Groove
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.decodeLibraryText
import kotlinx.coroutines.yield

/**
 * The grooves of a batch held against the library's. A groove is compared by the style it holds, read as the Backing
 * screen reads it, never by its bytes: the same style saved on two devices may differ in a column's spacing. One holding
 * no style is compared by its text instead, since every such groove has the same (empty) list of styles. Nothing points
 * at a groove by name, so its plan never changes once the songs are written, unlike a setlist's.
 */
internal object GroovePlanner {

    /**
     * A `.groove` file of the batch, and whether it came out of an archive (a library backup's `grooves/`, which keeps
     * every groove the library listed) rather than being picked, dropped, or shared by itself.
     */
    data class IncomingGroove(val file: ImportedFile, val isFromArchive: Boolean)

    /**
     * One entry per file of [files], read by [parse]; one picked by itself that holds no style is [onSkipped], since a
     * stray file of another program would otherwise become a groove nobody can play. A groove the library or an earlier
     * groove of the batch already holds is [ImportPlan.Status.IDENTICAL], a name the library gives another groove is
     * [ImportPlan.Status.CONFLICTING] (once: a later groove of the batch wanting that file is new), and anything else is
     * new, numbered at the write where the library or an earlier groove of the batch took its name.
     */
    suspend fun plan(
        files: List<IncomingGroove>,
        libraryGrooves: List<Groove>,
        parse: suspend (fileName: String, text: String) -> Groove,
        onSkipped: (fileName: String) -> Unit,
    ): List<ImportPlan.GrooveEntry> {
        val library = libraryGrooves.map { it to identityOf(it) }
        val planned = mutableListOf<Pair<ImportPlan.GrooveEntry, Any>>()
        return files.mapNotNull { (file, isFromArchive) ->
            yield()
            val text = file.bytes.decodeLibraryText()
            if (!isFromArchive && ChordProBacking.stylesIn(text).isEmpty()) return@mapNotNull null.also { onSkipped(file.name) }
            val groove = parse(file.name, text)
            val identity = identityOf(groove)
            val sameInLibrary = library.firstOrNull { (_, libraryIdentity) -> libraryIdentity == identity }?.first?.fileName
            val sameInBatch = planned.firstOrNull { (_, batchIdentity) -> batchIdentity == identity }?.first?.fileName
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
            entry.also { planned += it to identity }
        }
    }

    private fun entryOf(file: ImportedFile, groove: Groove, fileName: String, status: ImportPlan.Status) = ImportPlan.GrooveEntry(
        fileName = fileName,
        groove = groove,
        status = status,
        sourceFileName = file.name,
    )

    /**
     * The styles [groove] holds, normalized, with every other line of its file, or its text where it holds none: two
     * grooves differing only in what this version cannot read (an attribute, a step, a line of a later version) are two.
     */
    private fun identityOf(groove: Groove): Any = ChordProBacking.stylesIn(groove.text).map { it.normalized() }
        .takeIf { it.isNotEmpty() }
        ?.let { it to ChordProBacking.linesBesideStyles(groove.text) }
        ?: groove.text
}
