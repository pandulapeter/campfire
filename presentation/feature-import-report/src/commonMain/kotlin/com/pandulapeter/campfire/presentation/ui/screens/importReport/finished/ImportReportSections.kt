/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.importReport.finished

import com.pandulapeter.campfire.presentation.ui.state.importing.followingLibraryFileNames
import com.pandulapeter.campfire.data.model.importing.ImportResult
import com.pandulapeter.campfire.data.model.importing.SkippedFile
import com.pandulapeter.campfire.data.model.importing.namesOf
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song

/** One group of files of the import screen's list, under one heading. */
internal data class ImportReportSection(
    val kind: Kind,
    val rows: List<ImportReportRow>,
) {

    /**
     * In the order the screen lists them: what went wrong or was left out first, since that is what the screen was put
     * up for, and what arrived as expected after it.
     */
    enum class Kind {
        FAILED,
        UNPROCESSED,
        LEFT_OUT,
        SKIPPED,
        NEWER_VERSION,
        OVERSIZED,
        UNREADABLE,
        UNOPENED,
        NOT_READ,
        FILES_LEFT_OUT,
        SONGS,
        SETLISTS,
        STYLES,
        DUPLICATES,
    }
}

/**
 * One file of an [ImportReportSection].
 *
 * @param key Unique within its section, which the file name alone is not: a batch can bring the same file twice.
 * @param title What the library calls the song or setlist the file became, where it holds one under that name.
 * @param subtitle The artist of that song.
 * @param isSong Whether [fileName] is a song of the library, which is what can be opened from the row.
 * @param leftOutPictureCount For a song of [ImportReportSection.Kind.FILES_LEFT_OUT], how many pictures it came without.
 * @param leftOutAttachmentCount The same for its attachments.
 */
internal data class ImportReportRow(
    val key: String,
    val fileName: String,
    val title: String? = null,
    val subtitle: String? = null,
    val isSong: Boolean = false,
    val isConverted: Boolean = false,
    val leftOutPictureCount: Int = 0,
    val leftOutAttachmentCount: Int = 0,
)

/**
 * What an import came to, every group that has any files in it. Songs and setlists are named the way the library
 * names them, read from [songs] and [setlists] as they are now: a file the import wrote and something outside the app
 * has removed since (a sync run) is listed by its file name, and cannot be opened. What the app itself deletes or
 * renames is followed in the result instead, see [followingLibraryFileNames].
 */
