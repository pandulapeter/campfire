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

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.backingPlayStateOf
import com.pandulapeter.campfire.presentation.ui.components.panes.EditorPanes
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.workbench.BackingPlayFab
import com.pandulapeter.campfire.presentation.ui.workbench.songColumnEndRoom

/**
 * The song editor's one play and stop ([BackingPlayFab]), over whichever pane is shown, so that it stays put, or glides
 * beside the Visual pane's side panel, as the panes change places, rather than leaving and arriving with each: while
 * anything plays, wherever it was started, its stop; else the song's backing from its first bar, in the Preview as song
 * details plays it (the Preview's section chips lighting as it plays, the pane's own loop where no section starts it),
 * on Text and the Visual pane the pane's loop over the draft, which follows what is typed as typing rests
 * ([EditorBacking.follow]). Space presses it in the Preview (`SongSpaceBackings.editorPreview`), M on the Visual pane
 * (`MetronomeController.editorBackingSession`), nothing on Text, whose field takes every key. Shown while the Backing
 * tracks are on ([isBackingShown]).
 */
@Composable
internal fun EditorPlayFab(
    modifier: Modifier = Modifier,
    backing: EditorBacking,
    panes: EditorPanes,
    isBackingShown: Boolean,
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
    val playStop = remember(backing, panes) {
        {
            val pane = panes.name.lowercase()
            if (controls.player.isPlaying.value || controls.playback.song.value == backing.fileName) {
                println("Editor backing stopped on $pane")
                controls.playback.stop(backing.fileName)
                if (controls.player.isPlaying.value) controls.player.stop()
            } else {
                println("Editor backing played from the top on $pane")
                // What was typed last, heard at once rather than as typing rests: the press says the typing is done.
                backing.followField()
                (if (panes == EditorPanes.PREVIEW) controls.starts[backing.fileName] else null)?.invoke() ?: backing.session.toggle()
            }
        }
    }
    val isSpaceHeard = panes == EditorPanes.PREVIEW && isBackingShown
    DisposableEffect(backing, playStop, isSpaceHeard) {
        val spaceBackings = backing.controller.songSpaceBackings
        if (isSpaceHeard) spaceBackings.editorPreview = playStop
        onDispose { if (spaceBackings.editorPreview === playStop) spaceBackings.editorPreview = null }
    }
    val layoutDirection = LocalLayoutDirection.current
    val endRoom by animateDpAsState(if (panes == EditorPanes.VISUAL) songColumnEndRoom(isBackingShown = isBackingShown) else 0.dp)
    BackingPlayFab(
        modifier = modifier,
        playState = playState,
        onPlayStop = playStop,
        shortcut = when (panes) {
            EditorPanes.EDIT -> null
            EditorPanes.PREVIEW -> KeyShortcut.PLAY
            EditorPanes.VISUAL -> KeyShortcut.METRONOME
        },
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection),
            end = contentPadding.calculateEndPadding(layoutDirection) + endRoom,
            bottom = contentPadding.calculateBottomPadding(),
        ),
        isVisible = isBackingShown,
    )
}
