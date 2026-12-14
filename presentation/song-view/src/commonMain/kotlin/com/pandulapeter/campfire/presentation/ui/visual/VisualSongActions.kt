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
 * What the Visual pane's song asks of its host ([VisualSong]): a part's sheet opened ([onPartClicked], by its block) or
 * the part dragged ([onPartDragged]); a note's sheet opened on a comment ([onNoteClicked]); its lines' edits ([lines]); a lyric section added after a block ([onSectionAdded], null
 * for before the first, answering where the section added stands among the blocks) or a `{chorus}` ([onChorusRepeated]);
 * what Add and Add bars put after a block ([onAdded], [PartAddition]), and the grids' own, as the chord lane asks them; a lyric section that plays
 * nothing given backing ([onBackingAdded]: its block, its section, the label a grid made for it takes, and the environment
 * of bars the song holds that its chords match or come close to that it is played over instead, null for new bars).
 */
@Stable
internal class VisualSongActions(
    val onPartClicked: (block: Int) -> Unit,
    val onPartDragged: (block: Int, offset: Int) -> Unit,
    val onNoteClicked: (SongBlockContent.Comment) -> Unit,
    val lines: VisualLineActions,
    val onBarClicked: (Int) -> Unit,
    val onBarAdded: (section: Int) -> Unit,
    val onSectionClicked: (Int) -> Unit,
    val onSuggestionTaken: (environment: Int) -> Unit,
    val onBackingAdded: (block: Int, section: Int, label: String, bars: Int?) -> Unit,
    val onAdded: (after: Int?, addition: PartAddition) -> Unit,
    val onSectionAdded: (after: Int?, environment: String, label: String?) -> Int?,
    val onChorusRepeated: (after: Int) -> Unit,
)

/**
 * What the Visual pane's lines ask of its host: a lyric line's chord opened, or a place to add one ([onChordClicked]); a
 * chord or a chord row's mark dragged along its line ([onChordMoved], [onMarkMoved]) or removed by a screen reader's
 * action ([onChordRemoved]); a line's words typed into ([onWordsEdited], the words from `start` until
 * `end` replaced, a line break splitting it, one undo step with the edit before it where both name `merge`) or the line
 * joined to the one above it ([onLineJoined]); a pending line's first words written ([onLinesAdded], answering the index
 * of the last line written, null where none was); a line emptied by typing taken out ([onLineRemoved], answering
 * whether its part is kept); the line typed into's own actions ([typed]); lines pasted at a place among a part's lines
 * ([onLyricsPasted]); and an item typed as written ([onSourceEdited]: its first line, its lines as typed over, and the
 * stretch that changed, a run of typing one undo step).
 */
@Stable
internal class VisualLineActions(
    val onChordClicked: (LyricChordPlace) -> Unit,
    val onChordMoved: (line: Int, bracket: Int, position: Int) -> Unit,
    val onMarkMoved: (line: Int, mark: Int, position: Int) -> Unit,
    val onChordRemoved: (line: Int, bracket: Int) -> Unit,
    val onWordsEdited: (line: Int, start: Int, end: Int, words: String, merge: Any?) -> Unit,
    val onLineJoined: (line: Int) -> Unit,
    val onLinesAdded: (place: PendingLine, lines: List<String>, merge: Any?) -> Int?,
    val onLineRemoved: (place: PendingLine, merge: Any?) -> Boolean,
    val typed: VisualTypedLineActions,
    val onLyricsPasted: (place: PendingLine, text: String) -> Unit,
    val onSourceEdited: (line: Int, previous: String, edit: TypedEdit, run: TypingRun) -> Unit,
)
