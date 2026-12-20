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

import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore

/**
 * Writes [edit] into the song file [fileName] ([SongTextStore.editSongText]) and answers whether the text on the screens
 * now holds it, which is what [PlayingOverrides.saveIntoSong] needs before it takes an override back: false where the
 * write failed (said already) or the file is gone. An edit that changes nothing finds the file already saying it.
 */
suspend fun SongTextStore.writesInto(fileName: String, edit: (String) -> String): Boolean {
    var edited: String? = null
    editSongText(fileName) { text -> edit(text).also { edited = it } }
    return edited != null && songTexts.value[fileName] == edited
}
