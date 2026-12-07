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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.ui.backing.BackingLoop
import com.pandulapeter.campfire.presentation.ui.chords.libraryKeys
import kotlinx.coroutines.flow.StateFlow

/**
 * The chord lane of [draft] and the sheet of the bar opened in it. Every edit goes through `ChordProGridWriter` into the
 * draft's text as it is when the edit runs ([onDraftChanged]), its lane read again from it, which the player takes from the next beat, the loop keeping its place. The bar lit
 * is the one the last beat heard was in, so it moves a beat at a time, never per frame. Chords are drawn in the reader's
 * notation and picked among the keys spelled as they asked, as the Chords tab lists them.
 */
@Composable
internal fun BackingChordLaneHost(
    modifier: Modifier = Modifier,
    draft: String,
    heardBeat: StateFlow<MetronomeBeat?>,
    loop: BackingLoop?,
    userPreferences: StateFlow<UserPreferences?>,
    onDraftChanged: (change: (String) -> String) -> Unit,
) {
    val preferences by userPreferences.collectAsStateWithLifecycle()
    val spelling = preferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default
    val notation = spelling.notation.toChordNotation()
    val keys = remember(spelling.accidentals) { libraryKeys(spelling.accidentals) }
    val lane = remember(draft) { chordLaneOf(draft) } ?: return
    val beat by heardBeat.collectAsStateWithLifecycle()
    val litBar = beat?.accompanimentBar?.takeIf { loop != null }?.let(lane::litBarOf)
    var openedBar by remember { mutableStateOf<Int?>(null) }
    val change = { edit: ChordLane.(String) -> String -> onDraftChanged { current -> chordLaneOf(current)?.edit(current) ?: current } }
    val opened = openedBar
    val bar = opened?.let(lane.bars::getOrNull)
    if (opened != null && bar != null) {
        BackingBarSheet(
            number = opened + 1,
            cells = editableCellsOf(bar),
            chordBefore = { cell -> chordBefore(lane.bars, opened, cell) },
            keys = keys,
            notation = notation,
            canRemove = lane.bars.size > 1,
            onCellsChanged = { cells -> change { current -> withBar(current, opened, cells) } },
            onRepeat = {
                println("Backing bar repeated")
                change { current -> withBarRepeated(current, opened) }
            },
            onRemove = {
                println("Backing bar removed")
                change { current -> withBarRemoved(current, opened) }
            },
            onDismiss = { openedBar = null },
        )
    }
    BackingChordLane(
        modifier = modifier,
        bars = lane.bars,
        litBar = litBar,
        notation = notation,
        onBarClicked = { openedBar = it },
        onBarAdded = {
            println("Backing bar added")
            change { current -> withBarAdded(current) }
        },
    )
}
