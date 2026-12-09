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

import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf

/**
 * How the lane's edits reach the draft: each read against the draft's text as it is when the edit runs, its lane read
 * again from it, and the grooves no section plays any more dropped with it (`BackingDraftText.withoutGroovesLeft`).
 * While a bar's sheet slides out after Remove ([isInert]), the lane's edits write nothing.
 */
internal class LaneEdits(
    private val readingOf: (text: String) -> BackingDraftReading,
    private val onDraftChanged: (merge: Any?, change: (String) -> String) -> Unit,
    private val isInert: () -> Boolean,
) {

    /** The draft with [edit] of its lane, merged into one undo step with the edit before it naming the same [merge]. */
    fun changeMerged(merge: Any?, edit: ChordLane.(String) -> String) {
        if (isInert()) return
        onDraftChanged(merge) { current ->
            val changed = chordLaneOf(readingOf(current))?.edit(current) ?: current
            if (changed == current) current else BackingDraftText.withoutGroovesLeft(current, changed)
        }
    }

    /** The draft with [edit] of its lane, one undo step. */
    fun change(edit: ChordLane.(String) -> String) = changeMerged(null, edit)

    /** The draft with [edit] of its text, one undo step. */
    fun changeText(edit: (String) -> String) = changeTextMerged(null, edit)

    /** The draft with [edit] of its text, merged into one undo step with the edit before it naming the same [merge]. */
    fun changeTextMerged(merge: Any?, edit: (String) -> String) = onDraftChanged(merge) { current ->
        edit(current).let { if (it == current) current else BackingDraftText.withoutGroovesLeft(current, it) }
    }
}
