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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.backingPlayStateOf
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_END_INSET
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_TOP_INSET
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.workbench.BackingPlayStopButton

/**
 * The song editor's Preview's play and stop, where the Visual pane's transport has it (the window's top end), so that
 * switching panes moves nothing: the song's backing from its first bar as song details plays it (the Preview's section
 * chips lighting as it plays), or the pane's own where no section starts it; while anything plays, wherever it was
 * started, its stop. Space presses it while the Preview is shown (`SongSpaceBackings.editorPreview`).
 */
@Composable
internal fun EditorPreviewTransport(
    modifier: Modifier = Modifier,
    backing: EditorBacking,
    contentPadding: PaddingValues,
) {
    val controls = backing.songControls
    val song by controls.playback.song.collectAsStateWithLifecycle()
    val isPlaying = controls.player.isPlaying.collectAsStateWithLifecycle()
    val heardBeat = controls.player.heardBeat.collectAsStateWithLifecycle()
    // Derived, so that a beat recomposes the button only while it changes the mark (the count-in).
    val heardState by remember(controls) { derivedStateOf { backingPlayStateOf(isPlaying.value, heardBeat.value) } }
    // A section's backing is being arranged before the player is under way: Stop from the press on.
    val playState = if (!heardState.isStoppable && song == backing.fileName) BackingPlayState.Starting else heardState
    val playStop = remember(backing) {
        {
            if (controls.player.isPlaying.value || controls.playback.song.value == backing.fileName) {
                println("Editor preview backing stopped")
                controls.playback.stop(backing.fileName)
                if (controls.player.isPlaying.value) controls.player.stop()
            } else {
                println("Editor preview backing played from the top")
                controls.starts[backing.fileName]?.invoke() ?: backing.session.toggle()
            }
        }
    }
    DisposableEffect(backing, playStop) {
        backing.controller.songSpaceBackings.editorPreview = playStop
        onDispose { if (backing.controller.songSpaceBackings.editorPreview === playStop) backing.controller.songSpaceBackings.editorPreview = null }
    }
    BackingPlayStopButton(
        modifier = modifier.padding(
            top = NEW_ITEM_BUTTON_TOP_INSET,
            end = contentPadding.calculateEndPadding(LocalLayoutDirection.current) + NEW_ITEM_BUTTON_END_INSET,
        ),
        playState = playState,
        onPlayStop = playStop,
        shortcut = KeyShortcut.PLAY,
    )
}
