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
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.language.textDirection
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.visual.VisualLineEditing
import com.pandulapeter.campfire.presentation.ui.visual.lyricsAt

/**
 * The sheets of what is no grid: a part's ([VisualSectionSheetHost]), a chord's ([LyricChordSheetHost], open over a line of the [page]), a note's
 * ([VisualNoteSheetHost]), a change's ([VisualChangeSheetHost]), and a picture's ([VisualPictureSheetHost]).
 */
@Composable
internal fun LyricSheetHosts(
    parts: SongChartParts,
    reading: BackingDraftReading,
    lane: ChordLane?,
    keys: List<String>,
    notation: ChordNotation,
    edits: LaneEdits,
    sheets: OpenedLyricSheets,
    editing: VisualLineEditing,
    isBackingShown: Boolean,
    shownBlocks: List<Int>,
    builtInOf: (id: String) -> BackingStyle?,
    page: SectionDragScroll,
) {
    VisualSectionSheetHost(
        parts = parts,
        opened = sheets.part,
        lane = lane,
        reading = reading,
        edits = edits,
        onOpened = { sheets.part = it },
        editing = editing,
        onNoteAdded = { sheets.note = OpenedNote.AfterPart(it) },
        isBackingShown = isBackingShown,
        shownBlocks = shownBlocks,
    )
    LyricChordSheetHost(
        opened = sheets.chord,
        parts = parts.parts,
        grids = lane?.sections.orEmpty(),
        key = reading.key,
        keys = keys,
        notation = notation,
        changeText = edits::changeLine,
        changeTextMerged = edits::changeLineMerged,
        onLineAdded = { place, line -> edits.linesAdded(place, listOf(line), merge = null) },
        onOpened = { place ->
            if (place != null) {
                sheets.chordOpened(place)
            } else {
                sheets.chordClosed()?.let { typedAt ->
                    if (typedAt.pending != null) editing.startPending(typedAt.pending) else if (lyricsAt(parts.parts, typedAt.line) != null) editing.start(typedAt.line, typedAt.position)
                }
            }
        },
        onRemoved = sheets::chordRemoved,
        onTopMoved = { sheets.chordSheetTop = it },
        page = page,
        isLineRightToLeft = reading.song.textDirection == WritingDirection.RIGHT_TO_LEFT,
    )
    ScrollBackAfterChordSheet(sheets = sheets, sectionDragScroll = page)
    VisualNoteSheetHost(opened = sheets.note, text = reading.text, edits = edits, onMoved = { sheets.note = it }, onDismiss = { sheets.note = null })
    VisualPictureSheetHost(line = sheets.picture, text = reading.text, edits = edits, onMoved = { sheets.picture = it }, onDismiss = { sheets.picture = null })
    VisualChangeSheetHost(
        line = sheets.change,
        text = reading.text,
        notation = notation,
        edits = edits,
        builtInOf = builtInOf,
        onDismiss = { sheets.change = null },
    )
}
