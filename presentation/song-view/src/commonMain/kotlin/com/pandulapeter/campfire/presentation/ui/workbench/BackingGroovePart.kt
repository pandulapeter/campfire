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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.backing_groove
import com.pandulapeter.campfire.presentation.resources.backing_groove_edited
import com.pandulapeter.campfire.presentation.resources.backing_groove_titled
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer

/**
 * The groove, the page's first part: the step grid of the [groove] edited, headed by [title] ([grooveTitleOf] on the
 * workbench, none on song details' groove sheet, whose own title names it); under the title, at the grid's margins, the pills picking its
 * style and setting the time signature ([styleControls], a [BackingSettingsRow] given its padding), then the chart's
 * grooves to pick the one edited from where sections play more than one ([grooveChips]), scrolling with the page rather than
 * pinned, so the pinned height is the transport's alone. A head opens its track's sheet, which the screen hosts
 * ([onTrackHeadClicked]).
 */
@Composable
internal fun BackingGroovePart(
    modifier: Modifier = Modifier,
    title: String?,
    groove: String?,
    grooveChips: @Composable (startPadding: Dp, endPadding: Dp) -> Unit,
    styleControls: @Composable (Modifier) -> Unit,
    grid: StepGrid?,
    player: BackingPlayer,
    edits: BackingEdits,
    stamps: StepStamps,
    onTrackHeadClicked: (track: Int) -> Unit,
    contentPadding: PaddingValues,
) = BackingPart(
    modifier = modifier,
    title = title,
    contentPadding = contentPadding,
) {
    val layoutDirection = LocalLayoutDirection.current
    styleControls(
        Modifier.padding(
            start = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
            end = contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
            bottom = 8.dp,
        ),
    )
    grooveChips(
        contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
        contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
    )
    if (grid != null) {
        BackingGrooveGrid(
            grid = grid,
            groove = groove,
            player = player,
            edits = edits,
            stamps = stamps,
            onTrackHeadClicked = onTrackHeadClicked,
            contentPadding = contentPadding,
        )
    }
}

/**
 * The groove's step grid, every edit of a cell, a track, the steps per beat, or the pattern's length written into the
 * style.
 */
@Composable
private fun BackingGrooveGrid(
    grid: StepGrid,
    groove: String?,
    player: BackingPlayer,
    edits: BackingEdits,
    stamps: StepStamps,
    onTrackHeadClicked: (track: Int) -> Unit,
    contentPadding: PaddingValues,
) {
    val loop by player.loop.collectAsStateWithLifecycle()
    val trackMix by player.trackMix.collectAsStateWithLifecycle()
    BackingStepGrid(
        grid = grid,
        heardBeat = player.heardBeat,
        loop = loop,
        groove = groove,
        trackMix = trackMix.of(groove),
        stamps = stamps,
        onCellChanged = { track, bar, step, change ->
            println("Backing step edited")
            edits.changeStyle { current, currentGrid -> current.withCell(currentGrid, track = track, bar = bar, step = step, change = change) }
        },
        onTrackHeadClicked = onTrackHeadClicked,
        onTrackAdded = { instrument ->
            println("Backing track added: ${instrument.id}")
            edits.changeStyle { current, currentGrid -> current.withTrackAdded(currentGrid, instrument) }
        },
        onStepsPerBeatPicked = { steps ->
            println("Backing steps per beat picked: $steps steps a bar")
            edits.changeStyle { current, _ -> current.atResolution(steps) }
        },
        onPatternBarsPicked = { bars ->
            println("Backing pattern made $bars bars long")
            edits.changeStyle { current, currentGrid -> current.withPatternBars(currentGrid, bars) }
        },
        contentPadding = contentPadding,
    )
}

/**
 * The workbench's heading of the groove: its name ([grooveName]), `*` beside it while it differs from the version picked
 * or saved, else Groove.
 */
@Composable
internal fun grooveTitleOf(grooveName: GrooveName?) = when {
    grooveName == null -> stringResource(Res.string.backing_groove)
    grooveName.isEdited -> textResource(Res.string.backing_groove_edited, grooveName.name)
    else -> textResource(Res.string.backing_groove_titled, grooveName.name)
}
