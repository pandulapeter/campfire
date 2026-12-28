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

import com.pandulapeter.campfire.chordpro.ChordProSplitter
import com.pandulapeter.campfire.data.model.importing.ImportConflictResolution
import com.pandulapeter.campfire.data.model.importing.ImportEntryKey
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.data.model.importing.SharedLinkPart
import com.pandulapeter.campfire.data.model.importing.sharedLinkChoices
import com.pandulapeter.campfire.data.model.importing.withFilesOf
import com.pandulapeter.campfire.data.model.library.LibraryFiles

/**
 * This plan with [added], a batch prepared on its own while this one was under review, appended to it as though the two
 * had been picked together, so that the review on screen grows rather than a second one waiting behind it. Every entry
 * of this plan keeps its place, which is what the review's choices are keyed by; what [added] holds comes after it.
 *
 * Whatever the review lists already is left out rather than listed again, so the same archive dropped twice changes
 * nothing: a song whose text an entry has, a setlist an entry is, a style whose text an entry has, and a file name
 * already skipped. A song left out so still hands the files it brings and the entry lacks to that entry ([withFilesOf]).
 * The one exception is a song a setlist of [added] names, which stays as a repeat of the entry it matches (unlisted, as a
 * repeat within one batch is), since the setlist finds its songs by the names they arrived under.
 *
 * Each name taken in the library is still one question: an added entry asking about a name an entry here already asks
 * about, or whose library file either batch brings back unchanged, goes in numbered, and so does an entry here whose
 * library file [added] brings back unchanged.
 *
 * @return This plan itself where [added] brings nothing it does not list.
 */
internal fun ImportPlan.withAdded(added: ImportPlan): ImportPlan {
    // Several where a setlist keeps copies of one song apart, which the copies of the added batch are then matched with in turn.
    val indicesByText = mutableMapOf<String, MutableList<Int>>()
    songs.forEachIndexed { index, entry ->
        if (entry.repeatedEntryIndex == null) indicesByText.getOrPut(ChordProSplitter.comparable(entry.text)) { mutableListOf() } += index
    }
    val listedSongs = songs.toMutableList()
    val addedCountByText = mutableMapOf<String, Int>()
    val matches = arrayOfNulls<Int>(added.songs.size)
    val addedSetlists = added.setlists.filter { entry -> setlists.none { it.setlist == entry.setlist && it.isDated == entry.isDated } }
    val namedByAddedSetlists = addedSetlists.flatMapTo(hashSetOf()) { entry -> entry.setlist.entries.map { it.songFileName } }
    val originOffset = sourceNames.size
    val addedIndices = arrayOfNulls<Int>(added.songs.size)
    val addedSongs = mutableListOf<ImportPlan.SongEntry>()
    added.songs.forEachIndexed { index, entry ->
        val repeated = entry.repeatedEntryIndex
        val match = if (repeated != null) {
            matches[repeated]
        } else {
            val comparable = ChordProSplitter.comparable(entry.text)
            val rank = addedCountByText[comparable] ?: 0
            addedCountByText[comparable] = rank + 1
            indicesByText[comparable]?.getOrNull(rank)
        }
        matches[index] = match
        if (match != null) listedSongs[match] = listedSongs[match].withFilesOf(entry)
        val shifted = entry.copy(origin = entry.origin?.plus(originOffset))
        val kept = when {
            // A repeat within the added batch keeps pointing at its own first copy, which is kept in its new place.
            match == null -> shifted.copy(repeatedEntryIndex = repeated?.let(addedIndices::get))
            entry.sourceFileName in namedByAddedSetlists -> shifted.copy(
                fileName = songs[match].fileName,
                status = ImportPlan.Status.IDENTICAL,
                repeatedEntryIndex = match,
                replacesFileName = null,
            )

            else -> null
        } ?: return@forEachIndexed
        addedIndices[index] = songs.size + addedSongs.size
        addedSongs += kept
    }
    val addedStyles = added.styles.filter { entry -> styles.none { it.style.text == entry.style.text } }
    val newSkipped = added.skippedFiles.filterNot { it in skippedFiles }
    if (
        listedSongs == songs && addedSongs.isEmpty() && addedSetlists.isEmpty() && addedStyles.isEmpty() && newSkipped.isEmpty()
    ) {
        return this
    }
    val keptLibrarySongs = (songs + addedSongs).filter { it.isLibraryCopy }.mapTo(hashSetOf()) { LibraryFiles.identityKey(it.fileName) }
    val askedSongs = songs.filter { it.status == ImportPlan.Status.CONFLICTING }.mapTo(hashSetOf()) { LibraryFiles.identityKey(it.takenFileName) }
    val keptLibrarySetlists = keptLibrarySetlistKeys + added.keptLibrarySetlistKeys
    val askedSetlists = setlists.filter { it.status == ImportPlan.Status.CONFLICTING }.mapTo(hashSetOf()) { LibraryFiles.identityKey(it.takenFileName) }
    val askedStyles = styles.filter { it.status == ImportPlan.Status.CONFLICTING }.mapTo(hashSetOf()) { LibraryFiles.identityKey(it.fileName) }
    return ImportPlan(
        songs = listedSongs.map { if (it.isConflictAbout(keptLibrarySongs)) it.numbered() else it } +
            addedSongs.map { if (it.isConflictAbout(keptLibrarySongs) || it.isConflictAbout(askedSongs)) it.numbered() else it },
        setlists = setlists.map { if (it.isConflictAbout(keptLibrarySetlists)) it.numbered() else it } +
            addedSetlists.map { entry ->
                val shifted = entry.copy(origin = entry.origin?.plus(originOffset))
                if (shifted.isConflictAbout(keptLibrarySetlists) || shifted.isConflictAbout(askedSetlists)) shifted.numbered() else shifted
            },
        // One whose library file a batch brings back unchanged is still asked about, as within one batch.
        styles = styles + addedStyles.map { if (it.isConflictAbout(askedStyles)) it.numbered() else it },
        skippedFiles = skippedFiles + newSkipped,
        sourceNames = sourceNames + added.sourceNames,
    )
}

