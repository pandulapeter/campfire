/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs

/**
 * A dialog about a setlist, or about a song read through one: every [DialogType] that holds a setlist or the name of its
 * file is one (`SetlistDialogsTest`), so that it follows the file.
 */
interface OfSetlist {

    /** The setlist's file, null for a song read from the library. */
    val setlistFileName: String?

    /**
     * The same dialog about the file renamed to [fileName]. Nothing else of the setlist is read again: what a form was opened
     * with is what its Save compares with, or it would write the old title over the new one.
     */
    fun followingTo(fileName: String): DialogType
}

/** Whether this is [opened] itself, or that since its setlist was renamed: a sheet that closes knows itself by what it was last drawn with. */
internal fun DialogType.isSameAs(opened: DialogType) = this == opened ||
    this is OfSetlist && opened is OfSetlist && setlistFileName?.let { opened.setlistFileName != null && opened.followingTo(it) == this } == true

/** Makes the open dialogs about the setlist file [from], and about a song read through it, name [to], which that was renamed to, each where it is. */
fun DialogHost.followSetlistRename(from: String, to: String) = openDialogs.value.forEach { dialog ->
    if (dialog is OfSetlist && dialog.setlistFileName == from) {
        val renamed = dialog.followingTo(to)
        if (dialog == visibleDialog.value) showDialog(renamed) else updateUnderlyingDialog(renamed)
    }
}

/**
 * Closes what has nothing left to do once the setlist [fileName] is gone. A form stays, with what was typed into it, and says
 * on Save that it could not be written; so does a song's sheet, whose song is still there.
 */
fun DialogHost.closeWithSetlist(fileName: String) = openDialogs.value.filter { dialog ->
    val isAboutSetlistAlone = dialog is DialogType.SongPicker || dialog is DialogType.SetlistDate || dialog is DialogType.DeleteSetlist || dialog is DialogType.SetlistSongs || dialog is DialogType.RemoveSongFromSetlist
    isAboutSetlistAlone && dialog.setlistFileName == fileName
}.forEach(::dismissSheet)