internal fun importReportSections(
    result: ImportResult,
    songs: List<Song>,
    setlists: List<Setlist>,
): List<ImportReportSection> {
    val songsByFileName = songs.associateBy { it.fileName }
    val setlistsByFileName = setlists.associateBy { it.fileName }
    val converted = result.convertedSongFileNames.toSet()
    fun List<String>.toSongRows() = toRows { fileName ->
        val song = songsByFileName[fileName]
        ImportReportRow(
            key = fileName,
            fileName = fileName,
            title = song?.title,
            subtitle = song?.artist?.takeIf { it.isNotBlank() },
            isSong = song != null,
            isConverted = fileName in converted,
        )
    }
    return listOf(
        ImportReportSection(ImportReportSection.Kind.FAILED, result.failedFileNames.toRows()),
        ImportReportSection(ImportReportSection.Kind.UNPROCESSED, result.unprocessedFileNames.toRows()),
        ImportReportSection(ImportReportSection.Kind.LEFT_OUT, result.leftOutFileNames.toRows()),
        ImportReportSection(ImportReportSection.Kind.SKIPPED, result.skippedFiles.namesOf(SkippedFile.Reason.UNSUPPORTED).toRows()),
        ImportReportSection(ImportReportSection.Kind.NEWER_VERSION, result.skippedFiles.namesOf(SkippedFile.Reason.NEWER_VERSION).toRows()),
        ImportReportSection(ImportReportSection.Kind.OVERSIZED, result.skippedFiles.namesOf(SkippedFile.Reason.OVERSIZED).toRows()),
        ImportReportSection(
            ImportReportSection.Kind.UNREADABLE,
            listOf(SkippedFile.Reason.UNREADABLE_DOCUMENT, SkippedFile.Reason.PROTECTED_DOCUMENT, SkippedFile.Reason.SHEET_MUSIC)
                .flatMap(result.skippedFiles::namesOf)
                .toRows(),
        ),
        ImportReportSection(ImportReportSection.Kind.UNOPENED, result.skippedFiles.namesOf(SkippedFile.Reason.UNOPENED_ARCHIVE).toRows()),
        ImportReportSection(ImportReportSection.Kind.NOT_READ, result.skippedFiles.namesOf(SkippedFile.Reason.UNREADABLE_FILE).toRows()),
        // Each with what it came without, as the review's row said it would.
        ImportReportSection(
            ImportReportSection.Kind.FILES_LEFT_OUT,
            result.songsWithFilesLeftOut.map { it.fileName }.toSongRows().zip(result.songsWithFilesLeftOut) { row, song ->
                row.copy(leftOutPictureCount = song.pictureCount, leftOutAttachmentCount = song.attachmentCount)
            },
        ),
        ImportReportSection(ImportReportSection.Kind.SONGS, result.importedSongFileNames.toSongRows()),
        ImportReportSection(
            ImportReportSection.Kind.SETLISTS,
            result.importedSetlistFileNames.toRows { fileName ->
                ImportReportRow(key = fileName, fileName = fileName, title = setlistsByFileName[fileName]?.title)
            },
        ),
        // A style is named by its file alone: the library's styles are not at hand here, and nothing opens one from the report.
        ImportReportSection(ImportReportSection.Kind.STYLES, result.importedStyleFileNames.toRows()),
        // A duplicate is a song or a setlist the library already had, so it is named like one.
        ImportReportSection(
            ImportReportSection.Kind.DUPLICATES,
            result.duplicateFileNames.toRows { fileName ->
                songsByFileName[fileName]?.let { song ->
                    ImportReportRow(
                        key = fileName,
                        fileName = fileName,
                        title = song.title,
                        subtitle = song.artist.takeIf { it.isNotBlank() },
                        isSong = true,
                    )
                } ?: ImportReportRow(key = fileName, fileName = fileName, title = setlistsByFileName[fileName]?.title)
            },
        ),
    ).filter { it.rows.isNotEmpty() }
}

/**
 * The sections with only the rows whose file name, title or artist holds [query], both folded by [normalize] the way
 * the library's searches fold, so that case, accents, spaces and punctuation do not count, and without the sections
 * that are left with none. A query that folds to nothing is no filter at all.
 */
internal fun List<ImportReportSection>.matching(query: String, normalize: (String) -> String): List<ImportReportSection> {
    val normalizedQuery = normalize(query)
    // A query that folds to nothing (punctuation, symbols or emoji alone) is no search, as on the library's screens.
    if (normalizedQuery.isEmpty()) return this
    return mapNotNull { section ->
        section.copy(
            rows = section.rows.filter { row ->
                listOfNotNull(row.fileName, row.title, row.subtitle).any { normalizedQuery in normalize(it) }
            },
        ).takeIf { it.rows.isNotEmpty() }
    }
}

/**
 * [normalize] remembering what it folded, so that a search narrowing the review of a whole backup, thousands of rows
 * matched in composition, folds each name once rather than on every keystroke.
 */
internal fun foldedOnce(normalize: (String) -> String): (String) -> String {
    val folded = mutableMapOf<String, String>()
    return { text -> folded.getOrPut(text) { normalize(text) } }
}

/** Numbers the second and every later occurrence of a name in its key, so that each row has one of its own. */
private fun List<String>.toRows(
    row: (String) -> ImportReportRow = { ImportReportRow(key = it, fileName = it) },
): List<ImportReportRow> {
    val occurrences = mutableMapOf<String, Int>()
    return map { fileName ->
        val occurrence = occurrences.getOrElse(fileName) { 0 }
        occurrences[fileName] = occurrence + 1
        row(fileName).let { if (occurrence == 0) it else it.copy(key = "${it.key}#$occurrence") }
    }
}
