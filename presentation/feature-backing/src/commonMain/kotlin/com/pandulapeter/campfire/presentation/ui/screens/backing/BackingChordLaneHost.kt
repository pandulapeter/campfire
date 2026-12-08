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
import com.pandulapeter.campfire.chordpro.grid.GridSection
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.ui.backing.BackingLoop
import com.pandulapeter.campfire.presentation.ui.chords.libraryKeys
import kotlinx.coroutines.flow.StateFlow

/**
 * The chord lane of [draft], a chart of its sections, and the sheet of the bar or the section opened in it. Every edit
 * goes through `ChordProGridWriter` or `ChordProGridSections` into the
 * draft's text as it is when the edit runs ([onDraftChanged]), its lane read again from it, which the player takes from the next beat, the loop keeping its place. The bar lit
 * is the one the last beat heard was in, so it moves a beat at a time, never per frame. Chords are drawn in the reader's
 * notation and picked among the keys spelled as they asked, as the Chords tab lists them.
 */
@Composable
internal fun BackingChordLaneHost(
    modifier: Modifier = Modifier,
    draft: String,
    key: String?,
    heardBeat: StateFlow<MetronomeBeat?>,
    loop: BackingLoop?,
    userPreferences: StateFlow<UserPreferences?>,
    onDraftChanged: (change: (String) -> String) -> Unit,
    onKeyMoved: (semitones: Int) -> Unit,
) {
    val preferences by userPreferences.collectAsStateWithLifecycle()
    val spelling = preferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default
    val notation = spelling.notation.toChordNotation()
    val keys = remember(spelling.accidentals) { libraryKeys(spelling.accidentals) }
    val lane = remember(draft) { chordLaneOf(draft) } ?: return
    val beat by heardBeat.collectAsStateWithLifecycle()
    val loopBar = beat?.accompanimentBar?.takeIf { loop != null }
    val litBar = loopBar?.let(lane::litBarOf)
    val litPass = loopBar?.let(lane::litPassOf)
    var openedBar by remember { mutableStateOf<Int?>(null) }
    var openedSection by remember { mutableStateOf<Int?>(null) }
    // The lane as it was when Remove was pressed, drawn until the sheet has slid out: the bar's index then names the
    // next bar, or none, which would take the sheet away at once. Its controls are inert meanwhile.
    var removedFrom by remember { mutableStateOf<ChordLane?>(null) }
    val change = { edit: ChordLane.(String) -> String ->
        if (removedFrom == null) onDraftChanged { current -> chordLaneOf(current)?.edit(current) ?: current }
    }
    val opened = openedBar
    val shown = removedFrom ?: lane
    val bar = opened?.let(shown.bars::getOrNull)
    if (opened != null && bar != null) {
        BackingBarSheet(
            number = opened + 1,
            cells = editableCellsOf(bar),
            chordBefore = { cell -> chordBefore(shown.bars, opened, cell) },
            keys = keys,
            notation = notation,
            canRemove = shown.bars.size > 1,
            onCellsChanged = { cells -> change { current -> withBar(current, opened, cells) } },
            onRepeat = {
                println("Backing bar repeated")
                change { current -> withBarRepeated(current, opened) }
            },
            onRemove = {
                if (removedFrom == null) {
                    println("Backing bar removed")
                    change { current -> withBarRemoved(current, opened) }
                    removedFrom = lane
                }
            },
            onDismiss = {
                openedBar = null
                removedFrom = null
            },
        )
    }
    SectionSheetHost(
        lane = lane,
        openedSection = openedSection,
        change = change,
        onMoved = { to -> openedSection = to },
        onDismiss = { openedSection = null },
    )
    BackingChordLane(
        modifier = modifier,
        lane = lane,
        key = key,
        litBar = litBar,
        litPass = litPass,
        notation = notation,
        onBarClicked = { openedBar = it },
        onBarAdded = { section ->
            println("Backing bar added")
            change { current -> withBarAdded(current, section) }
        },
        onSectionClicked = { openedSection = it },
        onSectionAdded = { label ->
            println("Backing section added")
            change { current -> withSectionAdded(current, label) }
        },
        onSectionMoved = { section, offset ->
            println("Backing section dragged")
            change { current -> withSectionMoved(current, section, offset) }
        },
        onKeyMoved = onKeyMoved,
    )
}

/**
 * The sheet of the section at [openedSection] of [lane], which follows the section when it is moved ([onMoved]). Once Remove is pressed it shows the section as it was until it
 * has slid out, every control inert, as the bar's sheet does: the index then names the next section, or none.
 */
@Composable
private fun SectionSheetHost(
    lane: ChordLane,
    openedSection: Int?,
    change: (edit: ChordLane.(String) -> String) -> Unit,
    onMoved: (to: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var removed by remember { mutableStateOf<Pair<Int, GridSection>?>(null) }
    val index = removed?.first ?: openedSection ?: return
    val section = removed?.second ?: lane.sections.getOrNull(index) ?: return
    val isRemoved = removed != null
    val edit = { action: ChordLane.(String) -> String -> if (!isRemoved) change(action) }
    BackingSectionSheet(
        title = sectionTitleOf(section, index),
        label = section.label,
        passes = section.passes,
        canMoveUp = index > 0,
        canMoveDown = index < lane.sections.lastIndex,
        canRemove = isRemoved || lane.sections.size > 1,
        onLabelChanged = { label ->
            println("Backing section renamed")
            edit { current -> withLabel(current, index, label) }
        },
        onPassesChanged = { passes ->
            println("Backing section played $passes times")
            edit { current -> withPasses(current, index, passes) }
        },
        onDuplicate = {
            println("Backing section duplicated")
            edit { current -> withSectionDuplicated(current, index) }
        },
        onMoved = { offset ->
            println("Backing section moved")
            edit { current -> withSectionMoved(current, index, offset) }
            // The sheet goes with the section it was opened on, to its new place.
            if (!isRemoved) onMoved(index + offset)
        },
        onRemove = {
            if (!isRemoved) {
                println("Backing section removed")
                edit { current -> withSectionRemoved(current, index) }
                removed = index to section
            }
        },
        onDismiss = {
            removed = null
            onDismiss()
        },
    )
}
