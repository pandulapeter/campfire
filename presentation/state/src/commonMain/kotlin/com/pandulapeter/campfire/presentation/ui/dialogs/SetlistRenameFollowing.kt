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

/** Makes the open sheets about a song read through the setlist file [from] name [to], which that was renamed to, each where it is. */
fun DialogHost.followSetlistRename(from: String, to: String) = openDialogs.value.forEach { dialog ->
    val renamed = dialog.followingSetlistRename(from = from, to = to)
    if (renamed !== dialog) if (dialog == visibleDialog.value) showDialog(renamed) else updateUnderlyingDialog(renamed)
}

private fun DialogType.followingSetlistRename(from: String, to: String) = when (this) {
    is DialogType.Playing if setlistFileName == from -> copy(setlistFileName = to)
    is DialogType.Tempo if setlistFileName == from -> copy(setlistFileName = to)
    is DialogType.ChordShape if setlistFileName == from -> copy(setlistFileName = to)
    is DialogType.SongPlaying if setlistFileName == from -> copy(setlistFileName = to)
    is DialogType.SetlistPicker if setlistFileName == from -> copy(setlistFileName = to)
    is DialogType.Export if songSetlistFileName == from -> copy(songSetlistFileName = to)
    else -> this
}
