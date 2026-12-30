/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.runtime.Stable
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.state.songText.SongMetadataEditing

/** The sheets the editor opens about its song, each over the draft of the editor [editorKey] rather than the file. */
@Stable
internal class EditorSongSheets(
    private val dialogHost: DialogHost,
    private val songMetadataEditing: SongMetadataEditing,
    private val editorKey: String,
    /** The song as the text being typed describes it, read as a sheet opens. */
    private val song: () -> Song,
) {
    fun openInfo() = open { song, target -> dialogHost.showDialog(DialogType.SongInfo(song = song, target = target)) }

    fun openDefaults() = open { song, target -> songMetadataEditing.showSongPlayingDialog(song, setlistFileName = null, target = target) }

    /** The Edit song details form, open on [field]. */
    fun openDetails(field: Field) = open { song, target -> songMetadataEditing.showSongMetadataDialog(song, target, focusedField = field) }

    private inline fun open(show: (Song, SongEditTarget) -> Unit) = song().let { show(it, SongEditTarget.EditorDraft(it.fileName, editorKey)) }
}
