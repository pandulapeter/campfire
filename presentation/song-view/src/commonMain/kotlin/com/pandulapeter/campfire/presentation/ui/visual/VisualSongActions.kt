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
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricEdit
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.presentation.ui.chart.OfferedBars

/**
 * What the Visual pane's song asks of its host ([VisualSong]): a part's sheet opened ([onPartClicked], by its block) or
 * the part dragged ([onPartDragged]); an item's sheet opened ([onItemClicked]: a note's on a comment, a change's on a
 * change, a picture's on a picture); its lines' edits ([lines]); what is added between and after the parts ([adding]);
 * and the grids' own, as the chord lane asks them; a lyric section that plays
 * nothing given backing ([onBackingAdded]: its block, its section, the label a grid made for it takes, and the environment
 * of bars the song holds that its chords match or come close to that it is played over instead, null for new bars), and
 * which those are ([barsOfferedTo] a section, [offeredBarsOf], worked out only when asked).
 */
@Stable
internal class VisualSongActions(
    val onPartClicked: (block: Int) -> Unit,
    val onPartDragged: (block: Int, offset: Int) -> Unit,
    val onItemClicked: (SongBlockContent) -> Unit,
    val lines: VisualLineActions,
    val onBarClicked: (Int) -> Unit,
    val onBarAdded: (section: Int) -> Unit,
    val onSectionClicked: (Int) -> Unit,
    val onSuggestionTaken: (environment: Int) -> Unit,
    val onBackingAdded: (block: Int, section: Int, label: String, bars: Int?) -> Unit,
    val adding: VisualAddActions,
    val barsOfferedTo: (section: Int) -> List<OfferedBars>,
)

/**
 * What the Visual pane's lines ask of its host: a lyric line's chord opened, or a place to add one ([onChordClicked]); a
 * chord or a chord row's mark dragged along its line ([onChordMoved], [onMarkMoved]) or removed by a screen reader's
 * action ([onChordRemoved]); a line's words typed into ([onWordsEdited], a line break splitting it, one undo step with the edit before it where both name `merge`, answering the index of the last line it is then written on) or the line
 * joined to the one above it ([onLineJoined], answering the index of the line joined); a pending line's first words and chords written, each line as ChordPro ([onLinesAdded], answering the index
 * of the last line written, null where none was); a line emptied by typing taken out ([onLineRemoved], answering
 * where it stood, null where its part is not kept); the line typed into's own actions ([typed]); lines pasted at a place in a part
 * ([onLyricsPasted]); and an item typed as written edited, moved, or removed ([items]).
 */
@Stable
internal class VisualLineActions(
    val onChordClicked: (LyricChordPlace) -> Unit,
    val onChordMoved: (line: Int, bracket: Int, position: Int) -> Unit,
    val onMarkMoved: (line: Int, mark: Int, position: Int) -> Unit,
    val onChordRemoved: (line: Int, bracket: Int) -> Unit,
    val onWordsEdited: (line: Int, edit: ChordProLyricEdit, merge: Any?) -> Int?,
    val onLineJoined: (line: Int) -> Int?,
    val onLinesAdded: (place: PendingLine, lines: List<String>, merge: Any?) -> Int?,
    val onLineRemoved: (place: LinePlace, merge: Any?) -> PendingLine?,
    val typed: VisualTypedLineActions,
    val onLyricsPasted: (place: PendingLine, text: String) -> Unit,
    val items: VisualItemActions,
)
