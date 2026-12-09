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
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import com.pandulapeter.campfire.presentation.ui.chart.sectionTitleOf
import com.pandulapeter.campfire.presentation.ui.chart.BackingSectionSheet
import com.pandulapeter.campfire.presentation.ui.chart.SectionTiming
import com.pandulapeter.campfire.presentation.ui.chart.BackingBarSheet
import com.pandulapeter.campfire.presentation.ui.chart.BackingChordLane
import com.pandulapeter.campfire.presentation.ui.chart.editableCellsOf
import com.pandulapeter.campfire.presentation.ui.chart.chordBefore
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.songChartPartsOf
import com.pandulapeter.campfire.presentation.ui.songLayout.rememberDefaultSectionLabels
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSuggestions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.grid.GridSection
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.BackingLoop
import com.pandulapeter.campfire.presentation.ui.chords.libraryKeys
import kotlinx.coroutines.flow.StateFlow
import com.pandulapeter.campfire.presentation.ui.chart.AddSectionButton
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingText
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections

/**
 * The chord lane of the draft [reading] has read, a chart of its sections, and the sheet of the bar or the section opened in it. Every edit
 * goes through `ChordProGridWriter` or `ChordProGridSections` into the
 * draft's text as it is when the edit runs ([onDraftChanged], one undo step with the edit before it where both name the
 * same merge), its lane read again from it, which the player takes from the next beat, the loop keeping its place. The bar lit
 * is the one the last beat heard was in, so it moves a beat at a time, never per frame. Chords are drawn in the reader's
 * notation and picked among the keys spelled as they asked, as the Chords tab lists them. On a song ([isSong]) the
 * sections keep their order and the chart is the song's parts, its lyric sections each a row opening its own sheet
 * ([SungSectionSheetHost]), under the suggestions to sing sections over a grid they match.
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
    grooves: BackingGrooves,
    session: BackingSession,
    onDraftChanged: (merge: Any?, change: (String) -> String) -> Unit,
    isSong: Boolean,
) {
    val preferences by userPreferences.collectAsStateWithLifecycle()
    val spelling = preferences?.chordSpelling ?: UserPreferences.ChordSpelling.Default
    val notation = spelling.notation.toChordNotation()
    val keys = remember(spelling.accidentals) { libraryKeys(spelling.accidentals) }
    val lane = remember(reading) { chordLaneOf(reading) } ?: return FirstSectionButton(isSong = isSong, onDraftChanged = { onDraftChanged(null, it) })
    val beat = heardBeat.collectAsStateWithLifecycle()
    // Derived, and read only by the lane, so a beat recomposes nothing here (nor an open sheet) and the lane only when the
    // lit bar or pass changes. The lane and the loop are keys rather than updated states, so a new draft's lit bar is
    // worked out from the new lane in the same frame.
    val litBar = remember(lane, loop) { derivedStateOf { beat.value?.accompanimentBar?.takeIf { loop != null }?.let(lane::litBarOf) } }
    val litPass = remember(lane, loop) { derivedStateOf { beat.value?.accompanimentBar?.takeIf { loop != null }?.let(lane::litPassOf) } }
    val litSung = remember(lane, loop) { derivedStateOf { beat.value?.accompanimentBar?.takeIf { loop != null }?.let(lane::litSungOf) } }
    val songParts = if (isSong) rememberSongChartParts(reading, lane) else null
    var openedBar by remember { mutableStateOf<Int?>(null) }
    var openedSection by remember { mutableStateOf<Int?>(null) }
    var openedSung by remember { mutableStateOf<Int?>(null) }
    // The lane as it was when Remove was pressed, drawn until the sheet has slid out: the bar's index then names the
    // next bar, or none, which would take the sheet away at once. Its controls are inert meanwhile.
    var removedFrom by remember { mutableStateOf<ChordLane?>(null) }
    val changeMerged = { merge: Any?, edit: ChordLane.(String) -> String ->
        if (removedFrom == null) {
            onDraftChanged(merge) { current ->
                val changed = chordLaneOf(readingOf(current))?.edit(current) ?: current
                if (changed == current) current else BackingDraftText.withoutGroovesLeft(current, changed)
            }
        }
    }
    val change = { edit: ChordLane.(String) -> String -> changeMerged(null, edit) }
    val changeText = { edit: (String) -> String ->
        onDraftChanged(null) { current -> edit(current).let { if (it == current) current else BackingDraftText.withoutGroovesLeft(current, it) } }
    }
    BarSheetHost(
        lane = lane,
        opened = openedBar,
        removedFrom = removedFrom,
        keys = keys,
        notation = notation,
        change = change,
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
        grooves = grooves,
        session = session,
        change = changeMerged,
        isSong = isSong,
        onMoved = if (isSong) null else { to: Int -> openedSection = to },
        onDismiss = { openedSection = null },
    )
    if (songParts != null) {
        SungSectionSheetHost(
            lane = lane,
            reading = reading,
            songParts = songParts,
            opened = openedSung,
            grooves = grooves,
            session = session,
            changeText = changeText,
            onOpened = { openedSung = it },
        )
    }
    BackingChordLane(
        modifier = modifier,
        lane = lane,
        songParts = songParts,
        songGroove = reading.style?.name,
        sectionDragScroll = sectionDragScroll,
        readLitBar = { litBar.value },
        readLitPass = { litPass.value },
        readLitSung = { litSung.value },
        notation = notation,
        onBarClicked = { openedBar = it },
        onBarAdded = { section ->
            println("Backing bar added")
            change { current -> withBarAdded(current, section) }
        },
        onSectionClicked = { index ->
            openedSection = index
            // The groove part edits the groove of the section last opened.
            session.edit(lane.sections.getOrNull(index)?.groove?.takeUnless { it == reading.style?.name })
        },
        onSungClicked = { section ->
            openedSung = section
            session.edit(reading.lyricSections.firstOrNull { it.section == section }?.sungOver?.groove?.takeUnless { it == reading.style?.name })
        },
        onSuggestionTaken = { environment ->
            println("Backing suggestion taken: ${songParts?.suggestions?.firstOrNull { it.environment == environment }?.sections?.size} parts")
            changeText { current -> ChordProSungSuggestions.withSuggestionTaken(current, environment) }
        },
        onSectionAdded = { label ->
            println("Backing section added")
            change { current -> withSectionAdded(current, label) }
        },
        onSectionMoved = if (isSong) null else { section, offset ->
            println("Backing section dragged")
            change { current -> withSectionMoved(current, section, offset) }
        },
    )
}

/**
 * What the chart of a draft with no grid shows: on a song, Add section alone, its first section written above the song's
 * own first one, where Chart from chords writes a chart ([SongBackingText.startingChartOf]); nothing on the groovebox,
 * whose draft always has one.
 */
