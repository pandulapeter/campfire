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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockItems
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.presentation.ui.players.LocalWritingFor
import com.pandulapeter.campfire.presentation.ui.visual.VisualNoteSheet
import com.pandulapeter.campfire.presentation.ui.visual.VisualPartPlayers

/**
 * The note's sheet ([VisualNoteSheet]) where one is [opened]: a comment's words written over it and its look changed at
 * once, or a new comment written in the look picked after its line for whom the editor writes for ([LocalWritingFor]), through [edits] as one undo step each,
 * Remove taking a written one out, and its moves handing over the comment it then is ([onMoved]). A written one's Who it’s for ([VisualPartPlayers], read from the draft's [text]) is
 * written at once, as a part's is.
 */
@Composable
internal fun VisualNoteSheetHost(
    opened: OpenedNote?,
    text: String,
    edits: LaneEdits,
    onMoved: (OpenedNote) -> Unit,
    onDismiss: () -> Unit,
) {
    val note = opened ?: return
    val writingFor = LocalWritingFor.current
    val written = (note as? OpenedNote.Written)?.comment
    val (canMoveUp, canMoveDown) = remember(text, written) { movesOf(text, written?.let { it.line..it.lastLine }) }
    VisualNoteSheet(
        words = (note as? OpenedNote.Written)?.comment?.text.orEmpty(),
        style = (note as? OpenedNote.Written)?.comment?.style ?: CommentStyle.PLAIN,
        onSaved = { words, style ->
            when (note) {
                is OpenedNote.Written -> edits.noteWritten(note.comment, words)
                is OpenedNote.New -> edits.noteAdded(note.after, words, style, writingFor?.selector)
                is OpenedNote.AfterPart -> edits.noteAddedAfterPart(note.after, words, style, writingFor?.selector)
            }
        },
        onStyled = (note as? OpenedNote.Written)?.let { written -> { style -> edits.noteStyled(written.comment, style) } },
        onRemove = (note as? OpenedNote.Written)?.let { written -> { edits.noteRemoved(written.comment) } },
        onMoved = (note as? OpenedNote.Written)?.let { written -> { isUp -> edits.noteMoved(written.comment, isUp)?.let { onMoved(OpenedNote.Written(it)) } } },
        canMoveUp = canMoveUp,
        canMoveDown = canMoveDown,
        players = (note as? OpenedNote.Written)?.let { written ->
            {
                val selector = remember(text, written.comment.line) { ChordProConditionals.selectorOnLine(text, written.comment.line) }
                VisualPartPlayers(written = selector, onPicked = { edits.notePlayersSet(written.comment, it) })
            }
        },
        onDismiss = onDismiss,
    )
}

/** Whether the item written on [lines] of [text] can be moved up, and down: neither for one not written yet. */
internal fun movesOf(text: String, lines: IntRange?) =
    (lines != null && ChordProBlockItems.canItemMove(text, lines, isUp = true)) to (lines != null && ChordProBlockItems.canItemMove(text, lines, isUp = false))
