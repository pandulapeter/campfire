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
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.presentation.ui.visual.VisualChangeSheet

/**
 * The sheet of the change written on the line [line] ([VisualChangeSheet]), where one is open: read from the draft's
 * [blocks] as they are, so that each step of its control starts from the value written, every pick of one opening one
 * undo step ([changeWritten]), Remove taking its lines out. A change no longer found there (taken out) is shown as it was
 * while the sheet slides away.
 */
@Composable
internal fun VisualChangeSheetHost(line: Int?, blocks: List<SongBlock>, notation: ChordNotation, edits: LaneEdits, onDismiss: () -> Unit) {
    val opened = line ?: return
    val found = remember(blocks, opened) { blocks.firstNotNullOfOrNull { block -> block.contents.firstOrNull { it is SongBlockContent.Change && it.line == opened } as? SongBlockContent.Change } }
    // The last change found, for the sheet to keep showing while it slides out after a Remove.
    val kept = remember(opened) { arrayOfNulls<SongBlockContent.Change>(1) }
    if (found != null) kept[0] = found
    val change = found ?: kept[0] ?: return
    val run = remember(opened) { Any() }
    VisualChangeSheet(
        change = change,
        notation = notation,
        onValue = { value -> found?.let { edits.changeWritten(it, value, run) } },
        onRemove = {
            println("Visual ${change.setting.name.lowercase()} change removed")
            edits.itemRemoved(change.line..change.lastLine)
        },
        onDismiss = onDismiss,
    )
}
