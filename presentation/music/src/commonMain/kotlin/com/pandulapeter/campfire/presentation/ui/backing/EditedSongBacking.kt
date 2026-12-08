/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.data.model.groove.StoredSongBacking

/**
 * The song Edit backing is open on ([SongBacking.edited]): its file, the text the file held when Edit backing opened it
 * or last saved ([fileText], what Save expects it still to hold), the working text that was then ([openedText], what
 * nothing unsaved is measured against), and the [session] editing and playing it.
 */
data class EditedSongBacking(
    val fileName: String,
    val fileText: String,
    val openedText: String,
    val session: BackingSession,
) {
    /** What the slot keeps of it with [text] as the working text. */
    fun storedWith(text: String) = StoredSongBacking(fileName = fileName, fileText = fileText, openedText = openedText, text = text)
}
