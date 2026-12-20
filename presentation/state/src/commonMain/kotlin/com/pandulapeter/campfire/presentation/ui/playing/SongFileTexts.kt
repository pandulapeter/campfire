/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import kotlinx.coroutines.flow.StateFlow

/** The song files' texts as Save to song reads and writes them (`SongTextStore`). */
interface SongFileTexts {

    /** The texts the screens show, by file name; a write that lands is here before anything else can read it. */
    val songTexts: StateFlow<Map<String, String>>

    /** The text [fileName] holds now, read from the file rather than [songTexts]; null where it is gone or unreadable. */
    suspend fun readSongText(fileName: String): String?

    /**
     * Writes [text] into [fileName] only where it still holds [expectedText], and answers whether it did. [beforeShown]
     * runs once it has, before [songTexts] has it, so that what is read with the text changes on the same frame.
     */
    suspend fun replaceSongText(fileName: String, expectedText: String, text: String, beforeShown: () -> Unit): Boolean
}
