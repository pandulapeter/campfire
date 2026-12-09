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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricChords
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricWords
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSuggestions
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingText
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.LitSung
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.songChartPartsOf
import com.pandulapeter.campfire.presentation.ui.songLayout.rememberDefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.LocalGridBacking
import com.pandulapeter.campfire.presentation.ui.visual.AddLineSheet
import com.pandulapeter.campfire.presentation.ui.visual.LocalPickedChordPlace
import com.pandulapeter.campfire.presentation.ui.visual.LyricChordPlace
import com.pandulapeter.campfire.presentation.ui.visual.PickedChordPlace
import com.pandulapeter.campfire.presentation.ui.visual.VisualSong
import com.pandulapeter.campfire.presentation.ui.visual.VisualSongActions
import com.pandulapeter.campfire.presentation.ui.visual.blockOffsetOf
import com.pandulapeter.campfire.presentation.ui.visual.lineAddedAfter
import com.pandulapeter.campfire.presentation.ui.visual.partOfSection
import com.pandulapeter.campfire.presentation.ui.visual.sectionAfterMove
import com.pandulapeter.campfire.presentation.ui.visual.shownBlocksOf

/**
 * The song of the editor's Visual pane ([VisualSong]) and every sheet it opens: a grid's bar and section sheets, as the
 * chord lane's ([BarSheetHost], [SectionSheetHost], a section moving with the part holding it), a part's
 * ([VisualSectionSheetHost]), a chord's ([LyricChordSheetHost]), and Add line ([AddLineSheet]). Every edit is written
 * into the draft's text as it is when it runs ([edits], one undo step), a part found by its place among the song's
 * blocks (`ChordProSongBlocks`) and a chord by its line and bracket (`ChordProLyricChords`). The chord heard over a
 * sung syllable is lit as on song details, through a backing that only lights ([visualGridBackingOf]). Without the
 * backing ([isBackingShown] false) only the song's own editing is offered: no suggestions, Add section, grooves, or
 * timings, no sheet's backing controls, and no grid hidden from the song, a move passing one ([shownBlocksOf]).
 */
@Composable
internal fun VisualSongHost(
    modifier: Modifier,
    reading: BackingDraftReading,
    lane: ChordLane?,
    sectionDragScroll: SectionDragScroll,
    beat: () -> MetronomeBeat?,
    readLitBar: () -> Int?,
    readLitPass: () -> Int?,
    readLitSung: () -> LitSung?,
    keys: List<String>,
    notation: ChordNotation,
    grooves: BackingGrooves,
    session: BackingSession,
    edits: LaneEdits,
    removedFrom: ChordLane?,
    onRemovedFrom: (ChordLane?) -> Unit,
    isBackingShown: Boolean,
) {
    val labels = rememberDefaultSectionLabels()
    val parts = remember(reading, lane, labels) {
        songChartPartsOf(ChordProSongBlocks.blocksOf(reading.text), lane, reading.lyricSections, reading.song, labels, reading.sungSuggestions)
    }
    val shownBlocks = remember(parts, lane, isBackingShown) { shownBlocksOf(parts.parts, lane, isBackingShown) }
    var openedBar by remember { mutableStateOf<Int?>(null) }
    var openedSection by remember { mutableStateOf<Int?>(null) }
    var openedPart by remember { mutableStateOf<Int?>(null) }
    var openedChord by remember { mutableStateOf<LyricChordPlace?>(null) }
    var addingLineTo by remember { mutableStateOf<Int?>(null) }
    var chordSheetTop by remember { mutableStateOf<Float?>(null) }
    if (lane != null) {
        GridSheetHosts(
            lane = lane,
            parts = parts,
            reading = reading,
            openedBar = openedBar,
            openedSection = openedSection,
            keys = keys,
            notation = notation,
            grooves = grooves,
            session = session,
            edits = edits,
            removedFrom = removedFrom,
            onRemovedFrom = onRemovedFrom,
            onBarOpened = { openedBar = it },
            onSectionOpened = { openedSection = it },
            isBackingShown = isBackingShown,
            shownBlocks = shownBlocks,
        )
    }
    VisualSectionSheetHost(
        parts = parts,
        opened = openedPart,
        lane = lane,
        reading = reading,
        grooves = grooves,
        session = session,
        changeText = edits::changeText,
        onOpened = { openedPart = it },
        isBackingShown = isBackingShown,
        shownBlocks = shownBlocks,
    )
    LyricChordSheetHost(
        opened = openedChord,
        parts = parts.parts,
        grids = lane?.sections.orEmpty(),
        key = reading.key,
        keys = keys,
        notation = notation,
        changeText = edits::changeText,
        onOpened = { place -> openedChord = place.also { if (it == null) chordSheetTop = null } },
        onTopMoved = { chordSheetTop = it },
    )
    addingLineTo?.let { block ->
        AddLineSheetHost(parts = parts.parts, block = block, edits = edits, onDismiss = { addingLineTo = null })
    }
    val gridBacking = remember(reading) { visualGridBackingOf(reading, beat) }
    val pickedPlace = remember(openedChord) { pickedPlaceOf(openedChord) { chordSheetTop } }
    CompositionLocalProvider(LocalGridBacking provides gridBacking, LocalPickedChordPlace provides pickedPlace) {
        VisualSong(
            modifier = modifier,
            song = reading.song,
            parts = parts,
            lane = lane,
            songGroove = reading.style?.name,
            sectionDragScroll = sectionDragScroll,
            readLitBar = readLitBar,
            readLitPass = readLitPass,
            readLitSung = readLitSung,
            notation = notation,
            isBackingShown = isBackingShown,
            shownBlocks = shownBlocks,
            actions = VisualSongActions(
                onPartClicked = { block ->
                    openedPart = block
                    val lyric = (parts.parts.getOrNull(block) as? SongPart.Lyrics)?.lyric
                    // The groove part edits the groove of the section last opened.
                    session.edit(lyric?.sungOver?.groove?.takeUnless { it == reading.style?.name })
                },
                onPartDragged = edits::partDragged,
                onChordClicked = { openedChord = it },
                onChordMoved = edits::chordMoved,
                onWordsEdited = edits::wordsEdited,
                onLineJoined = edits::lineJoined,
                onLineAdded = { addingLineTo = it },
                onBarClicked = { openedBar = it },
                onBarAdded = edits::barAdded,
                onSectionClicked = { index ->
                    openedSection = index
                    session.edit(lane?.sections?.getOrNull(index)?.groove?.takeUnless { it == reading.style?.name })
                },
                onSuggestionTaken = { environment ->
                    println("Backing suggestion taken: ${parts.suggestions.firstOrNull { it.environment == environment }?.sections?.size} parts")
                    edits.changeText { current -> ChordProSungSuggestions.withSuggestionTaken(current, environment) }
                },
                onSectionAdded = { label -> edits.sectionAdded(label, hasGrid = lane != null) },
            ),
        )
    }
}

