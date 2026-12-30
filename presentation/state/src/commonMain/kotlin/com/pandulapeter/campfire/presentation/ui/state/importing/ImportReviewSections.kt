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

import androidx.compose.ui.state.ToggleableState
import com.pandulapeter.campfire.data.model.importing.ImportChoices
import com.pandulapeter.campfire.data.model.importing.ImportConflictResolution
import com.pandulapeter.campfire.data.model.importing.ImportEntryKey
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.SkippedFile
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.text.NaturalOrder
import com.pandulapeter.campfire.domain.api.text.nameForSorting
import kotlinx.datetime.LocalDate

/**
 * One group of the review's list, under one heading. A type of its own rather than an `ImportReportSection`, so that a
 * row of the review, which may carry a box, can never be handed to the result's list, which has none.
 */
data class ImportReviewSection(
    val kind: Kind,
    val rows: List<ImportReviewRow>,
) {

    /** In the order the review lists them: what needs a choice first, then what will arrive, then what will not. */
    enum class Kind {
        CONFLICTS,
        SONGS,
        SETLISTS,
        STYLES,
        DUPLICATES,
        SKIPPED,
        NEWER_VERSION,
        OVERSIZED,
        UNREADABLE,
        UNOPENED,
        NOT_READ,
    }
}

/**
 * One entry, or one file left out, of an [ImportReviewSection].
 *
 * @param key The entry of the plan the row ticks; null for a row without a box (already in the library, or a file
 *   that cannot be imported).
 * @param rowKey Unique within the whole list, which neither the file name nor the title is: a batch can bring the same
 *   name twice.
 * @param title What the incoming song's header calls it, the setlist's title, or the style's name; null where only the file name is known.
 * @param subtitle The incoming song's artist.
 * @param isSong Whether the row is about a song, which is what a library file can be opened from it as.
 * @param libraryFileName The library file the row is about: the one a taken name would be numbered next to or replace,
 *   or the one that already is the entry.
 * @param libraryTitle What the library calls [libraryFileName], where it still holds it.
 * @param repeatCount How many more times the batch brings the same song, each one following this row.
 * @param setlistSongCount For a setlist, how many songs it names.
 * @param setlistSongsInImport For a setlist, how many of those are songs of this import.
 * @param setlistDate For a setlist whose name is taken, the day it arrived with, which tells it from others titled
 *   alike; null where its file named none.
 * @param librarySetlistDate The day of the library's setlist a taken name is about.
 * @param songIndex For a song, the place of its entry in the plan's songs, which its preview reads; one already in the
 *   library included, which has no box.
 * @param imageCount For a song, how many pictures it brings into the library.
 * @param leftOutImageCount For a song, how many pictures it names that it does not bring (missing from the archive, too
 *   large, or of a format the library refuses), which it then shows as missing.
 * @param attachmentCount For a song, how many files attached to it it brings into the library.
 * @param leftOutAttachmentCount For a song, how many attached files it names that it does not bring (missing, too large,
 *   or of a type the library refuses), which it keeps naming, so that sync can still bring them.
 * @param leftOutPartCount For a song written from a score, how many of its parts it has no room for.
 */
data class ImportReviewRow(
    val key: ImportEntryKey?,
    val rowKey: String,
    val fileName: String,
    val title: String? = null,
    val subtitle: String? = null,
    val isSong: Boolean = false,
    val isConverted: Boolean = false,
    val libraryFileName: String? = null,
    val libraryTitle: String? = null,
    val repeatCount: Int = 0,
    val setlistSongCount: Int? = null,
    val setlistSongsInImport: Int? = null,
    val setlistDate: LocalDate? = null,
    val librarySetlistDate: LocalDate? = null,
    val songIndex: Int? = null,
    val imageCount: Int = 0,
    val leftOutImageCount: Int = 0,
    val attachmentCount: Int = 0,
    val leftOutAttachmentCount: Int = 0,
    val leftOutPartCount: Int = 0,
)

