/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.visual_add_chord
import com.pandulapeter.campfire.presentation.ui.chart.ChordPicker
import com.pandulapeter.campfire.presentation.ui.chart.SheetRemoveButton
import com.pandulapeter.campfire.presentation.ui.chart.chordLabelOf
import com.pandulapeter.campfire.presentation.ui.chart.laneChordNameOf
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.LocalIsSheetClosing
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.keptWhileClosing
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor

/**
 * What a chord, an annotation, or a chord row's mark of a lyric line opens on the Visual pane, or a place between its
 * letters (Add chord): the chord picked as a bar's is ([ChordPicker]: the song's likely chords there first, each written
 * and done with, then the roots, qualities, and bass, and a chord typed by name, or words behind its Words chip), with
 * Remove in the header for one written, which the buttons over the picker move by a letter, as dragging it along its line
 * does ([ChordMoves]). On a chord row ([canHoldMarks]) its marks are offered under the picker
 * ([RowMarkChips]); a mark opens on those alone. Nothing to save: a pick is written at once, an added chord then being
 * the one the sheet picks for, while a mark or words added are done with. Where the sheet's top is ([onTopMoved]) is for
 * the pane to keep the line above it.
 *
 * @param chord What its bracket holds (a chord in the standard notation, an annotation's `*` and words) or the mark's
 *   text ([isMark]), null for one being added.
 * @param moves What moves the chord by a letter, null for one being added and for a chord row's.
 * @param onChosen A suggestion or a typed chord, the sheet closing after it.
 * @param onWords Words typed for an annotation, the sheet closing after them.
 * @param onMark A mark picked: added, the sheet closing after it, or the one the sheet is open on renamed.
 */
@Composable
internal fun LyricChordSheet(
    chord: String?,
    isMark: Boolean,
    canHoldMarks: Boolean,
    suggestions: List<String>,
    keys: List<String>,
    notation: ChordNotation,
    moves: ChordMoves?,
    onPicked: (String) -> Unit,
    onChosen: (name: String, isTyped: Boolean) -> Unit,
    onWords: (String) -> Unit,
    onMark: (String) -> Unit,
    onRemove: () -> Unit,
    onTopMoved: (Float) -> Unit,
    onDismiss: () -> Unit,
) = CampfireBottomSheet(
    title = when {
        chord == null -> stringResource(Res.string.visual_add_chord)
        isMark -> chord
        chord.startsWith(ANNOTATION_MARK) -> chord.drop(1)
        else -> chordLabelOf(chord, notation)
    },
    actions = if (chord != null) {
        { close ->
            SheetRemoveButton(onRemove = onRemove, close = close)
        }
    } else {
        null
    },
    onTopMoved = onTopMoved,
    onDismiss = onDismiss,
) { contentPadding ->
    CountAsOverlay()
    val sheet = this
    val moves = keptWhileClosing(moves)
    val canHoldMarks = keptWhileClosing(canHoldMarks)
    val isClosing = LocalIsSheetClosing.current
    // Every press of the content that writes: a sheet sliding out still hears them, and what it was open on may be gone.
    val whileOpen = { write: () -> Unit -> if (!isClosing()) write() }
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .fadingTopEdge(scrollState, sheetContainerColor())
            .bounceVerticalScroll(scrollState)
            .padding(contentPadding)
            .padding(bottom = 16.dp),
    ) {
        if (moves != null && chord != null) {
            ChordMoveButtons(name = if (chord.startsWith(ANNOTATION_MARK)) chord.drop(1) else laneChordNameOf(chord, notation), moves = moves, onMove = whileOpen)
        }
        if (!isMark) {
            val words = chord?.takeIf { it.startsWith(ANNOTATION_MARK) }?.drop(1)
            ChordPicker(
                chord = chord.takeIf { words == null },
                suggestions = suggestions,
                keys = keys,
                notation = notation,
                canHold = false,
                isHeld = false,
                onPicked = { picked -> whileOpen { picked?.let(onPicked) } },
                onChosen = { name, isTyped ->
                    whileOpen {
                        onChosen(name, isTyped)
                        sheet.close()
                    }
                },
                words = words,
                onWords = { typed ->
                    whileOpen {
                        onWords(typed)
                        sheet.close()
                    }
                },
            )
        }
        if (canHoldMarks) {
            RowMarkChips(
                mark = chord.takeIf { isMark },
                onPicked = { mark ->
                    whileOpen {
                        onMark(mark)
                        if (!isMark) sheet.close()
                    }
                },
            )
        }
    }
}
