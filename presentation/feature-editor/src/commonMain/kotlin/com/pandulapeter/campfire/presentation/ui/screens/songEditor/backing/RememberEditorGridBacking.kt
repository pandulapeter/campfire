/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.presentation.ui.backing.songBackingPlaysOf
import com.pandulapeter.campfire.presentation.ui.songBacking.SongPageBacking
import com.pandulapeter.campfire.presentation.ui.songBacking.rememberGridBacking
import com.pandulapeter.campfire.presentation.ui.songView.GridBacking

/**
 * The Preview's backing, song details' own ([rememberGridBacking]): a play chip beside each section's heading playing the
 * song from there, played once ([EditorBacking.songControls]), its grooves picked on the Visual pane alone, over the
 * field's text as written ([EditorBacking.playbackOf]). It plays on into the other panes, the text it had as the Preview
 * was left, and stops with the editor closing ([FollowFieldAndStopWithEditor]).
 */
@Composable
internal fun rememberEditorGridBacking(backing: EditorBacking, text: State<String>, song: ChordProSong): GridBacking? {
    val fileText = remember(backing, text.value) { backing.grooveWrites.fileText() }
    val page = remember(backing, fileText) { SongPageBacking(fileName = backing.fileName, text = fileText, playback = backing.playbackOf(fileText)) }
    // The Preview's model is rebuilt as the text is typed, so what its backing plays is worked out here, of the text written.
    // The player plays nothing but the editor's backing while it is open: what song details' playback does not name
    // is the draft the Visual and Text panes play, which the Preview lights as its own.
    return rememberGridBacking(
        page = page,
        plays = remember(song, fileText) { songBackingPlaysOf(song, fileText) },
        isPlayedElsewhere = remember(backing) { { backing.songControls.playback.song.value == null } },
    )
}
