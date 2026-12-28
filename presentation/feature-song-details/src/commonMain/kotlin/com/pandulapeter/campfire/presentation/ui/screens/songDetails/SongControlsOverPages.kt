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

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll.AutoScrollControls
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.SongDockState
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen.LocalSongFullscreenStage
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController

/**
 * The controls drawn over the pager ([SongDetailsPager]) within [contentPadding]: the step buttons ([StepControls], a row
 * where [isRow]), the song's backing's play and pause and its stop at their end, and the controls of a song scrolling by
 * itself ([AutoScrollControls]); the backing's button tells the halo inviting to it ([invitation]) where it is. [songs]
 * are all the pager's, which one room for that button is kept for. While the song is drawn on ([isDrawing]) only the step
 * buttons stay, which are then the one way to its other pages.
 */
@Composable
internal fun BoxScope.SongControlsOverPages(
    songs: List<Song>,
    steps: SongDetailsSteps,
    dock: SongDockState,
    isRow: Boolean,
    contentPadding: PaddingValues,
    invitation: SongBackingInvitation,
    preferencesController: PreferencesController,
    isDrawing: Boolean,
) {
    val coroutineScope = rememberCoroutineScope()
    // In the fullscreen mode a song read in pages has them in its strip instead (SongFullscreenControls).
    val areStepControlsShown = steps.isContinuous || LocalSongFullscreenStage.current?.areStepControlsInStrip != true
    val backing = dock.backing
    val backingFileName = dock.songKey
    val hasBacking = dock.rows.hasBackingButton && backing != null && backingFileName != null
    val hasBackingButton = hasBacking && !isDrawing && areStepControlsShown
    // The pages composed beside this one know of a backing the library's listing does not say.
    val isBackingInSetlist = remember(songs) { songs.size > 1 && songs.any { it.isListedWithBacking } } || songs.size > 1 && dock.contents.values.any { it.hasBacking }
    val hasBackingRoom = hasBacking || backing != null && isBackingInSetlist
    val hasStopButton = hasBackingButton && rememberHasBackingStop(backing, backingFileName)
    StepControls(
        isNudging = steps.isContinuous,
        isRow = isRow,
        stepper = steps.current.stepper.takeIf { areStepControlsShown },
        isSongScrollable = steps.isSongScrollable && areStepControlsShown,
        canStepBackInSong = steps.canStepBackInSong,
        canStepForwardInSong = steps.canStepForwardInSong,
        hasPreviousSong = steps.hasPreviousSongToStepTo && areStepControlsShown,
        hasNextSong = steps.hasNextSongToStepTo && areStepControlsShown,
        contentPadding = contentPadding,
        onStepBack = { steps.stepBack(null) },
        onStepForward = { steps.stepForward(null) },
        onBackToTop = { coroutineScope.scrollBackToTop(steps.current.scrollState, "a long press on the step back button") },
        hasBackingRoom = hasBackingRoom,
        backingButton = {
            if (backing != null && backingFileName != null) {
                SongBackingButton(
                    isVisible = hasBackingButton,
                    backing = backing,
                    fileName = backingFileName,
                    onPressed = preferencesController::rememberSongBackingPlayed,
                    onCentered = { invitation.buttonCenter = it },
                    onShownChange = { invitation.isButtonShown = it },
                )
            }
        },
        hasStopButton = hasStopButton,
        stopButton = {
            if (backing != null && backingFileName != null) {
                SongBackingStopButton(
                    isVisible = hasStopButton,
                    backing = backing,
                    onStop = { steps.stopBacking(backing, backingFileName) },
                )
            }
        },
    )
    AutoScrollControls(
        isVisible = steps.isContinuous && steps.isSongScrollable && !isDrawing,
        autoScrolling = steps.autoScrolling,
        contentPadding = contentPadding,
        hasBackingRoom = hasBackingRoom,
        hasStopButton = hasStopButton,
    )
}

/** Whether the library's listing says the song has something a backing plays: a grid, or a tab where no `{duration}` is written. */
private val Song.isListedWithBacking get() = backingChart != null || backingDuration != null
