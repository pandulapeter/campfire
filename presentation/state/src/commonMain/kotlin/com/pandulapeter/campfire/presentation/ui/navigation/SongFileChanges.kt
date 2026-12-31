/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.navigation

import kotlin.uuid.Uuid

/**
 * This destination as it reads once the song file [from] has been renamed to [to], or this very instance where it does
 * not name that file. The details screen is named after the songs it pages through, so the entry showing this one is
 * rewritten rather than popped: the action can be taken from that screen, and a song that has just been renamed is
 * still the song being read. An editor stays the editor it was, with whatever is being typed in it.
 */
internal fun CampfireDestination.followingSongRename(from: String, to: String): CampfireDestination = when {
    this is CampfireDestination.SongDetails && from in songFileNames -> {
        // A destination opened on a setlist that named both files - the old name and the one the song is
        // moving to, whose file this device did not have - would otherwise name the same song twice, and
        // the pager keys its pages by that name.
        val songFileNames = songFileNames.map { if (it == from) to else it }.distinct()
        copy(
            songFileNames = songFileNames,
            // The page the reader is on, so that a rename leaves them looking at the song they renamed.
            initialIndex = songFileNames.indexOf(to),
        )
    }

    this is CampfireDestination.SongEditor && fileName == from -> copy(fileName = to, entryKey = entryKey ?: from)

    else -> this
}

/** This destination as it reads once the setlist file [from] has been renamed to [to], or this very instance where it was not opened from it. */
internal fun CampfireDestination.followingSetlistRename(from: String, to: String) =
    if (this is CampfireDestination.SongDetails && setlistFileName == from) copy(setlistFileName = to) else this

/** Puts what [transform] makes of each destination in its place, leaving the ones it answers themselves untouched. */
internal fun MutableList<CampfireDestination>.replaceEach(transform: (CampfireDestination) -> CampfireDestination) = forEachIndexed { index, destination ->
    val replaced = transform(destination)
    if (replaced !== destination) this[index] = replaced
}

/**
 * This editor about to be opened, under a key that none of the [openEditors] has: what Navigation 3 kept for that one would
 * otherwise be shown in this. The song may be the same, or another whose name one renamed under its editor had.
 */
internal fun CampfireDestination.SongEditor.keyedApartFrom(openEditors: List<CampfireDestination.SongEditor>) =
    if (openEditors.any { it.contentKey == contentKey }) copy(entryKey = Uuid.random().toString()) else this

/**
 * Whether this destination shows the song file [fileName]: the editor open on it, or a details screen paging through
 * it.
 */
internal fun CampfireDestination?.isShowingSong(fileName: String) = isEditorOf(fileName) ||
    this is CampfireDestination.SongDetails && fileName in songFileNames

/**
 * Closes the screens showing the song file [fileName] that has just gone, top first: the editor goes before the details
 * screen underneath it, so both are checked rather than only the top one. The editor goes from under another screen too, its
 * text being the deletion's by now, while a details screen there closes itself once it is shown.
 */
fun Navigator.closeScreensShowing(fileName: String) {
    while (backStack.lastOrNull().isShowingSong(fileName)) popBackStack()
    if (backStack.any { it.isEditorOf(fileName) }) updateBackStack { removeAll { it.isEditorOf(fileName) } }
}

private fun CampfireDestination?.isEditorOf(fileName: String) = this is CampfireDestination.SongEditor && this.fileName == fileName

/**
 * Rewrites the editor of the new song to edit the file [fileName] its first Save has just written, in place, and puts
 * that song's details screen under it, which is where leaving the editor lands from now on; the screen on top stays
 * where it is. False, and nothing changed, where no editor of a new song is on the stack.
 */
internal fun MutableList<CampfireDestination>.followNewSongCreated(fileName: String): Boolean {
    val index = indexOfFirst { it is CampfireDestination.SongEditor && it.isNewSong }.takeIf { it >= 0 } ?: return false
    val editor = (this[index] as CampfireDestination.SongEditor).copy(fileName = fileName)
    removeAt(index)
    addAll(index, songEditorEntries(editor = editor, isSongShownOnTop = false))
    return true
}
