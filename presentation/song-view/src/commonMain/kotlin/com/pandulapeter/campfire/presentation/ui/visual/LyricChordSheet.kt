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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.visual_add_chord
import com.pandulapeter.campfire.presentation.ui.chart.ChordPicker
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import com.pandulapeter.campfire.presentation.ui.chart.SheetRemoveButton
import com.pandulapeter.campfire.presentation.ui.chart.chordLabelOf
import com.pandulapeter.campfire.presentation.ui.chart.laneChordNameOf
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.whileSheetIsOpen
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.keptWhileClosing
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import kotlin.math.roundToInt

/**
 * What a chord, an annotation, or a chord row's mark of a lyric line opens on the Visual pane, or a place between its
 * letters (Add chord): the chord picked as a bar's is ([ChordPicker]: the song's likely chords there first, each written
 * and done with, then the roots, qualities, and bass, and a chord typed by name, or words behind its Words chip), with
 * Remove in the header for one written, which the buttons over the picker move by a letter, as dragging it along its line
 * does ([ChordMoves]). On a chord row ([canHoldMarks]) its marks are offered under the picker
 * ([RowMarkChips]); a mark opens on those alone. Nothing to save: a pick is written at once, an added chord then being
 * the one the sheet picks for, while a mark or words added are done with. Where the sheet's top is ([onTopMoved]) is for
 * the pane to keep the line above it, for which the sheet leaves room on the [page], scrolling what does not fit ([lineRoomKeptAbove]).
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
    page: SectionDragScroll,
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
    val whileOpen = whileSheetIsOpen()
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .lineRoomKeptAbove(page)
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

/**
 * Keeps the sheet's content low enough for a lyric line and its chords to stand above the sheet on the [page], whose first
 * line is under the editor's bar and the song's pinned values, but no lower than leaves enough to pick from. Where no line
 * fits above even that, as over a keyboard or in a short window, the sheet keeps all of its height.
 */
@Composable
private fun Modifier.lineRoomKeptAbove(page: SectionDragScroll): Modifier {
    val density = LocalDensity.current
    // The height the sheet can take at most ends under the system's bars already, which the page's top is measured from above.
    val inset = WindowInsets.safeDrawing.getTop(density)
    return layout { measurable, constraints ->
        val underPageTop = constraints.maxHeight - (page.viewport.top - inset).coerceAtLeast(0f)
        val height = if (underPageTop - LEAST_HEIGHT.toPx() < LINE_HEIGHT.toPx() * fontScale) {
            constraints.maxHeight
        } else {
            maxOf(underPageTop - LINE_ROOM.toPx() * fontScale, LEAST_HEIGHT.toPx()).roundToInt()
        }
        val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = constraints.constrainHeight(height)))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}

/** What a line of lyrics takes with its chords over it and the margins around the two, at the usual text size. */
private val LINE_ROOM = 88.dp

/** What the line and its chords alone take of it, which they are given the page's top for where there is no room for the margins. */
private val LINE_HEIGHT = 48.dp

/** The least the content is squeezed to: the moves, the suggestions, and the start of the roots. */
private val LEAST_HEIGHT = 200.dp