/**
 * What a review of [plan] lists, every group that has any rows in it. The library's songs and setlists are named the
 * way [songs] and [setlists] name them now; a repeat of an earlier entry of the batch is not listed at all, since it
 * follows that entry in or out, and the row of that entry counts it instead.
 *
 * Within a group the songs, the setlists, and the styles are each listed by title as the song lists order theirs
 * ([byTitle]), never in the order the batch brought them, which for a zip is its own and puts "Song 10" before "Song 2".
 *
 * @param normalize The folding the song lists sort by, so that the review agrees with them on case and accents.
 */
fun importReviewSections(
    plan: ImportPlan,
    songs: List<Song>,
    setlists: List<Setlist>,
    normalize: (String) -> String,
): List<ImportReviewSection> {
    val songsByFileName = songs.associateBy { it.fileName }
    val setlistsByFileName = setlists.associateBy { it.fileName }
    val repeatCounts = plan.songs.mapNotNull { it.repeatedEntryIndex }.groupingBy { it }.eachCount()
    val incomingSongFileNames = plan.songs.mapNotNullTo(hashSetOf()) { it.sourceFileName }
    fun songRow(kind: ImportReviewSection.Kind, index: Int, entry: ImportPlan.SongEntry, libraryFileName: String?): ImportReviewRow {
        val key = ImportEntryKey(ImportEntryKey.Kind.SONG, index)
        return ImportReviewRow(
            key = key.takeIf { entry.status != ImportPlan.Status.IDENTICAL },
            rowKey = "${kind}_${key.kind}_${key.index}",
            fileName = entry.sourceFileName ?: entry.fileName,
            title = entry.title.takeIf { it.isNotBlank() },
            subtitle = entry.artist.takeIf { it.isNotBlank() },
            isSong = true,
            isConverted = entry.isConverted,
            libraryFileName = libraryFileName,
            libraryTitle = libraryFileName?.let(songsByFileName::get)?.title,
            repeatCount = repeatCounts[index] ?: 0,
            songIndex = index,
            imageCount = entry.images.count { !it.isAttachment && it.name != null },
            leftOutImageCount = entry.images.count { !it.isAttachment && it.name == null },
            attachmentCount = entry.images.count { it.isAttachment && it.name != null },
            leftOutAttachmentCount = entry.images.count { it.isAttachment && it.name == null },
            leftOutPartCount = entry.leftOutPartCount,
        )
    }
    fun setlistRow(kind: ImportReviewSection.Kind, index: Int, entry: ImportPlan.SetlistEntry, libraryFileName: String?): ImportReviewRow {
        val key = ImportEntryKey(ImportEntryKey.Kind.SETLIST, index)
        val entries = entry.setlist.entries
        return ImportReviewRow(
            key = key.takeIf { entry.status != ImportPlan.Status.IDENTICAL },
            rowKey = "${kind}_${key.kind}_${key.index}",
            fileName = entry.sourceFileName,
            title = entry.setlist.title.takeIf { it.isNotBlank() },
            libraryFileName = libraryFileName,
            libraryTitle = libraryFileName?.let(setlistsByFileName::get)?.title,
            setlistSongCount = entries.size,
            setlistSongsInImport = entries.count { it.songFileName in incomingSongFileNames },
            setlistDate = entry.setlist.date.takeIf { entry.status == ImportPlan.Status.CONFLICTING && entry.isDated },
            librarySetlistDate = libraryFileName?.let(setlistsByFileName::get)?.date?.takeIf { entry.status == ImportPlan.Status.CONFLICTING },
        )
    }
    fun styleRows(kind: ImportReviewSection.Kind, status: ImportPlan.Status) = plan.styles.mapIndexedNotNull { index, entry ->
        if (entry.status != status) return@mapIndexedNotNull null
        val key = ImportEntryKey(ImportEntryKey.Kind.STYLE, index)
        ImportReviewRow(
            key = key.takeIf { status != ImportPlan.Status.IDENTICAL },
            rowKey = "${kind}_${key.kind}_${key.index}",
            fileName = entry.sourceFileName,
            title = entry.style.name,
            libraryFileName = entry.fileName.takeIf { status != ImportPlan.Status.NEW },
        )
    }.byTitle(normalize)
    fun songRows(kind: ImportReviewSection.Kind, status: ImportPlan.Status) = plan.songs.mapIndexedNotNull { index, entry ->
        if (entry.status != status || entry.repeatedEntryIndex != null) return@mapIndexedNotNull null
        songRow(
            kind = kind,
            index = index,
            entry = entry,
            libraryFileName = when (status) {
                ImportPlan.Status.NEW -> null
                ImportPlan.Status.CONFLICTING -> entry.replacesFileName ?: entry.fileName
                ImportPlan.Status.IDENTICAL -> entry.fileName
            },
        )
    }.byTitle(normalize)
    fun setlistRows(kind: ImportReviewSection.Kind, status: ImportPlan.Status) = plan.setlists.mapIndexedNotNull { index, entry ->
        if (entry.status != status) return@mapIndexedNotNull null
        setlistRow(
            kind = kind,
            index = index,
            entry = entry,
            libraryFileName = (entry.replacesFileName ?: entry.fileName).takeIf { status != ImportPlan.Status.NEW },
        )
    }.byTitle(normalize)
    return listOf(
        ImportReviewSection(
            ImportReviewSection.Kind.CONFLICTS,
            songRows(ImportReviewSection.Kind.CONFLICTS, ImportPlan.Status.CONFLICTING) +
                setlistRows(ImportReviewSection.Kind.CONFLICTS, ImportPlan.Status.CONFLICTING) +
                styleRows(ImportReviewSection.Kind.CONFLICTS, ImportPlan.Status.CONFLICTING),
        ),
        ImportReviewSection(ImportReviewSection.Kind.SONGS, songRows(ImportReviewSection.Kind.SONGS, ImportPlan.Status.NEW)),
        ImportReviewSection(ImportReviewSection.Kind.SETLISTS, setlistRows(ImportReviewSection.Kind.SETLISTS, ImportPlan.Status.NEW)),
        ImportReviewSection(ImportReviewSection.Kind.STYLES, styleRows(ImportReviewSection.Kind.STYLES, ImportPlan.Status.NEW)),
        // Named as the library names them, which is the file the import leaves alone and a tap opens.
        ImportReviewSection(
            ImportReviewSection.Kind.DUPLICATES,
            songRows(ImportReviewSection.Kind.DUPLICATES, ImportPlan.Status.IDENTICAL).map { row ->
                val song = row.libraryFileName?.let(songsByFileName::get)
                if (song == null) row else row.copy(title = song.title, subtitle = song.artist.takeIf { it.isNotBlank() })
            }.byTitle(normalize) + setlistRows(ImportReviewSection.Kind.DUPLICATES, ImportPlan.Status.IDENTICAL).map { row ->
                row.copy(title = row.libraryTitle ?: row.title)
            }.byTitle(normalize) + styleRows(ImportReviewSection.Kind.DUPLICATES, ImportPlan.Status.IDENTICAL),
        ),
        skippedSection(plan, ImportReviewSection.Kind.SKIPPED, setOf(SkippedFile.Reason.UNSUPPORTED), normalize),
        skippedSection(plan, ImportReviewSection.Kind.NEWER_VERSION, setOf(SkippedFile.Reason.NEWER_VERSION), normalize),
        skippedSection(plan, ImportReviewSection.Kind.OVERSIZED, setOf(SkippedFile.Reason.OVERSIZED), normalize),
        skippedSection(
            plan,
            ImportReviewSection.Kind.UNREADABLE,
            setOf(SkippedFile.Reason.UNREADABLE_DOCUMENT, SkippedFile.Reason.PROTECTED_DOCUMENT, SkippedFile.Reason.SHEET_MUSIC),
            normalize,
        ),
        skippedSection(plan, ImportReviewSection.Kind.UNOPENED, setOf(SkippedFile.Reason.UNOPENED_ARCHIVE), normalize),
        skippedSection(plan, ImportReviewSection.Kind.NOT_READ, setOf(SkippedFile.Reason.UNREADABLE_FILE), normalize),
    ).filter { it.rows.isNotEmpty() }
}

