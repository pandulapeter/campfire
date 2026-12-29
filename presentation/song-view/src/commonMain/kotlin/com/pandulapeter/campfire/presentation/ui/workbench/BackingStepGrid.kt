/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.BackingLoop
import com.pandulapeter.campfire.presentation.ui.backing.BackingTrackLevel
import com.pandulapeter.campfire.presentation.ui.backing.BackingTrackMix
import com.pandulapeter.campfire.presentation.ui.components.fadingHorizontalEdges
import kotlinx.coroutines.flow.StateFlow

/**
 * The style's tracks as rows of cells, every bar of the pattern one after another, laid out from the left in every
 * language ([StepGridRow]): each row's head stays put while a row too long for the width scrolls sideways beside it,
 * every row together (a plain scroll, never paged by the bar, with no overscroll, which would pull one row out of
 * line), its cells fading out beside the head and at the end while there are steps past them, the rows scrolling down with the screen's page. The cell being heard is lit while the loop plays the grid's
 * [styleName], worked out per frame from the last beat heard and the tempo, so that nothing per step comes from the audio
 * thread. The row is not scrolled after the playhead: that would pull it away from a bar being edited while another
 * plays. A head selects its track for the value strip, and opens its sheet once selected; Add track, the steps per
 * beat, and the pattern's length follow the rows ([StepGridFooter]), scrolling with them. One [isLocked] by read only mode
 * has neither them nor the strip, its cells press nothing, and its heads open their sheets at once.
 */
@Composable
internal fun BackingStepGrid(
    modifier: Modifier = Modifier,
    grid: StepGrid,
    heardBeat: StateFlow<MetronomeBeat?>,
    loop: BackingLoop?,
    styleName: String?,
    trackMix: BackingTrackMix,
    stamps: StepStamps,
    onCellChanged: (track: Int, bar: Int, step: Int, change: (BackingStep) -> BackingStep) -> Unit,
    onTrackHeadClicked: (track: Int) -> Unit,
    onTrackAdded: (BackingInstrument) -> Unit,
    onStepsPerBeatPicked: (Int) -> Unit,
    onPatternBarsPicked: (Int) -> Unit,
    isLocked: Boolean,
    contentPadding: PaddingValues,
) {
    val layoutDirection = LocalLayoutDirection.current
    val heardStep = rememberHeardStep(heardBeat = heardBeat, loop = loop, beats = grid.beats, steps = grid.steps)
    // Only a bar playing this style lights a cell: another style's steps are not this grid's. The loop, new on every
    // edit, is read through an updated state rather than as a key, so that an edit hands the rows the same lit step and
    // every row it left equal skips; the lit step is read only while drawing, after the frame's recomposition wrote it.
    val currentLoop by rememberUpdatedState(loop)
    val litStep = remember(heardStep, grid.bars, styleName) {
        derivedStateOf { heardStep.value?.takeIf { currentLoop?.styleAt(it.loopBar)?.name == styleName }?.litIn(grid.bars) }
    }
    val horizontalScrollState = rememberScrollState()
    val headWidth = trackHeadWidthOf(LocalDensity.current.fontScale)
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val horizontalPadding = contentPadding.calculateStartPadding(layoutDirection) + contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN * 2
        val stepWidth = stepWidthOf(maxWidth - horizontalPadding - headWidth, steps = grid.steps, bars = grid.bars)
        Column(
            modifier = Modifier.padding(
                start = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
                end = contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
                top = 8.dp,
            ),
        ) {
            val selected = if (isLocked) null else stamps.selectedIn(grid)
            StepValueStripHost(selected = selected, stamps = stamps)
            grid.tracks.forEach { track ->
                // The callbacks capture the track's index and key rather than the track, new whenever its cells change,
                // so that the cells of the row an edit changed keep their callbacks and all but the changed one skip.
                val index = track.index
                val key = track.key
                StepGridRow(
                    track = track,
                    bars = grid.bars,
                    beats = grid.beats,
                    headWidth = headWidth,
                    stepWidth = stepWidth,
                    stamp = stamps.stampOf(track),
                    isSelected = index == selected?.index,
                    headSelects = !isLocked && stamps.headSelects(track, grid),
                    litStep = litStep,
                    level = trackMix.of(track.index),
                    isHeard = trackMix.isHeard(track.index),
                    horizontalScrollState = horizontalScrollState,
                    appDirection = layoutDirection,
                    onHeadSelected = {
                        println("Backing track selected")
                        stamps.touch(key)
                    },
                    onHeadClicked = { onTrackHeadClicked(index) },
                    // A tap, a list's pick, and a screen reader's action alike make the strip the track's, none of them
                    // changing its current value.
                    onCellChanged = if (isLocked) {
                        null
                    } else {
                        { bar, step, change ->
                            stamps.touch(key)
                            onCellChanged(index, bar, step, change)
                        }
                    },
                )
            }
            AnimatedVisibility(
                visible = !isLocked,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                StepGridFooter(
                    grid = grid,
                    onTrackAdded = onTrackAdded,
                    onStepsPerBeatPicked = onStepsPerBeatPicked,
                    onPatternBarsPicked = onPatternBarsPicked,
                )
            }
        }
    }
}

