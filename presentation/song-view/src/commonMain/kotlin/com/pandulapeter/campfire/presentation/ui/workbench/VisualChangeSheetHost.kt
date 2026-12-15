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
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockChanges
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.presentation.ui.visual.VisualChangeSheet

/**
 * The sheet of the change written on the line [line] ([VisualChangeSheet]), where one is open: read from the draft's
 * [text] as it is, so that each step of its control starts from the value written, every pick of one opening one
 * undo step ([changeWritten]), Remove taking it out ([changeRemoved]), a time signature taking a style it no longer fits
 * from the bars part it leads ([ChangeTimeOpening], [builtInOf] reading a built-in's id). A change no longer found there (taken out) is shown as it was
 * while the sheet slides away.
 */
@Composable
internal fun VisualChangeSheetHost(
    line: Int?,
    text: String,
    notation: ChordNotation,
    edits: LaneEdits,
    builtInOf: (id: String) -> BackingStyle?,
    onDismiss: () -> Unit,
) {
    val opened = line ?: return
    val found = remember(text, opened) { ChordProBlockChanges.changeAt(text, opened) }
    // The last change found, for the sheet to keep showing while it slides out after a Remove.
    val kept = remember(opened) { arrayOfNulls<SongBlockContent.Change>(1) }
    if (found != null) kept[0] = found
    val change = found ?: kept[0] ?: return
    val run = remember(opened) { Any() }
    val timeOpening = remember(opened) { ChangeTimeOpening(text) }
    val isTime = change.setting == SongBlockContent.Change.Setting.TIME
    VisualChangeSheet(
        change = change,
        notation = notation,
        onValue = { value ->
            found?.let { if (isTime) edits.changeTimeWritten(it, value, run, timeOpening, builtInOf) else edits.changeWritten(it, value, run) }
        },
        onRemove = { if (isTime) edits.changeTimeRemoved(change, builtInOf) else edits.changeRemoved(change) },
        onDismiss = onDismiss,
    )
}

private fun LaneEdits.changeTimeWritten(
    change: SongBlockContent.Change,
    value: String,
    run: Any,
    opening: ChangeTimeOpening,
    builtInOf: (id: String) -> BackingStyle?,
) {
    println("Visual time change set")
    changeTextMerged(run) { _ -> opening.written(change, value, builtInOf) }
}

private fun LaneEdits.changeTimeRemoved(change: SongBlockContent.Change, builtInOf: (id: String) -> BackingStyle?) {
    println("Visual time change removed")
    changeText { current -> ChangeTimeOpening(current).written(change, null, builtInOf) }
}
