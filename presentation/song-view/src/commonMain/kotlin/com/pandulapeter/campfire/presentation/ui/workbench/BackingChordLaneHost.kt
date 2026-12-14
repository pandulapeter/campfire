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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.BackingLoop
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.chart.BackingChordLane
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf
import com.pandulapeter.campfire.presentation.ui.chords.libraryKeys
import kotlinx.coroutines.flow.StateFlow

/**
 * The chord lane of the draft [reading] has read, a chart of its sections, and the sheet of the bar or the section opened
 * in it. Every edit goes through `ChordProGridWriter` or `ChordProGridSections` into the draft's text as it is when the
 * edit runs ([onDraftChanged], one undo step with the edit before it where both name the same merge), its lane read
 * again from it, which the player takes from the next beat, the loop keeping its place. The bar lit is the one the last
 * beat heard was in, so it moves a beat at a time, never per frame. Chords are drawn in the reader's notation and picked
 * among the keys spelled as they asked, as the Chords tab lists them. A song ([isSong]) is drawn with its words instead
 * ([VisualSongHost]), without its backing where [isBackingShown] is false. The lane hears the draft's tabs for the
 * session's reader, as its loop does, and lights nothing while a tab loops alone (`BackingLoop.onlyTab`), whose bars
 * are none of its own.
 */
@Composable
internal fun BackingChordLaneHost(
    modifier: Modifier = Modifier,
    reading: BackingDraftReading,
    sectionDragScroll: SectionDragScroll,
    heardBeat: StateFlow<MetronomeBeat?>,
    loop: BackingLoop?,
    userPreferences: StateFlow<UserPreferences?>,
    readingOf: (text: String) -> BackingDraftReading,
    styles: BackingStyles,
    session: BackingSession,
    onDraftChanged: (merge: Any?, change: (String) -> String) -> Unit,
    isSong: Boolean,
    isBackingShown: Boolean,
) {
    val preferences by userPreferences.collectAsStateWithLifecycle()
    val spelling = preferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default
    val notation = spelling.notation.toChordNotation()
    val keys = remember(spelling.accidentals) { libraryKeys(spelling.accidentals) }
    val lane = rememberLaneOf(reading, session.tabs, session.tunes)
    val currentReading by rememberUpdatedState(reading)
    val beat = rememberSongBeat(heardBeat.collectAsStateWithLifecycle(), loop)
    val isLooping = loop != null && loop.onlyTab == null
    // Derived, and read only by the lane, so a beat recomposes nothing here (nor an open sheet) and the lane only when the
    // lit bar or pass changes. The lane and whether a loop plays are keys rather than updated states, so a new draft's lit
    // bar is worked out from the new lane in the same frame; the loop itself, new on every edit, is not, so that an edit
    // leaves the sections it did not touch skipping.
    val litBar = remember(lane, isLooping) { derivedStateOf { beat.value?.accompanimentBar?.takeIf { isLooping }?.let { lane?.litBarOf(it) } } }
    val litPass = remember(lane, isLooping) { derivedStateOf { beat.value?.accompanimentBar?.takeIf { isLooping }?.let { lane?.litPassOf(it) } } }
    val litSung = remember(lane, isLooping) { derivedStateOf { beat.value?.accompanimentBar?.takeIf { isLooping }?.let { lane?.litSungOf(it) } } }
    // The lane as it was when a bar's Remove was pressed, drawn until the sheet has slid out: the bar's index then names
    // the next bar, or none, which would take the sheet away at once. Its controls are inert meanwhile.
    var removedFrom by remember { mutableStateOf<ChordLane?>(null) }
    val lanes = rememberLaneEdits(readingOf = readingOf, onDraftChanged = onDraftChanged, isInert = { removedFrom != null }, keepsStyles = isSong)
    if (isSong) {
        VisualSongHost(
            modifier = modifier,
            reading = reading,
            lane = lane,
            sectionDragScroll = sectionDragScroll,
            beat = { beat.value?.takeIf { loop != null } },
            readLitBar = { litBar.value },
            readLitPass = { litPass.value },
            readLitSung = { litSung.value },
            keys = keys,
            notation = notation,
            styles = styles,
            session = session,
            edits = lanes,
            removedFrom = removedFrom,
            onRemovedFrom = { removedFrom = it },
            isBackingShown = isBackingShown,
        )
        return
    }
    // The groovebox's draft always has a grid.
    lane ?: return
    var openedBar by remember { mutableStateOf<Int?>(null) }
    var openedSection by remember { mutableStateOf<Int?>(null) }
    BarSheetHost(
        lane = lane,
        opened = openedBar,
        removedFrom = removedFrom,
        blocksOf = { ChordProSongBlocks.blocksOf(currentReading.text) },
        key = reading.key,
        keys = keys,
        notation = notation,
        change = lanes::change,
        onRemoved = { removedFrom = lane },
        onDismiss = {
            openedBar = null
            removedFrom = null
        },
    )
    SectionSheetHost(
        lane = lane,
        reading = reading,
        openedSection = openedSection,
        gridTitles = emptyMap(),
        styles = styles,
        session = session,
        change = lanes::changeMerged,
        isSong = false,
        isBackingShown = true,
        onMoved = { index, offset ->
            lanes.change { current -> withSectionMoved(current, index, offset) }
            // The sheet goes with the section it was opened on, to its new place.
            openedSection = index + offset
        },
        canMove = { index, offset -> index + offset in lane.sections.indices },
        onDismiss = { openedSection = null },
    )
    BackingChordLane(
        modifier = modifier,
        lane = lane,
        songStyle = reading.style?.name,
        sectionDragScroll = sectionDragScroll,
        readLitBar = { litBar.value },
        readLitPass = { litPass.value },
        readBeat = { beat.value?.takeIf { isLooping } },
        notation = notation,
        onBarClicked = { openedBar = it },
        onBarAdded = { section ->
            println("Backing bar added")
            lanes.change { current -> withBarAdded(current, section) }
        },
        onSectionClicked = { index ->
            openedSection = index
            // The style part edits the style of the section last opened.
            session.edit(lane.sections.getOrNull(index)?.styleName?.takeUnless { it == currentReading.style?.name })
        },
        onSectionAdded = { label ->
            println("Backing section added")
            lanes.change { current -> withSectionAdded(current, label) }
        },
        onSectionMoved = { section, offset ->
            println("Backing section dragged")
            lanes.change { current -> withSectionMoved(current, section, offset) }
        },
    )
}

/**
 * The lane of [reading], its tabs heard as [tabs] reads them. An edit reads the draft again, so the lane is a new instance even where the chart did not change:
 * the one before is kept while it is equal, so that each section compares it by identity rather than walking the whole
 * lane. A plain holder rather than a state, as it is written while composing.
 */
@Composable
private fun rememberLaneOf(reading: BackingDraftReading, tabs: TabPlayer?, tunes: Map<Int, PlayableTune>): ChordLane? {
    val lastLane = remember { arrayOfNulls<ChordLane>(1) }
    return remember(reading, tabs, tunes) { chordLaneOf(reading, tabs, tunes).let { new -> if (new == lastLane[0]) lastLane[0] else new.also { lastLane[0] = it } } }
}