/**
 * One track's row: its head on the left and its steps running rightwards in every language, as a sequencer's time does
 * and as the playhead, the chord names, and the ChordPro steps read; the head's name, the cells' dropdowns, and a locked
 * row's line are in the app's direction ([appDirection]). It takes of the grid only its [bars] and [beats], which an edit
 * of another track leaves equal, so that the row then skips. A track the mix silences is faded whole and never lit, so that
 * what is heard can be read off the grid.
 */
@Composable
private fun StepGridRow(
    track: StepGridTrack,
    bars: Int,
    beats: Int,
    headWidth: Dp,
    stepWidth: Dp,
    stamp: BackingStep,
    isSelected: Boolean,
    headSelects: Boolean,
    litStep: State<LitStep?>,
    level: BackingTrackLevel,
    isHeard: Boolean,
    horizontalScrollState: ScrollState,
    appDirection: LayoutDirection,
    onHeadSelected: () -> Unit,
    onHeadClicked: () -> Unit,
    onCellChanged: ((bar: Int, step: Int, change: (BackingStep) -> BackingStep) -> Unit)?,
) = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    // How much of the track is heard, which its name, its cells, and the playhead's light on them all follow. Slower than
    // the theme's effects, whose few frames read as a cut on a whole row of cells.
    val audibility = animateFloatAsState(targetValue = if (isHeard) 1f else 0f, animationSpec = tween(AUDIBILITY_MILLIS))
    val contentAlpha = remember(audibility) { { SILENT_ALPHA + (1f - SILENT_ALPHA) * audibility.value } }
    Row(
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides appDirection) {
            StepTrackHead(
                track = track,
                width = headWidth,
                isSelected = isSelected,
                selects = headSelects,
                level = level,
                isHeard = isHeard,
                contentAlpha = contentAlpha,
                onSelected = onHeadSelected,
                onSettingsOpened = onHeadClicked,
            )
        }
        val row = remember(track, bars) { track.rowOf(bars) }
        StepTrackCells(
            // A locked row's line does not scroll, having no cells. The scroll takes the row's own direction, and
            // has no overscroll: an effect is each row's own, so a stretch or a bounce would pull the row dragged out of line.
            modifier = if (row != null) {
                Modifier
                    .graphicsLayer { alpha = contentAlpha() }
                    .fadingHorizontalEdges(horizontalScrollState)
                    .horizontalScroll(horizontalScrollState, overscrollEffect = null)
            } else {
                Modifier.graphicsLayer { alpha = contentAlpha() }
            },
            track = track,
            bars = row,
            beats = beats,
            stepWidth = stepWidth,
            stamp = stamp,
            litStep = litStep,
            audibility = audibility,
            appDirection = appDirection,
            onCellChanged = onCellChanged,
            lockedColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** How faded the name and the cells of a track the mix silences are, as a disabled control's content. */
private const val SILENT_ALPHA = 0.38f

/** How long a track takes to fade as it is muted or heard again. */
private const val AUDIBILITY_MILLIS = 350
