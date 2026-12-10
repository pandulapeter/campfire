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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftAreas
import com.pandulapeter.campfire.presentation.ui.chordProField.TypingRequest
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.writeChanged

/**
 * The Text view's draft whole, as the song editor's Shortcuts rows read and write a song: an unshown [state] holding the
 * two fields joined ([BackingDraftAreas.join]) with the caret of the field that last held it, so that a header line, a
 * groove, or a groove's name is read from and written where the whole draft has it. Whatever the rows write into it is
 * split back into the fields, the caret going to the field that then holds it ([mirrorWholeDraft]); its [typingRequest]
 * focuses that field, read from the text just written, since the rows ask for it before the split has run.
 */
@Stable
internal class BackingWholeDraft(
    val state: TextFieldState,
    val typingRequest: TypingRequest,
)

/** The whole draft of the fields [groove] and [chart], [activeArea] naming the one that last held the caret. */
@Composable
internal fun rememberBackingWholeDraft(
    groove: BackingTextArea,
    chart: BackingTextArea,
    activeArea: MutableState<BackingDraftAreas.Area>,
): BackingWholeDraft {
    val state = remember(groove, chart) {
        TextFieldState(BackingDraftAreas.join(groove.textFieldState.text.toString(), chart.textFieldState.text.toString()))
    }
    val keyboardController = LocalSoftwareKeyboardController.current
    val typingRequest = remember(state, keyboardController) {
        TypingRequest(
            fieldFocusRequester = {
                val text = state.text.toString()
                areaHolding(BackingDraftAreas.split(text), state.selection.end) { activeArea.value }.let { if (it == BackingDraftAreas.Area.GROOVE) groove else chart }.fieldFocus
            },
            keyboardController = keyboardController,
        )
    }
    LaunchedEffect(state) { mirrorWholeDraft(state, groove, chart, activeArea) }
    return remember(state, typingRequest) { BackingWholeDraft(state = state, typingRequest = typingRequest) }
}

/** What the whole draft and the fields were seen holding at once. */
private data class SeenDrafts(
    val groove: String,
    val chart: String,
    val activeArea: BackingDraftAreas.Area,
    val activeSelection: TextRange,
    val whole: String,
    val wholeSelection: TextRange,
)

/**
 * Keeps [state] and the fields one draft. A write of the rows (the whole draft no longer as last mirrored) is decided
 * first, so that a focus change landing in the same frame never overwrites it: it is split into the fields, each written
 * only where it differs, the caret going to the field holding the selection's end (collapsed there where the selection
 * spans both). Else the fields or their caret moved (typing, a tap, an undo's split), and the whole draft is written from
 * them, its own history emptied, the draft's being the one.
 */
private suspend fun mirrorWholeDraft(
    state: TextFieldState,
    groove: BackingTextArea,
    chart: BackingTextArea,
    activeArea: MutableState<BackingDraftAreas.Area>,
) {
    fun fieldOf(area: BackingDraftAreas.Area) = if (area == BackingDraftAreas.Area.GROOVE) groove else chart
    var mirrored: Pair<String, TextRange>? = null
    snapshotFlow {
        SeenDrafts(
            groove = groove.textFieldState.text.toString(),
            chart = chart.textFieldState.text.toString(),
            activeArea = activeArea.value,
            activeSelection = fieldOf(activeArea.value).textFieldState.selection,
            whole = state.text.toString(),
            wholeSelection = state.selection,
        )
    }.collect { seen ->
        val whole = seen.whole to seen.wholeSelection
        if (mirrored != null && whole != mirrored) {
            val areas = BackingDraftAreas.split(seen.whole)
            val end = seen.wholeSelection.end
            val area = areaHolding(areas, end) { seen.activeArea }
            val mappedEnd = areas.rangeIn(area, end until end)?.first ?: 0
            val mappedStart = seen.wholeSelection.start.let { start -> areas.rangeIn(area, start until start)?.first } ?: mappedEnd
            Snapshot.withMutableSnapshot {
                listOf(groove to areas.groove, chart to areas.chart).forEach { (field, text) ->
                    val selection = if (field.area == area) TextRange(mappedStart, mappedEnd) else field.textFieldState.selection
                    if (field.textFieldState.text.toString() != text || field.area == area) field.textFieldState.writeChanged(text, selection)
                }
                activeArea.value = area
            }
            fieldOf(area).typingRequest.reveal()
            mirrored = whole
            return@collect
        }
        val joined = BackingDraftAreas.join(seen.groove, seen.chart)
        val areas = BackingDraftAreas.split(joined)
        val selection = TextRange(
            areas.offsetInDraft(seen.activeArea, seen.activeSelection.start),
            areas.offsetInDraft(seen.activeArea, seen.activeSelection.end),
        )
        if (seen.whole != joined || seen.wholeSelection != selection) {
            state.writeChanged(joined, selection)
            state.undoState.clearHistory()
        }
        mirrored = joined to selection
    }
}

/** The area of [areas] holding the draft's offset [offset], or [fallback]'s where neither does. */
private inline fun areaHolding(areas: BackingDraftAreas, offset: Int, fallback: () -> BackingDraftAreas.Area) =
    BackingDraftAreas.Area.entries.firstOrNull { areas.rangeIn(it, offset until offset) != null } ?: fallback()
