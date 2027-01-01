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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.chart.PartJumps
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.players.LocalWritingFor
import com.pandulapeter.campfire.presentation.ui.visual.VisualAddActions
import com.pandulapeter.campfire.presentation.ui.visual.VisualLineEditing
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * What the Visual pane's Add writes among the song's [parts], built once for the [edits] and the [sheets]: what is added is
 * selected at once (a tab or a tune typed as written, a note's and a change's sheet opened), and a part added flashes as
 * the page first shows it ([PartJumps.flash]). A note, a picture, and a change are no parts of their own, so nothing
 * flashes for them: the tint would stand behind the whole part holding them.
 */
@Composable
internal fun rememberVisualAddActions(
    parts: SongChartParts,
    reading: BackingDraftReading,
    edits: LaneEdits,
    sheets: OpenedLyricSheets,
    editing: VisualLineEditing,
    jumps: PartJumps,
): VisualAddActions {
    val currentParts by rememberUpdatedState(parts)
    val currentReading by rememberUpdatedState(reading)
    val scope = rememberCoroutineScope()
    val writingFor = LocalWritingFor.current
    return remember(edits, sheets, editing, jumps, scope, writingFor) {
        val flashAdded: (Int) -> Unit = { block ->
            val partsBefore = currentParts
            scope.launch {
                // Until the page has read the edit and laid it out, the place added at is still the part's that stood there.
                snapshotFlow { currentParts }.first { it !== partsBefore }
                withFrameNanos { }
                jumps.flash(jumpTargetOf(currentParts, block), isPageStill = editing.isTyping)
            }
        }
        VisualAddActions(
            onAdded = { after, addition ->
                edits.partAdded(after, addition, selector = writingFor?.selector) { sheets.note = OpenedNote.AfterPart(it) }?.let { (block, typedLines) ->
                    typedLines?.let { editing.startSource(it.first, it.count()) }
                    flashAdded(block)
                }
            },
            onChangeAddedBefore = { block, setting -> edits.changeAddedBefore(block, setting, currentReading)?.let { sheets.change = it } },
            onSectionAdded = { after, environment, label ->
                edits.sectionInserted(after, environment, label, writingFor?.selector, "Visual section added")?.also(flashAdded)
            },
            onChorusRepeated = { after -> edits.chorusRepeated(after)?.let(flashAdded) },
        )
    }
}
