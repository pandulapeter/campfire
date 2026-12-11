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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorReturn
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Shows the song [fileName] (the page being read, [current]) at the line its editor was left at after a Save
 * ([EditorReturn]): as soon as the page has laid out the text just written ([text]), the place the backing follows a
 * line to ([backingFollowTargetOf]: the page holding it, or a third down the column), snapped rather than stepped to,
 * and kept as the reader's own ([RowSnapFlingBehavior.landOn]) through the layouts after it. Nothing moves where the
 * line is on the screen already.
 */
@Composable
internal fun EditorReturnEffect(
    editorReturn: EditorReturn,
    current: CurrentSongPage,
    fileName: String?,
    text: String?,
    showsChords: Boolean,
    isContinuous: Boolean,
) {
    val currentText by rememberUpdatedState(text)
    LaunchedEffect(editorReturn, current, fileName, showsChords, isContinuous) {
        fileName ?: return@LaunchedEffect
        snapshotFlow { editorReturn.isWaitingFor(fileName) }.first { it }
        val line = editorReturn.take(fileName) ?: return@LaunchedEffect
        val scrollState = snapshotFlow { current.scrollState }.filterNotNull().first()
        val flingBehavior = snapshotFlow { current.stepper?.flingBehavior }.filterNotNull().first()
        val rows = withTimeoutOrNull(LAYOUT_TIMEOUT_MILLIS) {
            snapshotFlow { flingBehavior.rows.takeIf { it.pieces.isNotEmpty() && !flingBehavior.isFollowingLayout } }.filterNotNull().first()
        } ?: return@LaunchedEffect
        val piece = pieceOfWrittenLine(currentText ?: return@LaunchedEffect, rows, line, showsChords) ?: return@LaunchedEffect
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

private const val LAYOUT_TIMEOUT_MILLIS = 2_000L
