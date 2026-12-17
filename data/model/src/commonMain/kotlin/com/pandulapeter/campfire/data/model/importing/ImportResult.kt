/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.importing

import com.pandulapeter.campfire.data.model.isOutOfSpace

/**
 * What one import batch did, as the file names it produced. Skipped files are reported rather than hidden: a picker
 * lets the user choose anything, and silently ignoring half of it would look like the import lost them.
 */
data class ImportResult(
    val importedSongFileNames: List<String> = emptyList(),
    val importedSetlistFileNames: List<String> = emptyList(),
    val importedStyleFileNames: List<String> = emptyList(),
    /** The files that brought nothing in, each with why, see [ImportPlan.skippedFiles]. */
    val skippedFiles: List<SkippedFile> = emptyList(),
    /**
     * Files the library already had under the same name and with the same content, each named once, however many copies
     * the batch brought. Counted separately from the skipped ones: nothing went wrong with them, there was simply nothing
     * left to do, see [ImportPlan.Status].
     */
    val duplicateFileNames: List<String> = emptyList(),
    /**
     * Entries the user unticked in the review, conflicting or not, named by the file each arrived in, as the review
     * listed them; separate from unsupported files.
     */
    val leftOutFileNames: List<String> = emptyList(),
    /** Why the import stopped, or null where it ran to its end: it retains the names it wrote, so a failure never hides a partial success. */
    val failure: Failure? = null,
    val failedFileNames: List<String> = emptyList(),
    val unprocessedFileNames: List<String> = emptyList(),
    /** Stored names of converted songs that were actually written by this import. */
    val convertedSongFileNames: List<String> = emptyList(),
    /**
     * The songs written, or found already in the library, that name pictures or attachments the batch did not bring,
     * each once, as the review counted them; their files show as missing.
     */
    val songsWithFilesLeftOut: List<SongWithFilesLeftOut> = emptyList(),
    /** How many files songs of the library were missing the batch put back, see [ImportPlan.SongEntry.isRestoringFiles]. */
    val restoredFileCount: Int = 0,
) {

    val isFailed get() = failure != null

    enum class Failure {
        /** The device has no room for what was being written, which the user can do something about. */
        NO_SPACE,
        OTHER;

        companion object {
            /** What a write that threw [exception] stopped the import for. */
            fun of(exception: Throwable) = if (exception.isOutOfSpace()) NO_SPACE else OTHER
        }
    }

    /** A song of [songsWithFilesLeftOut], by its library name, and how many of the files it names it came without. */
    data class SongWithFilesLeftOut(
        val fileName: String,
        val pictureCount: Int,
        val attachmentCount: Int,
    )
}
