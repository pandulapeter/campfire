/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.foundation.ScrollState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.pandulapeter.campfire.presentation.ui.components.bounceHorizontalScroll
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest

/**
 * The style's tracks as rows of cells, every bar of the pattern one after another, laid out from the left in every
 * language ([StepGridRow]): each row's head stays put while a row too long for the width scrolls sideways beside it,
 * every row together (a plain scroll, never paged by the bar), and the rows scroll down under the pinned controls. The
 * cell being heard is lit, worked out per frame from the last beat heard and the tempo, so that nothing per step comes
 * from the audio thread. The row is not scrolled after the playhead: that would pull it away from a bar being edited
 * while another plays. A head opens its track's sheet, and Add track and the pattern's length follow the rows
 * ([StepGridFooter]), then [chordLane], scrolling with them.
 */
@Composable
internal fun BackingStepGrid(
    modifier: Modifier = Modifier,
    grid: StepGrid,
    heardBeat: StateFlow<MetronomeBeat?>,
    loop: BackingLoop?,
    scrollState: ScrollState,
    trackMix: BackingTrackMix,
    onCellChanged: (track: Int, bar: Int, step: Int, change: (BackingStep) -> BackingStep) -> Unit,
    onTrackHeadClicked: (track: Int) -> Unit,
    onTrackAdded: (BackingInstrument) -> Unit,
    onPatternBarsPicked: (Int) -> Unit,
    contentPadding: PaddingValues,
    chordLane: @Composable () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val litStep = rememberLitStep(grid = grid, heardBeat = heardBeat, loop = loop)
    val horizontalScrollState = rememberScrollState()
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val horizontalPadding = contentPadding.calculateStartPadding(layoutDirection) + contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN * 2
        val stepWidth = stepWidthOf(maxWidth - horizontalPadding - TRACK_HEAD_WIDTH, steps = grid.steps, bars = grid.bars)
        Column(
            modifier = Modifier
                .fadingTopEdge(scrollState)
                .bounceVerticalScroll(scrollState)
                .padding(
                    start = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
                    end = contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
                    top = 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 16.dp,
                ),
        ) {
            grid.tracks.forEach { track ->
                StepGridRow(
                    track = track,
                    grid = grid,
                    stepWidth = stepWidth,
                    litStep = litStep,
                    level = trackMix.of(track.index),
                    isHeard = trackMix.isHeard(track.index),
                    horizontalScrollState = horizontalScrollState,
                    appDirection = layoutDirection,
                    onHeadClicked = { onTrackHeadClicked(track.index) },
                    onCellChanged = { bar, step, change -> onCellChanged(track.index, bar, step, change) },
                )
            }
            StepGridFooter(
                bars = grid.bars,
                isAddTrackEnabled = canAddTrack(grid),
                onTrackAdded = onTrackAdded,
                onPatternBarsPicked = onPatternBarsPicked,
            )
            chordLane()
        }
    }
}

/**
 * One track's row: its head on the left and its steps running rightwards in every language, as a sequencer's time does
 * and as the playhead, the chord names, and the ChordPro steps read; the head's name, the cells' dropdowns, and a locked
 * row's line are in the app's direction ([appDirection]).
 */
@Composable
private fun StepGridRow(
    track: StepGridTrack,
    grid: StepGrid,
    stepWidth: Dp,
    litStep: LitStep?,
    level: BackingTrackLevel,
    isHeard: Boolean,
    horizontalScrollState: ScrollState,
    appDirection: LayoutDirection,
    onHeadClicked: () -> Unit,
    onCellChanged: (bar: Int, step: Int, change: (BackingStep) -> BackingStep) -> Unit,
) = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CompositionLocalProvider(LocalLayoutDirection provides appDirection) {
            StepTrackHead(track = track, level = level, isHeard = isHeard, onClick = onHeadClicked)
        }
        val bars = track.rowOf(grid.bars)
        StepTrackCells(
            // Every row scrolling sideways shares one state, whose range is that of the row measured last: a locked row's
            // short line, of no range, would leave the others unable to scroll. The scroll takes the row's own direction.
            modifier = if (bars != null) Modifier.bounceHorizontalScroll(horizontalScrollState) else Modifier,
            track = track,
            bars = bars,
            beats = grid.beats,
            stepWidth = stepWidth,
            litStep = litStep,
            appDirection = appDirection,
            onCellChanged = onCellChanged,
            lockedColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The cell being heard, or none while nothing plays or the count-in does. Woken a step at a time, so the grid recomposes
 * once a step, and nothing waits on a frame once the beat's last step is lit: a loop asking for every frame would keep
 * the screen from ever being idle. Only a beat heard, and a loop coming or going, restart the count: every edit makes a
 * new grid and every edit, mute, or fader a new loop, and one that started over would take its own moment for the
 * beat's, the lit step falling back to the beat's first; so both are read as they are when a step is worked out.
 */
@Composable
private fun rememberLitStep(grid: StepGrid, heardBeat: StateFlow<MetronomeBeat?>, loop: BackingLoop?): LitStep? {
    var litStep by remember { mutableStateOf<LitStep?>(null) }
    val currentGrid by rememberUpdatedState(grid)
    val currentLoop by rememberUpdatedState(loop)
    LaunchedEffect(heardBeat, loop != null) {
        if (loop == null) {
            litStep = null
            return@LaunchedEffect
        }
        heardBeat.collectLatest { beat ->
            val loopBar = beat?.accompanimentBar
            if (beat == null || loopBar == null) {
                litStep = null
                return@collectLatest
            }
            val heardAt = withFrameMillis { it }
            var millisSinceBeat = 0L
            while (true) {
                val bpm = currentLoop?.bpm ?: break
                val played = currentGrid
                litStep = litStepOf(
                    loopBar = loopBar,
                    beatIndex = beat.beatIndex,
                    millisSinceBeat = millisSinceBeat,
                    bpm = bpm,
                    beats = played.beats,
                    steps = played.steps,
                    bars = played.bars,
                )
                // Woken for the next step rather than every frame, and not at all once the beat's last step is lit.
                delay(millisToNextStepOf(millisSinceBeat, bpm = bpm, beats = played.beats, steps = played.steps) ?: break)
                millisSinceBeat = withFrameMillis { it } - heardAt
            }
        }
    }
    return litStep
}
