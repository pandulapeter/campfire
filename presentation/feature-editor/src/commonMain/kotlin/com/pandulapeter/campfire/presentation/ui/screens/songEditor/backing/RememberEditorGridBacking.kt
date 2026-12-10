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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.presentation.ui.backing.songBackingPlaysOf
import com.pandulapeter.campfire.presentation.ui.songBacking.SongPageBacking
import com.pandulapeter.campfire.presentation.ui.songBacking.rememberGridBacking
import com.pandulapeter.campfire.presentation.ui.songView.GridBacking

/**
 * The Preview's backing, song details' own ([rememberGridBacking]): a play chip beside each section's heading playing the
 * song from there, played once, and its groove chip opening the song's grooves ([EditorBacking.songControls]), over the
 * field's text as written ([EditorBacking.playbackOf]). Whatever it plays stops as the Preview is left (for Text, Visual,
 * or the editor closing), so that no backing outlives the pane it was started from.
 */
@Composable
internal fun rememberEditorGridBacking(backing: EditorBacking, text: State<String>, song: ChordProSong): GridBacking? {
    val fileText = remember(backing, text.value) { backing.grooveWrites.fileText() }
    val page = remember(backing, fileText) { SongPageBacking(fileName = backing.fileName, text = fileText, playback = backing.playbackOf(fileText)) }
    DisposableEffect(backing) {
        onDispose {
            if (backing.songControls.playback.song.value == backing.fileName) println("Editor preview backing stopped: the preview left")
            backing.songControls.playback.stop(backing.fileName)
        }
    }
    // The Preview's model is rebuilt as the text is typed, so what its backing plays is worked out here, of the text written.
    return rememberGridBacking(page, remember(song, fileText) { songBackingPlaysOf(song, fileText) })
}