/** The section of the files [plan] skips for one of [reasons]. */
private fun skippedSection(plan: ImportPlan, kind: ImportReviewSection.Kind, reasons: Set<SkippedFile.Reason>, normalize: (String) -> String) =
    ImportReviewSection(kind, plan.skippedFiles.filter { it.reason in reasons }.map { it.name }.toReviewRows(kind).byTitle(normalize))

/**
 * The rows in the order the song lists sort by title: the [normalize]d title (the file name where none is known), its
 * numbers by value ([NaturalOrder]), then the artist, a song's two as [nameForSorting] has them; rows tying on both keep
 * the batch's order. Each key is folded once, not on every comparison, since a large zip's review sorts thousands of rows.
 */
private fun List<ImportReviewRow>.byTitle(normalize: (String) -> String) =
    map { row -> Triple(normalize(row.sortedAs(row.title ?: row.fileName)), normalize(row.sortedAs(row.subtitle.orEmpty())), row) }
        .sortedWith(compareBy<Triple<String, String, ImportReviewRow>, String>(NaturalOrder) { it.first }.thenBy(NaturalOrder) { it.second })
        .map { it.third }

/** Only a song's: a setlist's title and a style's name are sorted as written wherever they are listed. */
private fun ImportReviewRow.sortedAs(name: String) = if (isSong) nameForSorting(name) else name