/** A grid's bar and section sheets, as the chord lane's, a section moving with the part holding it. */
@Composable
private fun GridSheetHosts(
    lane: ChordLane,
    parts: SongChartParts,
    reading: BackingDraftReading,
    openedBar: Int?,
    openedSection: Int?,
    keys: List<String>,
    notation: ChordNotation,
    grooves: BackingGrooves,
    session: BackingSession,
    edits: LaneEdits,
    removedFrom: ChordLane?,
    onRemovedFrom: (ChordLane?) -> Unit,
    onBarOpened: (Int?) -> Unit,
    onSectionOpened: (Int?) -> Unit,
    isBackingShown: Boolean,
    shownBlocks: List<Int>,
) {
    BarSheetHost(
        lane = lane,
        opened = openedBar,
        removedFrom = removedFrom,
        blocksOf = { parts.parts.map { it.songBlock } },
        key = reading.key,
        keys = keys,
        notation = notation,
        change = edits::change,
        onRemoved = { onRemovedFrom(lane) },
        onDismiss = {
            onBarOpened(null)
            onRemovedFrom(null)
        },
    )
    SectionSheetHost(
        lane = lane,
        reading = reading,
        openedSection = openedSection,
        grooves = grooves,
        session = session,
        change = edits::changeMerged,
        isSong = true,
        isBackingShown = isBackingShown,
        onMoved = { section, offset ->
            partOfSection(parts.parts, section)?.let { part ->
                blockOffsetOf(shownBlocks, part.block, offset)?.let { by ->
                    edits.changeText { current -> ChordProSongBlocks.withBlockMoved(current, part.block, by) }
                    // The sheet goes with the section it was opened on, to its new place among the lane's.
                    onSectionOpened(sectionAfterMove(parts.parts, section, by))
                }
            }
        },
        canMove = { section, offset -> partOfSection(parts.parts, section)?.let { blockOffsetOf(shownBlocks, it.block, offset) } != null },
        onDismiss = { onSectionOpened(null) },
    )
}

/** The chord sheet's place for the line drawing it, the place marked only for a chord being added. */
private fun pickedPlaceOf(place: LyricChordPlace?, readSheetTop: () -> Float?) =
    place?.let { PickedChordPlace(line = it.line, position = it.position.takeIf { _ -> it.bracket == null }, readSheetTop = readSheetTop) }

/** Add line under the part at [block], its words written as a line after its last ([lineAddedAfter]). */
@Composable
private fun AddLineSheetHost(parts: List<SongPart>, block: Int, edits: LaneEdits, onDismiss: () -> Unit) = AddLineSheet(
    onAdded = { words ->
        onDismiss()
        parts.getOrNull(block)?.let { part ->
            println("Visual line added")
            edits.changeText { current -> ChordProLyricChords.withLineAdded(current, lineAddedAfter(part.songBlock), words) }
        }
    },
    onDismiss = onDismiss,
)

private fun LaneEdits.partDragged(block: Int, offset: Int) {
    println("Visual section dragged")
    changeText { current -> ChordProSongBlocks.withBlockMoved(current, block, offset) }
}

private fun LaneEdits.chordMoved(line: Int, bracket: Int, position: Int) {
    println("Visual chord moved")
    changeText { current -> ChordProLyricChords.withChordMoved(current, line, bracket, position) }
}

private fun LaneEdits.wordsEdited(line: Int, start: Int, end: Int, words: String, merge: Any?) {
    if ('\n' in words) println("Visual line split")
    changeTextMerged(merge) { current -> ChordProLyricWords.withWordsEdited(current, line, start, end, words) }
}

private fun LaneEdits.lineJoined(line: Int) {
    println("Visual lines joined")
    changeText { current -> ChordProLyricWords.withLineJoined(current, line) }
}

private fun LaneEdits.sectionAdded(label: String?, hasGrid: Boolean) {
    println("Backing section added")
    if (hasGrid) {
        change { current -> withSectionAdded(current, label) }
    } else {
        // A song with no grid gets its first above its own first section, where Chart from chords writes one.
        changeText { current ->
            ChordProGridSections.withChartInserted(current, ChordProGridSections.chartLineOf(current), SongBackingText.startingChartOf(label))
        }
    }
}

private fun LaneEdits.barAdded(section: Int) {
    println("Backing bar added")
    change { current -> withBarAdded(current, section) }
}
