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

import androidx.compose.runtime.Stable
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent

/**
 * What the actions under the Visual pane's line typed into ask of its host ([VisualLineActions.typed]): a chord added at
 * its caret ([onChordAdded], typing going on there once the chord's sheet closes), its part cut before it into a section
 * of its own ([onSectionSplit], answering the line's index in the text written, null where nothing was cut), a note after
 * it ([onNoteAdded], its sheet opened), a change after it ([onChangeAdded], its sheet opened), the line deleted ([onLineDeleted]), and the line moved up or down ([onLineMoved],
 * answering the index of its first written line where it moved, null where it could not), and a style or colour set on
 * its words from start to end ([onLineFormatted], answering where the line then stands, null where nothing was written).
 */
@Stable
internal class VisualTypedLineActions(
    val onChordAdded: (LyricChordPlace) -> Unit,
    val onSectionSplit: (place: PendingLine, environment: String, label: String?) -> Int?,
    val onNoteAdded: (after: PendingLine) -> Unit,
    val onChangeAdded: (after: PendingLine, setting: SongBlockContent.Change.Setting) -> Unit,
    val onLineDeleted: (place: PendingLine) -> Unit,
    val onLineMoved: (place: PendingLine, isUp: Boolean) -> Int?,
    val onLineFormatted: (line: Int, format: LineFormat, start: Int, end: Int) -> Int?,
)
