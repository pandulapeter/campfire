/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.fullscreen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.STEP_BUTTON_GAP
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.STEP_BUTTON_SIZE
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.STEP_ROW_HEIGHT
import com.pandulapeter.campfire.presentation.ui.songView.StepButtonRoom

/** The fullscreen mode of the song details screen the songs are on, for what stands beside them outside it. */
internal val LocalSongFullscreenStage = staticCompositionLocalOf<SongFullscreenStage?> { null }

/**
 * What a song leaves to its `StepControls`, where it is read whole only if they [areKept] then: at the end edge, or for one
 * that [turnsByColumn] along the bottom, and nothing while the fullscreen mode has taken it
 * ([SongFullscreenStage.isStepControlsRoomTaken]). The buttons are as far from the end of the screen as the text is, so the
 * text only has to leave them their own width and a gap. A song scrolling by itself ([isContinuous]) always leaves it, its
 * speed having no place in the strip.
 */
@Composable
internal fun stepControlsRoom(isContinuous: Boolean, turnsByColumn: Boolean, areKept: Boolean) = when {
    !isContinuous && LocalSongFullscreenStage.current?.isStepControlsRoomTaken == true -> StepButtonRoom()
    // The row is there for every song turned by column, a strip or not.
    turnsByColumn -> StepButtonRoom(atBottom = STEP_ROW_HEIGHT, isKept = true)
    // The controls of a song scrolling by itself are in the step buttons' column whatever the song.
    else -> StepButtonRoom(atEnd = STEP_BUTTON_SIZE + STEP_BUTTON_GAP, isKept = areKept || isContinuous)
}
