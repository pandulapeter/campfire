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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraft
import com.pandulapeter.campfire.presentation.ui.backing.BackingTrackMixes
import com.pandulapeter.campfire.presentation.ui.navigation.LocalScreenPlayback
import com.pandulapeter.campfire.presentation.ui.navigation.StopPlaybackOnBack
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * Keeps [backing]'s draft following the field's [text] in every pane, so that what plays goes on with what is typed on
 * Text as it does with the Visual pane's edits, and stops whatever plays as the editor closes or the Backing tracks are
 * switched off ([isBackingShown]): never as the panes change places, every pane's play and stop being the one
 * [EditorPlayFab] on the one player. While it plays, or is being arranged to, the first step back stops it
 * ([StopPlaybackOnBack]: the back gesture, the desktop's Escape, the web's Back), as on song details, before a second
 * one asks about what is unsaved or leaves. The bar's Close stops it on its way out instead (`Navigator.navigateBack`'s
 * `isClosing`), since a press of Close means to leave.
 *
 * Typed text ([isFieldShown]) reaches the draft only once typing rests for [BackingDraft.TYPING_REST_MILLIS], so that a
 * chord or a bar half typed is neither read nor heard; an undo or a redo of the bar, and any edit while the field is not
 * shown, reach it at once.
 *
 * The pane's track mix is its own, the Backing screen's put back as the editor closes, so that a level kept with the
 * Backing screen's draft is never heard in a song's style of the same name.
 */
@Composable
internal fun FollowFieldAndStopWithEditor(
    backing: EditorBacking,
    text: State<String>,
    isFieldShown: Boolean,
    isBackingShown: Boolean,
) {
    val isTyping by rememberUpdatedState(isFieldShown)
    LaunchedEffect(backing) {
        snapshotFlow { text.value }.collectLatest { typed ->
            if (isTyping && !backing.isHistoryMovePending) delay(BackingDraft.TYPING_REST_MILLIS)
            backing.follow(typed)
        }
    }
    val controls = backing.songControls
    val isPlaying by controls.player.isPlaying.collectAsStateWithLifecycle()
    val song by controls.playback.song.collectAsStateWithLifecycle()
    StopPlaybackOnBack(
        playback = LocalScreenPlayback.current,
        isPlaying = isPlaying || song == backing.fileName,
        stop = {
            controls.playback.stop(backing.fileName)
            if (controls.player.isPlaying.value) controls.player.stop()
        },
    )
    DisposableEffect(backing) {
        val player = backing.songControls.player
        val held = player.trackMix.value
        player.updateTrackMix { BackingTrackMixes() }
        onDispose { player.updateTrackMix { held } }
    }
    DisposableEffect(backing, isBackingShown) {
        onDispose {
            val controls = backing.songControls
            if (controls.player.isPlaying.value || controls.playback.song.value == backing.fileName) {
                println("Editor backing stopped: the editor closed or the Backing tracks switched off")
            }
            controls.playback.stop(backing.fileName)
            if (controls.player.isPlaying.value) controls.player.stop()
        }
    }
}
