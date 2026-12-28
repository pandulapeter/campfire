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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.STEP_BUTTON_GAP
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.STEP_BUTTON_SIZE
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.STEP_ROW_HEIGHT

/** The fullscreen mode of the song details screen the songs are on, for what stands beside them outside it. */
internal val LocalSongFullscreenStage = staticCompositionLocalOf<SongFullscreenStage?> { null }

/** What a song leaves to the controls drawn over it (`StepControls`): [atEnd] beside its lines, or [atBottom] under them. */
internal class StepControlsRoom(val atEnd: Dp, val atBottom: Dp)

/**
 * The [StepControlsRoom] of a song: at the end edge, or for one that [turnsByColumn] along the bottom, and none while the
 * fullscreen mode has taken it ([SongFullscreenStage.isStepControlsRoomTaken]). The buttons are as far from the end of the screen as the text
 * is, so the text only has to leave them their own width and a gap. A song scrolling by itself ([isContinuous]) always
 * leaves it, its speed having no place in the strip.
 */
@Composable
internal fun stepControlsRoom(isContinuous: Boolean, turnsByColumn: Boolean) = when {
    !isContinuous && LocalSongFullscreenStage.current?.isStepControlsRoomTaken == true -> StepControlsRoom(atEnd = 0.dp, atBottom = 0.dp)
    turnsByColumn -> StepControlsRoom(atEnd = 0.dp, atBottom = STEP_ROW_HEIGHT)
    else -> StepControlsRoom(atEnd = STEP_BUTTON_SIZE + STEP_BUTTON_GAP, atBottom = 0.dp)
}
