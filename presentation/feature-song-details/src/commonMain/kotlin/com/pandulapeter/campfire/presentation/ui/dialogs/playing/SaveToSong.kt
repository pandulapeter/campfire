/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.playing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.preferences.selectors
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import com.pandulapeter.campfire.presentation.ui.playing.SongFileReadings
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.playing.SongSavePart
import com.pandulapeter.campfire.presentation.ui.playing.songSaveOf
import com.pandulapeter.campfire.presentation.ui.playing.writtenInto
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore

/**
 * What a sheet's Save to song does: writes [part] of how [song] plays ([playback]) into its file and takes the overrides
 * it wrote back ([PlayingOverrides.saveIntoSong]). Null, and no button, where there is nothing to write ([songSaveOf]
 * null), where the file cannot say it for this reader ([writtenInto]), where the song has no file in the library
 * ([isInLibrary] false: an import preview's, or it is followed from a link), and in read only mode, which writes nothing. A song opened from a setlist
 * saves too, taking back that setlist's overrides: the file is the song's everywhere, which the button's words say.
 */
@Composable
internal fun rememberSaveToSong(
    overrides: PlayingOverrides,
    songTextStore: SongTextStore,
    preferencesController: PreferencesController,
    song: Song,
    isInLibrary: Boolean,
    setlistFileName: String?,
    playback: SongPlayback,
    part: SongSavePart,
): (() -> Unit)? {
    val isReadOnly by preferencesController.isPerformanceModeEnabled.collectAsStateWithLifecycle()
    val userPreferences by preferencesController.userPreferences.collectAsStateWithLifecycle()
    val playingOverrides by overrides.playingOverrides.collectAsStateWithLifecycle()
    val songTexts by songTextStore.songTexts.collectAsStateWithLifecycle()
    val text = songTexts[song.fileName]
    val read = playingOverrides.readingOf(song)
    val selectors = userPreferences?.instrument?.selectors.orEmpty()
    val file = remember(text, selectors) { text?.let { SongFileReadings(text = it, selectors = selectors) } }
    val isWritable = remember(playback, userPreferences, part, setlistFileName, file, read) {
        file != null && songSaveOf(playback, userPreferences, part, isKeyShown = setlistFileName != null)?.writtenInto(file, read) != null
    }
    return remember(overrides, song.fileName, isInLibrary, setlistFileName, part, isReadOnly, isWritable) {
        if (!isInLibrary || isReadOnly || !isWritable || FollowedName.isFollowed(song.fileName)) {
            null
        } else {
            {
                println("${part.name.lowercase()} sheet: save to song")
                overrides.saveIntoSong(songFileName = song.fileName, setlistFileName = setlistFileName, part = part)
            }
        }
    }
}
