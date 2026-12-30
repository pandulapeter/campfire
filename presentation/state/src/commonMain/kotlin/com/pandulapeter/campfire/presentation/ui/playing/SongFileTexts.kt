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

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.StateFlow

/** The song files' texts as Save to song reads and writes them (`SongTextStore`). */
interface SongFileTexts {

    /** The texts the screens show, by file name; a write that lands is here before anything else can read it. */
    val songTexts: StateFlow<Map<String, String>>

    /** The text [fileName] holds now, read from the file rather than [songTexts]; null where it is gone or unreadable. */
    suspend fun readSongText(fileName: String): String?

    /**
     * Writes [text] into [fileName] only where it still holds [expectedText], and answers whether it did. [beforeShown]
     * runs once it has, before [songTexts] has it, so that what is read with the text changes on the same frame. The caller
     * has its turn at the files ([inTurn]).
     */
    suspend fun replaceSongText(fileName: String, expectedText: String, text: String, beforeShown: () -> Unit): Boolean

    /**
     * What the song file called [fileName] now is called whenever the answer is asked, null once it is deleted: taken by a
     * write before it waits for its turn ([inTurn]), since the file may be renamed or deleted, and its name taken by
     * another song, in the turns before its own.
     */
    fun following(fileName: String): () -> String?

    /**
     * Runs [block], which writes something kept by the name of a song file, once no write, rename, or deletion of one is
     * under way, with what [file] ([following]) says it is called by then.
     */
    suspend fun <T> inTurn(file: () -> String?, block: suspend (fileName: String?) -> T): T
}

/** [SongFileTexts.replaceSongText], a failure to write answered rather than thrown, so that what moved first is moved back. */
internal suspend fun SongFileTexts.tryToReplaceSongText(fileName: String, expectedText: String, text: String, beforeShown: () -> Unit) = try {
    Result.success(replaceSongText(fileName = fileName, expectedText = expectedText, text = text, beforeShown = beforeShown))
} catch (exception: CancellationException) {
    throw exception
} catch (exception: Exception) {
    Result.failure(exception)
}
