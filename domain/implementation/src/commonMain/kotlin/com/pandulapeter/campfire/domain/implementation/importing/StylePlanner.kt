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
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.library.decodeLibraryText
import kotlinx.coroutines.yield

/**
 * The styles of a batch held against the library's. A style is compared by the style it holds, read as the Backing
 * screen reads it, never by its bytes: the same style saved on two devices may differ in a column's spacing. One holding
 * no style is compared by its text instead, since every such style has the same (empty) list of styles. Nothing points
 * at a style by name, so its plan never changes once the songs are written, unlike a setlist's.
 */
internal object StylePlanner {

    /**
     * A `.style` file of the batch, and whether it came out of an archive (a library backup's `styles/`, which keeps
     * every style the library listed) rather than being picked, dropped, or shared by itself.
     */
    data class IncomingStyle(val file: ImportedFile, val isFromArchive: Boolean)

    /**
     * One entry per file of [files], read by [parse]; one picked by itself that holds no style is [onSkipped], since a
     * stray file of another program would otherwise become a style nobody can play. A style the library or an earlier
     * style of the batch already holds is [ImportPlan.Status.IDENTICAL], a name the library gives another style is
     * [ImportPlan.Status.CONFLICTING] (once: a later style of the batch wanting that file is new, as is every one wanting
     * a file the batch brings back unchanged), and anything else is new, numbered at the write where the library or an
     * earlier style of the batch took its name.
     */
    suspend fun plan(
        files: List<IncomingStyle>,
        libraryStyles: List<LibraryStyle>,
        parse: suspend (fileName: String, text: String) -> LibraryStyle,
        onSkipped: (fileName: String) -> Unit,
    ): List<ImportPlan.StyleEntry> {
        val library = libraryStyles.map { it to identityOf(it) }
        val incoming = files.mapNotNull { (file, isFromArchive) ->
            yield()
            val text = file.bytes.decodeLibraryText()
            if (!isFromArchive && ChordProBacking.stylesIn(text).isEmpty()) return@mapNotNull null.also { onSkipped(file.name) }
            val style = parse(file.name, text)
            val identity = identityOf(style)
            Incoming(file, style, identity, libraryFileName = library.firstOrNull { (_, libraryIdentity) -> libraryIdentity == identity }?.first?.fileName)
        }
        // Found over the whole batch first, since the unchanged copy may come after the style wanting its file.
        val keptLibraryFileNames = incoming.mapNotNullTo(hashSetOf()) { it.libraryFileName }
        val planned = mutableListOf<Pair<ImportPlan.StyleEntry, Any>>()
        return incoming.map { (file, style, identity, sameInLibrary) ->
            val sameInBatch = planned.firstOrNull { (_, batchIdentity) -> batchIdentity == identity }?.first?.fileName
            // The question is about one library file, so it is raised once: a later style wanting the same file has
            // nothing left to replace, and goes in numbered, as a song does. So does one wanting a file the batch
            // brings back unchanged, which replacing would lose.
            val takenBy = library.firstOrNull { (libraryStyle, _) -> LibraryFiles.isSameLibraryName(libraryStyle.fileName, style.fileName) }
                ?.first
                ?.takeIf { it.fileName !in keptLibraryFileNames }
                ?.takeIf { taken -> planned.none { (entry, _) -> entry.status == ImportPlan.Status.CONFLICTING && LibraryFiles.isSameLibraryName(entry.fileName, taken.fileName) } }
            val entry = when {
                sameInLibrary != null -> entryOf(file, style, sameInLibrary, ImportPlan.Status.IDENTICAL)
                sameInBatch != null -> entryOf(file, style, sameInBatch, ImportPlan.Status.IDENTICAL)
                takenBy != null -> entryOf(file, style, takenBy.fileName, ImportPlan.Status.CONFLICTING)
                else -> entryOf(file, style, style.fileName, ImportPlan.Status.NEW)
            }
            entry.also { planned += it to identity }
        }
    }

    /** A style of the batch, and the library's file holding the same one, null where none does. */
    private data class Incoming(val file: ImportedFile, val style: LibraryStyle, val identity: Any, val libraryFileName: String?)

    private fun entryOf(file: ImportedFile, style: LibraryStyle, fileName: String, status: ImportPlan.Status) = ImportPlan.StyleEntry(
        fileName = fileName,
        style = style,
        status = status,
        sourceFileName = file.name,
    )

    /**
     * The styles [style] holds, normalized, with every other line of its file, or its text where it holds none: two
     * styles differing only in what this version cannot read (an attribute, a step, a line of a later version) are two.
     */
    private fun identityOf(style: LibraryStyle): Any = ChordProBacking.stylesIn(style.text).map { it.normalized() }
        .takeIf { it.isNotEmpty() }
        ?.let { it to ChordProBacking.linesBesideStyles(style.text) }
        ?: style.text
}
