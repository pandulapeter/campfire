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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.components.only

/**
 * The Groove tab: the step grid, its style picked and its time signature set over the tabs ([BackingSettingsRow]); its preview is the
 * style block the grid writes ([groovePreviewOf]). A head opens its track's sheet, which the screen hosts
 * ([onTrackHeadClicked]).
 */
@Composable
internal fun BackingGroovePage(
    modifier: Modifier = Modifier,
    draft: String,
    style: BackingStyle?,
    grid: StepGrid?,
    player: BackingPlayer,
    edits: BackingEdits,
    scrollState: ScrollState,
    onTrackHeadClicked: (track: Int) -> Unit,
    contentPadding: PaddingValues,
) = BackingTabPage(
    modifier = modifier,
    tab = BackingTab.GROOVE,
    contentPadding = contentPadding,
    editor = { paneModifier ->
        Column(modifier = paneModifier) {
            if (grid != null) {
                BackingGrooveGrid(
                    modifier = Modifier.weight(1f),
                    grid = grid,
                    player = player,
                    edits = edits,
                    scrollState = scrollState,
                    onTrackHeadClicked = onTrackHeadClicked,
                    contentPadding = contentPadding,
                )
            }
        }
    },
    preview = { paneModifier ->
        val text = remember(draft) { groovePreviewOf(draft) }
        BackingTextPreview(modifier = paneModifier, text = text, contentPadding = contentPadding)
    },
)

/** The step grid of the Groove tab, every edit of a cell, a track, or the pattern's length written into the style. */
@Composable
private fun BackingGrooveGrid(
    modifier: Modifier,
    grid: StepGrid,
    player: BackingPlayer,
    edits: BackingEdits,
    scrollState: ScrollState,
    onTrackHeadClicked: (track: Int) -> Unit,
    contentPadding: PaddingValues,
) {
    val loop by player.loop.collectAsStateWithLifecycle()
    val trackMix by player.trackMix.collectAsStateWithLifecycle()
    BackingStepGrid(
        modifier = modifier,
        grid = grid,
        heardBeat = player.heardBeat,
        loop = loop,
        scrollState = scrollState,
        trackMix = trackMix,
        onCellChanged = { track, bar, step, change ->
            println("Backing step edited")
            edits.changeStyle { current, currentGrid -> current.withCell(currentGrid, track = track, bar = bar, step = step, change = change) }
        },
        onTrackHeadClicked = onTrackHeadClicked,
        onTrackAdded = { instrument ->
            println("Backing track added: ${instrument.id}")
            edits.changeStyle { current, currentGrid -> current.withTrackAdded(currentGrid, instrument) }
        },
        onPatternBarsPicked = { bars ->
            println("Backing pattern made $bars bars long")
            edits.changeStyle { current, currentGrid -> current.withPatternBars(currentGrid, bars) }
        },
        contentPadding = contentPadding.only(start = true, end = true, bottom = true),
    )
}
