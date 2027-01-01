/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricMarks
import com.pandulapeter.campfire.presentation.ui.drawing.LocalAreDrawingsShown

/**
 * Whether the page of the song [fileName], showing [text], keeps every chord row
 * ([com.pandulapeter.campfire.presentation.ui.songView.LocalKeepsChordRows]): while it shows a stroke or is drawn on, so that
 * every stroke is drawn and shown in one layout. Those not in the file yet, or refused by it, are shown too.
 */
@Composable
internal fun keepsChordRows(fileName: String, text: String): Boolean {
    val isDrawnOn = remember(text) { ChordProLyricMarks.hasMarks(text) }
    val mode = LocalSongDrawingMode.current
    val drawing = mode?.drawingOf(fileName)
    return LocalAreDrawingsShown.current && if (drawing == null) isDrawnOn else drawing === mode.active || drawing.hasMarks
}
