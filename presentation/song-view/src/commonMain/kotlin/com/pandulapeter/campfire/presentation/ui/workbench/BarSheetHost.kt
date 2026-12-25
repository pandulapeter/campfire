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

import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.BackingBarSheet
import com.pandulapeter.campfire.presentation.ui.chart.editableCellsOf
import com.pandulapeter.campfire.presentation.ui.chart.chordBefore
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.ChordSuggestions
import com.pandulapeter.campfire.chordpro.grid.SongBlock

/**
 * The sheet of the bar at [opened], drawn from [removedFrom] (the lane before Remove) until it has slid out, offering
 * first the chords the draft's blocks ([blocksOf], read only while a bar is open) and the lane's grids most likely want there (`ChordSuggestions`, in [key]). A
 * section a bar was repeated in flashes once the sheet has slid out, as one whose length was changed does.
 */
@Composable
internal fun BarSheetHost(
    lane: ChordLane,
    opened: Int?,
    removedFrom: ChordLane?,
    blocksOf: () -> List<SongBlock>,
    key: String?,
    keys: List<String>,
    notation: ChordNotation,
    change: (edit: ChordLane.(String) -> String) -> Unit,
    onRemoved: () -> Unit,
    onDismiss: () -> Unit,
) {
    val aftermath = rememberSheetAftermath()
    val shown = removedFrom ?: lane
    val bar = opened?.let(shown.bars::getOrNull)
    if (opened == null || bar == null) return
    BackingBarSheet(
        number = opened + 1,
        cells = editableCellsOf(bar),
        chordBefore = { cell -> chordBefore(shown.bars, opened, cell) },
        suggestionsOf = { before, chord ->
            val environment = shown.sectionOf(opened)?.let(shown.sections::getOrNull)?.environment
            if (environment == null) emptyList() else ChordSuggestions.atBar(blocksOf(), shown.sections, key, environment, before, chord)
        },
        keys = keys,
        notation = notation,
        canRemove = shown.bars.size > 1,
        onCellsChanged = { cells -> change { current -> withBar(current, opened, cells) } },
        onRepeat = {
            println("Backing bar repeated")
            change { current -> withBarRepeated(current, opened) }
            lane.sectionOf(opened)?.let { section -> aftermath.flash { PartJump.Grid(section) } }
        },
        onRemove = {
            if (removedFrom == null) {
                println("Backing bar removed")
                change { current -> withBarRemoved(current, opened) }
                onRemoved()
            }
        },
        onDismiss = {
            aftermath.closed(standingOn = null)
            onDismiss()
        },
    )
}
