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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.localization.plainTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.resources.song_details_next_page
import com.pandulapeter.campfire.presentation.resources.song_details_next_song
import com.pandulapeter.campfire.presentation.resources.song_details_previous_page
import com.pandulapeter.campfire.presentation.resources.song_details_previous_song
import com.pandulapeter.campfire.presentation.resources.song_details_step_progress_page
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayMark
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.platform.LocalWindowPhase
import com.pandulapeter.campfire.presentation.ui.platform.WindowPhase
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.SongDetailsSteps
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.SongDockState
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.rememberBackingButtonState
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.rememberHasBackingStop
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.StepProgressIndicator
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls

/**
 * What the strip holds of the controls that stand beside a song read in pages outside the mode (`StepControls`), whose
 * room the song has here: the dots of its stops, and its backing's stop and play ([dock]). The song is stepped by a tap on
 * either half of it, a pedal, and the keys, and for a screen reader, which has none of those, by the dots' own actions. A
 * song scrolling by itself keeps its controls beside it, so there is nothing of them here.
 */
@Composable
internal fun RowScope.SongFullscreenControls(
    steps: SongDetailsSteps,
    dock: SongDockState,
    onBackingPlayed: () -> Unit,
) {
    if (steps.isContinuous) return
    val stepper = steps.current.stepper
    val stepActions = stepAccessibilityActions(steps)
    // The dots say which of them the song is at from two up, and a node that says nothing is one no screen reader stops at,
    // which would keep the steps on to a setlist's other songs from it on a song of one page.
    val onlyPage = plainTextResource(Res.string.song_details_step_progress_page, 1.grouped(), 1.grouped())
        .takeIf { stepActions.isNotEmpty() && (stepper?.stopCount ?: 0) < 2 }
    // The dots are drawn only as far as their own width goes, so it is that which is animated: where only the room around
    // them were, those of a song that has just come to fit the screen would be cut off at once rather than fade away.
    val dotsRoom = (DOT_ROOM * (stepper?.stopCount ?: 0)).coerceAtMost(MAX_DOTS_WIDTH)
    val dotsWidth = if (LocalWindowPhase.current == WindowPhase.LANDING) {
        dotsRoom
    } else {
        animateDpAsState(targetValue = dotsRoom, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)).value
    }
    StepProgressIndicator(
        modifier = Modifier
            .semantics {
                if (onlyPage != null) stateDescription = onlyPage
                customActions = stepActions
            }
            .padding(horizontal = 8.dp)
            .width(dotsWidth.coerceAtLeast(0.dp))
            .fillMaxHeight(),
        stepper = stepper,
        isHorizontal = true,
    )
    val backing = dock.backing
    val fileName = dock.songKey
    val hasBacking = dock.rows.hasBackingButton && backing != null && fileName != null
    StripControlVisibility(isVisible = hasBacking && rememberHasBackingStop(backing, fileName)) {
        if (backing != null && fileName != null) BackingStop(backing, fileName, steps)
    }
    StripControlVisibility(isVisible = hasBacking) {
        if (backing != null && fileName != null) BackingPlay(backing, fileName, onBackingPlayed)
    }
}

/** The steps there are from where the song is, named as the buttons outside the mode are: its pages, then a setlist's songs. */
@Composable
private fun stepAccessibilityActions(steps: SongDetailsSteps): List<CustomAccessibilityAction> {
    val back = when {
        steps.canStepBackInSong -> stringResource(Res.string.song_details_previous_page)
        steps.hasPreviousSongToStepTo -> stringResource(Res.string.song_details_previous_song)
        else -> null
    }
    val forward = when {
        steps.canStepForwardInSong -> stringResource(Res.string.song_details_next_page)
        steps.hasNextSongToStepTo -> stringResource(Res.string.song_details_next_song)
        else -> null
    }
    return listOfNotNull(
        back?.let { CustomAccessibilityAction(it) { steps.stepBack(null).let { true } } },
        forward?.let { CustomAccessibilityAction(it) { steps.stepForward(null).let { true } } },
    )
}

@Composable
private fun RowScope.StripControlVisibility(isVisible: Boolean, content: @Composable () -> Unit) = AnimatedVisibility(
    visible = isVisible,
    enter = fadeIn() + expandHorizontally(clip = false),
    exit = fadeOut() + shrinkHorizontally(clip = false),
) {
    // As the button leaving the mode, taller than the strip and hanging over the edges of it.
    Box(modifier = Modifier.width(STRIP_TOUCH_TARGET), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun BackingStop(backing: SongBackingControls, fileName: String, steps: SongDetailsSteps) {
    val label = stringResource(Res.string.song_details_backing_stop)
    CampfireIconButton(
        modifier = Modifier.requiredSize(STRIP_TOUCH_TARGET).semantics { contentDescription = label },
        label = label,
        onClick = {
            println("Song details: backing stop button pressed in the fullscreen strip")
            steps.stopBacking(backing, fileName)
        },
    ) {
        BackingPlayMark(state = BackingPlayState.Playing, size = STRIP_ICON_SIZE)
    }
}

/** In the primary color, as the play and pause outside the mode is filled with it. */
@Composable
private fun BackingPlay(backing: SongBackingControls, fileName: String, onPressed: () -> Unit) {
    val button = rememberBackingButtonState(backing, fileName)
    CampfireIconButton(
        modifier = Modifier.requiredSize(STRIP_TOUCH_TARGET).semantics {
            contentDescription = button.label
            button.stateSemantics(this)
        },
        label = button.label,
        shortcut = button.shortcut,
        colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        onClick = {
            onPressed()
            button.onClick()
        },
    ) {
        BackingPlayMark(state = button.state, size = STRIP_ICON_SIZE, isPausing = button.isPausing)
    }
}

/** As far apart as [StepProgressIndicator] draws its dots; more than fit in [MAX_DOTS_WIDTH] it scrolls through. */
private val DOT_ROOM = 12.dp
private val MAX_DOTS_WIDTH = 72.dp
