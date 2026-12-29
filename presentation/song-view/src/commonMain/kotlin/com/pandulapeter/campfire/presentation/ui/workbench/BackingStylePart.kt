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

import androidx.compose.foundation.layout.Box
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
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.chart.HeadNote
import com.pandulapeter.campfire.presentation.ui.chart.HeadNoteText

/**
 * The style, the page's first part: the step grid of the [styleName] edited, headed by [title] (Style on the
 * workbench, the style's name being its style pill's; none on the style sheet, whose own title names it); under the title, at the grid's margins, the pills picking its
 * style and setting the time signature ([styleControls], a [BackingSettingsRow] given its padding), then the chart's
 * styles to pick the one edited from where sections play more than one ([styleChips]), scrolling with the page rather than
 * pinned, so the pinned height is the transport's alone, and under them the [chipsNote] where there is one (which parts
 * play the style, on the song editor's Visual pane, each a link to the part), the title's row ending in its [titleAction], or pinned on the transport's line ([pinnedTitle]). A head opens its
 * track's sheet, which the screen hosts ([onTrackHeadClicked]).
 */
@Composable
internal fun BackingStylePart(
    modifier: Modifier = Modifier,
    title: String?,
    styleName: String?,
    styleChips: @Composable (startPadding: Dp, endPadding: Dp) -> Unit,
    styleControls: @Composable (Modifier) -> Unit,
    grid: StepGrid?,
    player: BackingPlayer,
    edits: BackingEdits,
    stamps: StepStamps,
    onTrackHeadClicked: (track: Int) -> Unit,
    contentPadding: PaddingValues,
    titleAction: (@Composable () -> Unit)? = null,
    chipsNote: HeadNote? = null,
    pinnedTitle: PinnedPartTitleState? = null,
    isLocked: Boolean = false,
) = BackingPart(
    modifier = modifier,
    title = title,
    contentPadding = contentPadding,
    action = titleAction,
    pinnedTitle = pinnedTitle,
) {
    val layoutDirection = LocalLayoutDirection.current
    styleControls(
        Modifier.padding(
            start = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
            end = contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
            bottom = 8.dp,
        ),
    )
    styleChips(
        contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
        contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
    )
    if (chipsNote != null) {
        Box(
            modifier = Modifier.padding(
                start = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
                end = contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
                bottom = 8.dp,
            ),
        ) {
            HeadNoteText(note = chipsNote)
        }
    }
    if (grid != null) {
        BackingStyleGrid(
            grid = grid,
            styleName = styleName,
            player = player,
            edits = edits,
            stamps = stamps,
            onTrackHeadClicked = onTrackHeadClicked,
            isLocked = isLocked,
            contentPadding = contentPadding,
        )
    }
}

/**
 * The style's step grid, every edit of a cell, a track, the steps per beat, or the pattern's length written into the
 * style.
 */
@Composable
private fun BackingStyleGrid(
    grid: StepGrid,
    styleName: String?,
    player: BackingPlayer,
    edits: BackingEdits,
    stamps: StepStamps,
    onTrackHeadClicked: (track: Int) -> Unit,
    isLocked: Boolean,
    contentPadding: PaddingValues,
) {
    val loop by player.loop.collectAsStateWithLifecycle()
    val trackMix by player.trackMix.collectAsStateWithLifecycle()
    BackingStepGrid(
        grid = grid,
        heardBeat = player.heardBeat,
        loop = loop,
        styleName = styleName,
        trackMix = trackMix.of(styleName),
        stamps = stamps,
        onCellChanged = { track, bar, step, change ->
            println("Backing step edited")
            edits.changeStyle { current, currentGrid -> current.withCell(currentGrid, track = track, bar = bar, step = step, change = change) }
        },
        onTrackHeadClicked = onTrackHeadClicked,
        onTrackAdded = { instrument ->
            println("Backing track added: ${instrument.id}")
            edits.changeStyle { current, currentGrid -> current.withTrackAdded(currentGrid, instrument) }
            // The strip serves the track just added, so that its values are there to pick before the first tap writes one.
            stamps.touch(addedTrackKeyOf(grid, instrument))
        },
        onStepsPerBeatPicked = { steps ->
            println("Backing steps per beat picked: $steps steps a bar")
            edits.changeStyle { current, _ -> current.atResolution(steps) }
        },
        onPatternBarsPicked = { bars ->
            println("Backing pattern made $bars bars long")
            edits.changePatternBars(bars)
        },
        isLocked = isLocked,
        contentPadding = contentPadding,
    )
}
