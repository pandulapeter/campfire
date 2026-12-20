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
 * its caret ([onChordAdded], typing going on there once the chord's sheet closes) or typed in brackets ([onChordTyped],
 * taking the place of the `letters` it was typed as, one undo step with the edit before it where both name
 * `merge`), its part cut before it into a section
 * of its own ([onSectionSplit], answering the line's index in the text written, null where nothing was cut), a note after
 * it ([onNoteAdded], its sheet opened), a change after it ([onChangeAdded], its sheet opened), the line deleted ([onLineDeleted]), and the line moved up or down ([onLineMoved],
 * answering the index of its first written line where it moved, null where it could not), and a style or colour set on
 * its words from start to end ([onLineFormatted], answering where the line then stands, null where nothing was written). Up and Down go on to the lyric line before or
 * after the line, across stanza gaps and parts ([lineAcross], null at the song's edge).
 */
@Stable
internal class VisualTypedLineActions(
    val onChordAdded: (LyricChordPlace) -> Unit,
    val onChordTyped: (line: Int, letters: TypedEdit, name: String, merge: Any?) -> Unit,
    val onSectionSplit: (place: LinePlace, environment: String, label: String?) -> Int?,
    val onNoteAdded: (after: LinePlace) -> Unit,
    val onChangeAdded: (after: LinePlace, setting: SongBlockContent.Change.Setting) -> Unit,
    val onLineDeleted: (place: LinePlace) -> Unit,
    val onLineMoved: (place: LinePlace, isUp: Boolean) -> Int?,
    val onLineFormatted: (line: Int, format: LineFormat, start: Int, end: Int) -> Int?,
    val lineAcross: (line: Int, isUp: Boolean) -> Int?,
)
