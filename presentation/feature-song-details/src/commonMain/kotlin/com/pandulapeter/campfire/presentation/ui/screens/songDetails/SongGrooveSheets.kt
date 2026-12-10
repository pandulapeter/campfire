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
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.dialogs.songLabel
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls
import com.pandulapeter.campfire.presentation.ui.songBacking.SongGroovesHost
import com.pandulapeter.campfire.presentation.ui.songBacking.SongGrooveStartHost
import com.pandulapeter.campfire.presentation.ui.songBacking.SongGrooveSheetHost

/**
 * The sheets of a section's groove: the song's grooves ([SongGroovesHost]), the start-from picker of a new one
 * ([SongGrooveStartHost]), and the groove sheet either opens ([SongGrooveSheetHost]), each naming the song under its title
 * ([songLabel], of the song among [songs] whose file it is), as every sheet about one song does.
 */
@Composable
internal fun SongGrooveSheets(controls: SongBackingControls?, holders: SongDetailsHolders, songs: List<Song>) {
    val fileName = controls?.pick?.fileName ?: controls?.startFrom?.fileName ?: controls?.grooveSheet?.pick?.fileName
    val subtitle = songs.firstOrNull { it.fileName == fileName }?.let { songLabel(it) }.orEmpty()
    SongGroovesHost(controls, holders.songSectionGrooves, subtitle)
    SongGrooveStartHost(controls, holders.backingGrooves, subtitle)
    SongGrooveSheetHost(controls, holders.backingGrooves, holders.songSectionGrooves, holders.songTextStore, holders.metronomeController, subtitle)
}
