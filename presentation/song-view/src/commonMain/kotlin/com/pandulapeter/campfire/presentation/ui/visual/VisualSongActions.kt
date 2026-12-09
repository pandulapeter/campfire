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

/**
 * What the Visual pane's song asks of its host ([VisualSong]): a part's sheet opened ([onPartClicked], by its block) or
 * the part dragged ([onPartDragged]); a lyric line's chord opened, or a place to add one ([onChordClicked]); a chord
 * dragged along its line ([onChordMoved]); a line's words typed into ([onWordsEdited], the words from `start` until `end`
 * replaced, a line break splitting it, one undo step with the edit before it where both name `merge`) or the line joined
 * to the one above it ([onLineJoined]); Add line under a part ([onLineAdded]); and the grids' own, as the chord lane asks
 * them.
 */
@Stable
class VisualSongActions(
    val onPartClicked: (block: Int) -> Unit,
    val onPartDragged: (block: Int, offset: Int) -> Unit,
    val onChordClicked: (LyricChordPlace) -> Unit,
    val onChordMoved: (line: Int, bracket: Int, position: Int) -> Unit,
    val onWordsEdited: (line: Int, start: Int, end: Int, words: String, merge: Any?) -> Unit,
    val onLineJoined: (line: Int) -> Unit,
    val onLineAdded: (block: Int) -> Unit,
    val onBarClicked: (Int) -> Unit,
    val onBarAdded: (section: Int) -> Unit,
    val onSectionClicked: (Int) -> Unit,
    val onSuggestionTaken: (environment: Int) -> Unit,
    val onSectionAdded: (label: String?) -> Unit,
)