@Composable
private fun FirstSectionButton(isSong: Boolean, onDraftChanged: (change: (String) -> String) -> Unit) {
    if (!isSong) return
    AddSectionButton(
        onSectionAdded = { label ->
            println("Backing section added")
            onDraftChanged { current ->
                ChordProGridSections.withChartInserted(current, ChordProGridSections.chartLineOf(current), SongBackingText.startingChartOf(label))
            }
        },
    )
}

/** The chart of the song [reading] holds on [lane], its rows named as the song view names its sections. */
@Composable
private fun rememberSongChartParts(reading: BackingDraftReading, lane: ChordLane): SongChartParts {
    val labels = rememberDefaultSectionLabels()
    return remember(reading, lane, labels) { songChartPartsOf(lane, reading.lyricSections, reading.song, labels, reading.sungSuggestions) }
}

/** The sheet of the bar at [opened], drawn from [removedFrom] (the lane before Remove) until it has slid out. */
@Composable
private fun BarSheetHost(
    lane: ChordLane,
    opened: Int?,
    removedFrom: ChordLane?,
    keys: List<String>,
    notation: ChordNotation,
    change: (edit: ChordLane.(String) -> String) -> Unit,
    onRemoved: () -> Unit,
    onDismiss: () -> Unit,
) {
    val shown = removedFrom ?: lane
    val bar = opened?.let(shown.bars::getOrNull)
    if (opened == null || bar == null) return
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
                onRemoved()
            }
        },
        onDismiss = onDismiss,
    )
}

