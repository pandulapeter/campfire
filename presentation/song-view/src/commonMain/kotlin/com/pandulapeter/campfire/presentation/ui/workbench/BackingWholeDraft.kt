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
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftAreas
import com.pandulapeter.campfire.presentation.ui.chordProField.SearchHighlights
import com.pandulapeter.campfire.presentation.ui.chordProField.TypingRequest
import com.pandulapeter.campfire.presentation.ui.chordProSearch.EditorSearch
import com.pandulapeter.campfire.presentation.ui.chordProSearch.rememberEditorSearch
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.writeChanged
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.writeKeepingSelection

/**
 * The Text view's draft whole, as the song editor's Shortcuts rows read and write a song: an unshown [state] holding the
 * two fields joined ([BackingDraftAreas.join]) with the caret of the field that last held it, so that a header line, a
 * style, or a style's name is read from and written where the whole draft has it. Whatever the rows write into it is
 * split back into the fields, the caret going to the field that then holds it ([mirrorWholeDraft]); its [typingRequest]
 * focuses that field, read from the text just written, since the rows ask for it before the split has run. Find and Find
 * and replace search it too ([search]), so that both fields are one draft to them: a match selected or replaced is a
 * change of [state], carried into the field holding it, and each field draws the matches it holds ([highlightsIn]).
 */
@Stable
internal class BackingWholeDraft(
    val state: TextFieldState,
    val typingRequest: TypingRequest,
    val search: EditorSearch,
    private val areas: State<BackingDraftAreas>,
) {

    /**
     * The search's matches that [area] holds, at their places in its field, the current one marked only where it is
     * there: -1 in the other field, which then neither marks nor scrolls to one.
     */
    fun highlightsIn(area: BackingDraftAreas.Area): SearchHighlights? {
        val all = search.highlights ?: return null
        val split = areas.value
        val kept = mutableListOf<Int>()
        var current = -1
        all.matchStarts.forEachIndexed { index, start ->
            val range = split.rangeIn(area, start until start + all.length) ?: return@forEachIndexed
            if (index == all.currentIndex) current = kept.size
            kept += range.first
        }
        return if (kept.isEmpty()) null else SearchHighlights(matchStarts = kept, length = all.length, currentIndex = current)
    }

    /** The field that holds the whole draft's selection now, where the caret goes back to as the search closes. */
    fun selectionArea() = areas.value.areaAt(state.selection.end)
}

/** The whole draft of the fields [style] and [chart], [activeArea] naming the one that last held the caret. */
@Composable
internal fun rememberBackingWholeDraft(
    style: BackingTextArea,
    chart: BackingTextArea,
    activeArea: MutableState<BackingDraftAreas.Area>,
): BackingWholeDraft {
    val state = remember(style, chart) {
        TextFieldState(BackingDraftAreas.join(style.textFieldState.text.toString(), chart.textFieldState.text.toString()))
    }
    val keyboardController = LocalSoftwareKeyboardController.current
    val typingRequest = remember(state, keyboardController) {
        TypingRequest(
            fieldFocusRequester = {
                val area = areasOf(state.text.toString(), style.textFieldState.text.toString(), chart.textFieldState.text.toString()).areaAt(state.selection.end)
                (if (area == BackingDraftAreas.Area.STYLE) style else chart).fieldFocus
            },
            keyboardController = keyboardController,
        )
    }
    val text = remember(state) { derivedStateOf { state.text.toString() } }
    val areas = remember(text, style, chart) { derivedStateOf { areasOf(text.value, style.text.value, chart.text.value) } }
    val search = rememberEditorSearch(textFieldState = state, text = text)
    LaunchedEffect(state) { mirrorWholeDraft(state, style, chart, activeArea) }
    return remember(state, typingRequest, search) { BackingWholeDraft(state = state, typingRequest = typingRequest, search = search, areas = areas) }
}

/** What the whole draft and the fields were seen holding at once. */
private data class SeenDrafts(
    val style: String,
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
internal suspend fun mirrorWholeDraft(
    state: TextFieldState,
    style: BackingTextArea,
    chart: BackingTextArea,
    activeArea: MutableState<BackingDraftAreas.Area>,
) {
    fun fieldOf(area: BackingDraftAreas.Area) = if (area == BackingDraftAreas.Area.STYLE) style else chart
    var mirrored: Pair<String, TextRange>? = null
    snapshotFlow {
        SeenDrafts(
            style = style.textFieldState.text.toString(),
            chart = chart.textFieldState.text.toString(),
            activeArea = activeArea.value,
            activeSelection = fieldOf(activeArea.value).textFieldState.selection,
            whole = state.text.toString(),
            wholeSelection = state.selection,
        )
    }.collect { seen ->
        val whole = seen.whole to seen.wholeSelection
        if (mirrored != null && whole != mirrored) {
            val areas = areasOf(seen.whole, seen.style, seen.chart)
            val end = seen.wholeSelection.end
            val area = areas.areaAt(end)
            val mappedEnd = checkNotNull(areas.offsetIn(area, end))
            val mappedStart = areas.offsetIn(area, seen.wholeSelection.start) ?: mappedEnd
            Snapshot.withMutableSnapshot {
                listOf(style to areas.style, chart to areas.chart).forEach { (field, text) ->
                    when {
                        field.area == area -> field.textFieldState.writeChanged(text, TextRange(mappedStart, mappedEnd))
                        field.textFieldState.text.toString() != text -> field.textFieldState.writeKeepingSelection(text)
                    }
                }
                activeArea.value = area
            }
            fieldOf(area).typingRequest.reveal()
            mirrored = whole
            return@collect
        }
        val areas = BackingDraftAreas.of(seen.style, seen.chart)
        val joined = areas.draft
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

/**
 * The areas of the draft [whole] beside fields holding [style] and [chart]: the fields' own while they join to it, so that a
 * line half typed in one stays there when a match is selected, and sorted anew once something else wrote it.
 */
private fun areasOf(whole: String, style: String, chart: String) =
    BackingDraftAreas.of(style, chart).takeIf { it.draft == whole } ?: BackingDraftAreas.split(whole)
