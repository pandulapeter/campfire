/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.pictures.MissingImageActions
import com.pandulapeter.campfire.presentation.ui.platform.LocalFilePicker
import com.pandulapeter.campfire.presentation.ui.platform.pickPictures
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore

/**
 * What a page's missing pictures' buttons do (`LocalMissingImageActions`): picks or downloads one picture and
 * stores it under [song] ([SongTextStore.addMissingImage], [SongTextStore.downloadMissingImage]), or asks whether to take it out of the song. Null where
 * the song may not be written ([isWritable] false: read only mode, or a preview's file that is not written yet), which
 * hides the buttons.
 */
@Composable
internal fun rememberMissingImageActions(songTextStore: SongTextStore, dialogHost: DialogHost, song: Song, isWritable: Boolean): MissingImageActions? {
    val filePicker = LocalFilePicker.current
    val latestSong by rememberUpdatedState(song)
    val fileName = song.fileName
    return if (isWritable) {
        remember(songTextStore, dialogHost, fileName, filePicker) {
            MissingImageActions(
                canPickPhotos = filePicker.canPickPhotos,
                add = { name, source ->
                    songTextStore.addMissingImage(fileName = fileName, missingName = name, pickFiles = { filePicker.pickPictures(source, isMultiple = false) })
                },
                download = { name -> songTextStore.downloadMissingImage(fileName = fileName, missingName = name) },
                remove = { name ->
                    dialogHost.showDialog(DialogType.RemoveSongFile(song = latestSong, target = SongEditTarget.File(fileName), source = name, name = name, isPicture = true))
                },
            )
        }
    } else {
        null
    }
}
