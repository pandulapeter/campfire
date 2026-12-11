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
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.backing.SongGrooveEdit
import com.pandulapeter.campfire.presentation.ui.backing.SongSectionGrooves
import com.pandulapeter.campfire.presentation.ui.dialogs.songLabel
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls
import com.pandulapeter.campfire.presentation.ui.songBacking.SongGroovePick
import com.pandulapeter.campfire.presentation.ui.songBacking.SongGrooveSheets
import com.pandulapeter.campfire.presentation.ui.songBacking.SongGrooveWrites
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.state.songText.SongTextStore

/**
 * The sheets of a section's groove ([SongGrooveSheets]) over the song's file, each naming the song under its title
 * ([songLabel], of the song among [songs] whose file it is), as every sheet about one song does.
 */
@Composable
internal fun SongDetailsGrooveSheets(controls: SongBackingControls?, holders: SongDetailsHolders, songs: List<Song>) {
    val fileName = controls?.pick?.fileName ?: controls?.startFrom?.fileName ?: controls?.grooveSheet?.pick?.fileName
    val subtitle = songs.firstOrNull { it.fileName == fileName }?.let { songLabel(it) }.orEmpty()
    val writes = remember(holders.songSectionGrooves, holders.songTextStore) { SongFileGrooveWrites(holders.songSectionGrooves, holders.songTextStore) }
    SongGrooveSheets(controls, holders.backingGrooves, writes, holders.metronomeController, subtitle, canSaveAsNew = false)
}

/** The song's file, written by [sectionGrooves] under the song write lock, as every song write is. */
private class SongFileGrooveWrites(
    private val sectionGrooves: SongSectionGrooves,
    private val songTextStore: SongTextStore,
) : SongGrooveWrites {

    override fun textOf(fileName: String) = songTextStore.songTexts.value[fileName]

    override fun pick(pick: SongGroovePick, groove: String?) = when (val place = pick.place) {
        is BackingPlace.Grids -> sectionGrooves.pick(pick.fileName, place.environments, groove)
        is BackingPlace.Sung -> sectionGrooves.pickSung(pick.fileName, place.ordinal, groove)
    }

    override fun pickSongs(fileName: String, groove: String) = sectionGrooves.pickSongs(fileName, groove)

    override suspend fun writeEdited(edit: SongGrooveEdit) = sectionGrooves.writeEdited(edit)

    override fun launch(write: suspend () -> Unit) = sectionGrooves.launch(write)

    override fun whileOpen(flush: suspend () -> Unit) = sectionGrooves.whileOpen(flush)
}
