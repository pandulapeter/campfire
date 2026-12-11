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
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraft
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * Keeps [backing]'s draft following the field's [text] in every pane, so that what plays goes on with what is typed on
 * Text as it does with the Visual pane's edits, and stops whatever plays as the editor closes or the Backing tracks are
 * switched off ([isBackingShown]): never as the panes change places, every pane's play and stop being the one
 * [EditorPlayFab] on the one player.
 *
 * Typed text ([isFieldShown]) reaches the draft only once typing rests for [BackingDraft.TYPING_REST_MILLIS], as on the
 * Backing screen's Text side, so that a chord or a bar half typed is neither read nor heard; an undo or a redo of the
 * bar, and any edit while the field is not shown, reach it at once.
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