/**
 * The sheet of the section at [openedSection] of [lane], which follows the section when it is moved ([onMoved]), and its
 * groove picker ([SectionGroovePicker]). Once Remove is pressed it shows the section as it was until it
 * has slid out, every control inert, as the bar's sheet does: the index then names the next section, or none.
 */
@Composable
private fun SectionSheetHost(
    lane: ChordLane,
    reading: BackingDraftReading,
    openedSection: Int?,
    grooves: BackingGrooves,
    session: BackingSession,
    change: (merge: Any?, edit: ChordLane.(String) -> String) -> Unit,
    isSong: Boolean,
    onMoved: ((to: Int) -> Unit)?,
    onDismiss: () -> Unit,
) {
    var removed by remember { mutableStateOf<Pair<Int, GridSection>?>(null) }
    var isPickingGroove by remember { mutableStateOf(false) }
    val index = removed?.first ?: openedSection ?: return
    val section = removed?.second ?: lane.sections.getOrNull(index) ?: return
    val isRemoved = removed != null
    if (isPickingGroove && !isRemoved) {
        SectionGroovePicker(
            section = section,
            reading = reading,
            grooves = grooves,
            session = session,
            onDismiss = { isPickingGroove = false },
        )
    }
    val editMerged = { merge: Any?, action: ChordLane.(String) -> String -> if (!isRemoved) change(merge, action) }
    val edit = { action: ChordLane.(String) -> String -> editMerged(null, action) }
    BackingSectionSheet(
        title = sectionTitleOf(section, index),
        label = section.label,
        groove = section.groove?.takeUnless { it == reading.style?.name },
        passes = section.passes,
        isShown = (!section.isHidden).takeIf { isSong },
        timing = sectionTimingOf(reading, section.environment),
        canMoveUp = index > 0,
        canMoveDown = index < lane.sections.lastIndex,
        canRemove = isRemoved || lane.sections.size > 1,
        onLabelChanged = { label ->
            println("Backing section renamed")
            edit { current -> withLabel(current, index, label) }
        },
        onGrooveClicked = { if (!isRemoved) isPickingGroove = true },
        onPassesChanged = { passes ->
            println("Backing section played $passes times")
            edit { current -> withPasses(current, index, passes) }
        },
        onShownChanged = { isShown ->
            println(if (isShown) "Backing section shown in the song" else "Backing section hidden from the song")
            edit { current -> withShown(current, index, isShown) }
        },
        onTempoChanged = { bpm ->
            println(if (bpm == null) "Backing section tempo reset" else "Backing section tempo set")
            // A run of steps, taps, and typed values on one section's stepper is one undo step, as the song's tempo is.
            editMerged(SectionTempoEdit(section.environment)) { current -> withTempo(current, index, bpm) }
        },
        onTimeSignatureChanged = { timeSignature ->
            println("Backing section time signature set: $timeSignature")
            edit { current ->
                withTimeSignature(current, index, timeSignature) { id -> grooves.builtIns.value?.firstOrNull { it.first == id }?.second }
            }
        },
        onDuplicate = {
            println("Backing section duplicated")
            edit { current -> withSectionDuplicated(current, index) }
        },
        onMoved = if (onMoved == null) null else { offset ->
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

/** What a section's tempo edits merge by: its grid, so a run of them on one section is undone as one. */
private data class SectionTempoEdit(val environment: Int)

/** The tempo and time signature of the grid [environment] as its sheet shows them. */
private fun sectionTimingOf(reading: BackingDraftReading, environment: Int): SectionTiming {
    val timing = reading.sectionTimings.getOrNull(environment)
    return SectionTiming(
        bpm = reading.tempoOf(environment),
        timeSignature = reading.timeSignatureOf(environment),
        isOwnTempo = timing?.hasOwnTempo == true,
        isOwnTime = timing?.hasOwnTime == true,
        isOpening = timing?.isOpening != false,
    )
}