/** The library file an entry the import does not write already is, rather than a repeat of another entry. */
private val ImportPlan.SongEntry.isLibraryCopy get() = status == ImportPlan.Status.IDENTICAL && repeatedEntryIndex == null

/** The library file a conflicting entry would replace, under the spelling the library lists it by. */
private val ImportPlan.SongEntry.takenFileName get() = replacesFileName ?: fileName

private val ImportPlan.SetlistEntry.takenFileName get() = replacesFileName ?: fileName

/**
 * The library setlists this plan brings back unchanged. An identical entry repeating an earlier one of its batch bears
 * the name that one asks about, which the planner never asks about where the batch brings it back.
 */
private val ImportPlan.keptLibrarySetlistKeys: Set<String>
    get() {
        val asked = setlists.filter { it.status == ImportPlan.Status.CONFLICTING }.mapTo(hashSetOf()) { LibraryFiles.identityKey(it.takenFileName) }
        return setlists.filter { it.status == ImportPlan.Status.IDENTICAL }.mapTo(hashSetOf()) { LibraryFiles.identityKey(it.fileName) } - asked
    }

private fun ImportPlan.SongEntry.isConflictAbout(identityKeys: Set<String>) =
    status == ImportPlan.Status.CONFLICTING && LibraryFiles.identityKey(takenFileName) in identityKeys

private fun ImportPlan.SongEntry.numbered() = copy(status = ImportPlan.Status.NEW, replacesFileName = null)

private fun ImportPlan.SetlistEntry.isConflictAbout(identityKeys: Set<String>) =
    status == ImportPlan.Status.CONFLICTING && LibraryFiles.identityKey(takenFileName) in identityKeys

private fun ImportPlan.SetlistEntry.numbered() = copy(status = ImportPlan.Status.NEW, replacesFileName = null)

private fun ImportPlan.StyleEntry.isConflictAbout(identityKeys: Set<String>) =
    status == ImportPlan.Status.CONFLICTING && LibraryFiles.identityKey(fileName) in identityKeys

private fun ImportPlan.StyleEntry.numbered() = copy(status = ImportPlan.Status.NEW)

/** Whether the entry [key] names is a question about a name the library has, which only such an entry's choice answers. */
internal fun ImportPlan.isConflicting(key: ImportEntryKey) = when (key.kind) {
    ImportEntryKey.Kind.SONG -> songs.getOrNull(key.index)?.status
    ImportEntryKey.Kind.SETLIST -> setlists.getOrNull(key.index)?.status
    ImportEntryKey.Kind.STYLE -> styles.getOrNull(key.index)?.status
} == ImportPlan.Status.CONFLICTING

/**
 * This review with [plan], its own plan with a batch added ([withAdded]), every tick and choice made in it kept: what the
 * batch adds starts ticked, and where the batch is a shared link, whose earlier imports wrote [recorded], its own taken
 * names start on Replace as in its own review (see [sharedLinkChoices]). Every other taken name it adds starts on Keep
 * both whatever the choice for all of them is: that choice was made for the rows shown then, and a stranger's link must
 * not start on Replace for a name that may be the recipient's own song. The review is no longer of one link to follow.
 */
internal fun ImportReport.Review.withPlanGrown(plan: ImportPlan, recorded: Set<String>?): ImportReport.Review {
    val linkResolutions = recorded?.let { sharedLinkChoices(plan, it).conflictResolutions }.orEmpty().filterKeys { it.isAddedTo(this.plan) }
    val addedResolutions = if (choices.conflictResolution == ImportConflictResolution.KEEP_BOTH) emptyMap() else plan.entryKeys()
        .filter { it.isAddedTo(this.plan) && plan.isConflicting(it) }
        .associateWith { ImportConflictResolution.KEEP_BOTH }
    return copy(
        plan = plan,
        // A choice made for a name that is no longer a question would only be counted as a replacement.
        choices = choices.copy(
            conflictResolutions = (choices.conflictResolutions + addedResolutions + linkResolutions).filterKeys(plan::isConflicting),
        ),
        sharedLinkUpdateCount = sharedLinkUpdateCount + linkResolutions.size,
        followableLink = null,
    )
}

/** Whether the entry this key names is one a batch added to [old], which only appends. */
private fun ImportEntryKey.isAddedTo(old: ImportPlan) = index >= when (kind) {
    ImportEntryKey.Kind.SONG -> old.songs.size
    ImportEntryKey.Kind.SETLIST -> old.setlists.size
    ImportEntryKey.Kind.STYLE -> old.styles.size
}

private fun ImportPlan.entryKeys() = songs.indices.map { ImportEntryKey(ImportEntryKey.Kind.SONG, it) } +
    setlists.indices.map { ImportEntryKey(ImportEntryKey.Kind.SETLIST, it) } +
    styles.indices.map { ImportEntryKey(ImportEntryKey.Kind.STYLE, it) }

/** What of [grown], this plan with a batch added ([withAdded]), the shared link [linkKey] that batch is brought. */
internal fun ImportPlan.sharedLinkPartAdded(linkKey: String, grown: ImportPlan) = SharedLinkPart(
    linkKey = linkKey,
    songIndices = songs.size until grown.songs.size,
    setlistIndices = setlists.size until grown.setlists.size,
)