/** The rows of files left out for a reason of their own, numbered by occurrence so that each has a key of its own. */
private fun List<String>.toReviewRows(kind: ImportReviewSection.Kind): List<ImportReviewRow> {
    val occurrences = mutableMapOf<String, Int>()
    return map { fileName ->
        val occurrence = occurrences.getOrElse(fileName) { 0 }
        occurrences[fileName] = occurrence + 1
        ImportReviewRow(key = null, rowKey = "${kind}_$fileName#$occurrence", fileName = fileName)
    }
}

/** The songs of the rows listed, in their order, as the places of their entries in the plan's songs: what a preview pages through. */
val List<ImportReviewSection>.previewSongIndices get() = flatMap { section -> section.rows.mapNotNull { it.songIndex } }

/** The sections with only the rows whose file name, title or artist holds [query], as `matching` narrows the result's. */
fun List<ImportReviewSection>.matchingReview(query: String, normalize: (String) -> String): List<ImportReviewSection> {
    val normalizedQuery = normalize(query)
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
 * What Import would do with [ImportReport.Review]'s ticks as they stand, which the summary card says.
 *
 * [hasStyles], [hasNameTaken], and [hasEntriesToChoose] are the review's, not its ticks': they say which of the counts the
 * ticks move the card shows, so that ticking a box never adds or takes away one above the rows being ticked.
 */
data class ImportReviewSummary(
    val songCount: Int,
    val setlistCount: Int,
    val styleCount: Int,
    val replacedCount: Int,
    val numberedCount: Int,
    val alreadyThereCount: Int,
    val leftOutCount: Int,
    val skippedCount: Int,
    val newerVersionCount: Int,
    val oversizedCount: Int,
    val unreadableCount: Int,
    val protectedCount: Int,
    val sheetMusicCount: Int,
    val unopenedCount: Int,
    val notReadCount: Int,
    val hasStyles: Boolean,
    val hasNameTaken: Boolean,
    val hasEntriesToChoose: Boolean,
) {

    /** How many files Import writes, which its button says. */
    val importCount get() = songCount + setlistCount + styleCount
}

fun importReviewSummary(plan: ImportPlan, choices: ImportChoices): ImportReviewSummary {
    var songCount = 0
    var setlistCount = 0
    var styleCount = 0
    var replacedCount = 0
    var numberedCount = 0
    var leftOutCount = 0
    fun count(key: ImportEntryKey, status: ImportPlan.Status, onWritten: () -> Unit) {
        if (status == ImportPlan.Status.IDENTICAL) return
        if (!choices.isChosen(key)) {
            leftOutCount++
            return
        }
        onWritten()
        if (status == ImportPlan.Status.CONFLICTING) {
            if (choices.resolutionOf(key) == ImportConflictResolution.REPLACE) replacedCount++ else numberedCount++
        }
    }
    plan.songs.forEachIndexed { index, entry -> count(ImportEntryKey(ImportEntryKey.Kind.SONG, index), entry.status) { songCount++ } }
    plan.setlists.forEachIndexed { index, entry -> count(ImportEntryKey(ImportEntryKey.Kind.SETLIST, index), entry.status) { setlistCount++ } }
    plan.styles.forEachIndexed { index, entry -> count(ImportEntryKey(ImportEntryKey.Kind.STYLE, index), entry.status) { styleCount++ } }
    return ImportReviewSummary(
        songCount = songCount,
        setlistCount = setlistCount,
        styleCount = styleCount,
        replacedCount = replacedCount,
        numberedCount = numberedCount,
        alreadyThereCount = plan.songs.count { it.status == ImportPlan.Status.IDENTICAL && it.repeatedEntryIndex == null } +
            plan.setlists.count { it.status == ImportPlan.Status.IDENTICAL } + plan.styles.count { it.status == ImportPlan.Status.IDENTICAL },
        leftOutCount = leftOutCount,
        skippedCount = plan.skippedFiles.count { it.reason == SkippedFile.Reason.UNSUPPORTED },
        newerVersionCount = plan.skippedFiles.count { it.reason == SkippedFile.Reason.NEWER_VERSION },
        oversizedCount = plan.skippedFiles.count { it.reason == SkippedFile.Reason.OVERSIZED },
        unreadableCount = plan.skippedFiles.count { it.reason == SkippedFile.Reason.UNREADABLE_DOCUMENT },
        protectedCount = plan.skippedFiles.count { it.reason == SkippedFile.Reason.PROTECTED_DOCUMENT },
        sheetMusicCount = plan.skippedFiles.count { it.reason == SkippedFile.Reason.SHEET_MUSIC },
        unopenedCount = plan.skippedFiles.count { it.reason == SkippedFile.Reason.UNOPENED_ARCHIVE },
        notReadCount = plan.skippedFiles.count { it.reason == SkippedFile.Reason.UNREADABLE_FILE },
        hasStyles = plan.styles.isNotEmpty(),
        hasNameTaken = plan.songs.any { it.status == ImportPlan.Status.CONFLICTING } ||
            plan.setlists.any { it.status == ImportPlan.Status.CONFLICTING } || plan.styles.any { it.status == ImportPlan.Status.CONFLICTING },
        hasEntriesToChoose = plan.hasEntriesToChoose,
    )
}

/** The ticked entries whose name is taken and which are to be written over it, which the confirmation names. */
fun replaceCount(plan: ImportPlan, choices: ImportChoices) = importReviewSummary(plan, choices).replacedCount

/** Whether the review of [plan] has anything to tick, which is what an Import button is there for. */
val ImportPlan.hasEntriesToChoose
    get() = songs.any { it.status != ImportPlan.Status.IDENTICAL } || setlists.any { it.status != ImportPlan.Status.IDENTICAL } ||
        styles.any { it.status != ImportPlan.Status.IDENTICAL }

/** Whether the review of [plan] has a song it could write, which is what the import's tags are for. */
val ImportPlan.hasSongsToChoose get() = songs.any { it.status != ImportPlan.Status.IDENTICAL }

/**
 * The choice for all of them in the header of the names already taken: what every row of [rows] with a box resolves to,
 * or null where they differ, which the header shows as Mixed. A group with no such row reads the default.
 */
fun groupConflictResolution(rows: List<ImportReviewRow>, choices: ImportChoices): ImportConflictResolution? =
    rows.mapNotNull { it.key }.map(choices::resolutionOf).distinct().singleOrNull()
        ?: choices.conflictResolution.takeIf { rows.none { it.key != null } }

/**
 * [resolution] for every row of [keys], the rows the header shows. Unfiltered that is all of them, so it becomes the
 * default and the rows' own choices go; narrowed by a search, only the matching rows are set, by hand.
 */
fun ImportChoices.withGroupResolution(
    keys: Collection<ImportEntryKey>,
    isFiltered: Boolean,
    resolution: ImportConflictResolution,
) = if (isFiltered) {
    copy(conflictResolutions = conflictResolutions + keys.associateWith { resolution })
} else {
    copy(conflictResolution = resolution, conflictResolutions = conflictResolutions - keys.toSet())
}

/** The box of a group's header: ticked where every row it shows is, empty where none is, and in between otherwise. */
fun groupBoxState(rows: List<ImportReviewRow>, choices: ImportChoices): ToggleableState {
    val keys = rows.mapNotNull { it.key }
    val chosen = keys.count(choices::isChosen)
    return when {
        keys.isEmpty() || chosen == 0 -> ToggleableState.Off
        chosen == keys.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
}
