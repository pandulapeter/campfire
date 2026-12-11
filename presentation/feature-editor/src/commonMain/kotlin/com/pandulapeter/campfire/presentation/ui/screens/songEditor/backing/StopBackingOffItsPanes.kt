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

/**
 * Stops whatever [backing] plays, from either pane, as the editor leaves Visual and the Preview for Text or closes. Not
 * as one of the two is left for the other: both play the song on the one player, and each pane's play and stop stops
 * whatever plays, so going over to the other pane to look at the song while it plays keeps it playing.
 */
@Composable
internal fun StopBackingOffItsPanes(
    backing: EditorBacking,
    isBackingPaneShown: Boolean,
) {
    DisposableEffect(backing, isBackingPaneShown) {
        onDispose {
            val controls = backing.songControls
            if (controls.player.isPlaying.value || controls.playback.song.value == backing.fileName) {
                println("Editor backing stopped: Text picked or the editor closed")
            }
            controls.playback.stop(backing.fileName)
            if (controls.player.isPlaying.value) controls.player.stop()
        }
    }
}
