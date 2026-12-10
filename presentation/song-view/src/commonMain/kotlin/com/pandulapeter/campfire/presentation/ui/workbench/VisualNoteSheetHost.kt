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
import com.pandulapeter.campfire.presentation.ui.visual.VisualNoteSheet

/**
 * The note's sheet ([VisualNoteSheet]) where one is [opened]: a comment's words written over it, or a new comment
 * written after its line, through [edits] as one undo step each, Remove taking a written one out.
 */
@Composable
internal fun VisualNoteSheetHost(
    opened: OpenedNote?,
    edits: LaneEdits,
    onDismiss: () -> Unit,
) {
    val note = opened ?: return
    VisualNoteSheet(
        words = (note as? OpenedNote.Written)?.comment?.text.orEmpty(),
        onSaved = { words ->
            when (note) {
                is OpenedNote.Written -> edits.noteWritten(note.comment, words)
                is OpenedNote.New -> edits.noteAdded(note.after, words)
            }
        },
        onRemove = (note as? OpenedNote.Written)?.let { written -> { edits.noteRemoved(written.comment) } },
        onDismiss = onDismiss,
    )
}
