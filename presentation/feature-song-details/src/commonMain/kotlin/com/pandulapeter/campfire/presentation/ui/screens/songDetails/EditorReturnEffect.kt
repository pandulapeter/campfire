/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.presentation.ui.pictures.SongImageSize
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.RowSnapFlingBehavior
import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorReturn
import com.pandulapeter.campfire.presentation.ui.tabs.TabReading
import com.pandulapeter.campfire.presentation.ui.tabs.readerTextOf
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Shows the song [fileName] (the page being read, [current]) at the line its editor was left at after a Save
 * ([EditorReturn]), found in the text written as the reader of [tabs] reads it, as the page lays it out: as soon as the
 * page has laid out that text (never the one it showed before the Save, which may still be laid out for a while after
 * the editor closes, [pieceOfWrittenLine]), the place the backing follows a line to ([backingFollowTargetOf]: the page
 * holding it, or a third down the column), snapped rather than stepped to, and kept as the reader's own
 * ([RowSnapFlingBehavior.landOn]) through the layouts after it. Nothing moves where the line is on the screen already.
 */
@Composable
internal fun EditorReturnEffect(
    editorReturn: EditorReturn,
    current: CurrentSongPage,
    fileName: String?,
    tabs: TabReading?,
    showsChords: Boolean,
    isContinuous: Boolean,
    imageSizesOf: (text: String) -> Map<String, SongImageSize>,
) {
    val currentTabs by rememberUpdatedState(tabs)
    val currentImageSizesOf by rememberUpdatedState(imageSizesOf)
    LaunchedEffect(editorReturn, current, fileName, showsChords, isContinuous) {
        fileName ?: return@LaunchedEffect
        snapshotFlow { editorReturn.isWaitingFor(fileName) }.first { it }
        val (line, written) = editorReturn.take(fileName) ?: return@LaunchedEffect
        // Every line where the file has it, the sections for another instrument left out, as the page lays it out.
        val text = currentTabs?.readerTextOf(written) ?: written
        // Read afresh with every layout, as the page that lays out the text written may be another than the one the editor
        // was left onto.
        val (placed, piece) = withTimeoutOrNull(LAYOUT_TIMEOUT_MILLIS) {
            snapshotFlow {
                val scrollState = current.scrollState ?: return@snapshotFlow null
                val flingBehavior = current.stepper?.flingBehavior ?: return@snapshotFlow null
                flingBehavior.rows.takeIf { it.pieces.isNotEmpty() && !flingBehavior.isFollowingLayout }?.let { rows ->
                    pieceOfWrittenLine(text, rows, line, showsChords, currentImageSizesOf(text))?.let { PlacedRows(scrollState, flingBehavior, rows) to it }
                }
            }.filterNotNull().first()
        } ?: return@LaunchedEffect
        val (scrollState, flingBehavior, rows) = placed
        val target = backingFollowTargetOf(
            played = piece,
            scroll = scrollState.value,
            viewport = scrollState.viewportSize,
            maxValue = Int.MAX_VALUE,
            rows = rows,
            window = flingBehavior.readingWindow,
            isContinuous = isContinuous,
        )
        println("Song details: back from the editor on the line it was left at")
        if (target == null) return@LaunchedEffect
        // The extent may still be catching up with the layout just placed.
        withTimeoutOrNull(LAYOUT_TIMEOUT_MILLIS) { snapshotFlow { scrollState.maxValue }.first { it >= target } }
        flingBehavior.landOn(target.coerceAtMost(scrollState.maxValue))
    }
}

/** How long the page may take to lay out the text written, read again from the library after the Save, before the line is let go of. */
private const val LAYOUT_TIMEOUT_MILLIS = 10_000L

/** The page's scroll, its stepper's fling, and the rows it has laid out, read together. */
private data class PlacedRows(val scrollState: ScrollState, val flingBehavior: RowSnapFlingBehavior, val rows: SongRows)
