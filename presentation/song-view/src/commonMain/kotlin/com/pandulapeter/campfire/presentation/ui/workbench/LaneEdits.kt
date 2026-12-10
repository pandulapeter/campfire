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
import androidx.compose.runtime.rememberUpdatedState
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf

/**
 * How the lane's edits reach the draft: each read against the draft's text as it is when the edit runs, its lane read
 * again from it, and the grooves no section plays any more dropped with it (`BackingDraftText.withoutGroovesLeft`), but
 * for an edit of a line's words or chords ([changeLine]).
 * While a bar's sheet slides out after Remove ([isInert]), the lane's edits write nothing. The text the last edit wrote is
 * kept in [written], so a draft changed from outside the pane (a sync followed, an undo of the field) is told apart
 * ([isOwn]).
 */
internal class LaneEdits(
    private val readingOf: (text: String) -> BackingDraftReading,
    private val onDraftChanged: (merge: Any?, change: (String) -> String) -> Unit,
    private val isInert: () -> Boolean,
    private val written: WrittenText,
) {

    /** Whether [text] is the one the pane's last edit wrote. */
    fun isOwn(text: String) = text == written.text

    /** The draft with [edit] of its lane, merged into one undo step with the edit before it naming the same [merge]. */
    fun changeMerged(merge: Any?, edit: ChordLane.(String) -> String) {
        if (isInert()) return
        onDraftChanged(merge) { current ->
            val changed = chordLaneOf(readingOf(current))?.edit(current) ?: current
            (if (changed == current) current else BackingDraftText.withoutGroovesLeft(current, changed)).also { written.text = it }
        }
    }

    /** The draft with [edit] of its lane, one undo step. */
    fun change(edit: ChordLane.(String) -> String) = changeMerged(null, edit)

    /** The draft with [edit] of its text, one undo step. */
    fun changeText(edit: (String) -> String) = changeTextMerged(null, edit)

    /** The draft with [edit] of its text, merged into one undo step with the edit before it naming the same [merge]. */
    fun changeTextMerged(merge: Any?, edit: (String) -> String) = onDraftChanged(merge) { current ->
        edit(current).let { if (it == current) current else BackingDraftText.withoutGroovesLeft(current, it) }.also { written.text = it }
    }

    /** The draft with [edit] of its text, one undo step: an edit of a line's words or chords, which names no groove. */
    fun changeLine(edit: (String) -> String) = changeLineMerged(null, edit)

    /**
     * The draft with [edit] of a line's words or chords, merged into one undo step with the edit before it naming the same
     * [merge]. Such an edit never takes a groove's last section away, so the grooves are not read again to find one to
     * drop: a keystroke would otherwise read the whole draft twice more.
     */
    fun changeLineMerged(merge: Any?, edit: (String) -> String) = onDraftChanged(merge) { current -> edit(current).also { written.text = it } }
}

/**
 * The [LaneEdits] of a host, kept across its compositions so that what is built of it (the Visual pane's callbacks) is
 * too, each edit going through the latest [readingOf] and [onDraftChanged]. [isInert] is read as an edit runs.
 */
@Composable
internal fun rememberLaneEdits(
    readingOf: (text: String) -> BackingDraftReading,
    onDraftChanged: (merge: Any?, change: (String) -> String) -> Unit,
    isInert: () -> Boolean,
): LaneEdits {
    val currentReadingOf by rememberUpdatedState(readingOf)
    val currentOnDraftChanged by rememberUpdatedState(onDraftChanged)
    val currentIsInert by rememberUpdatedState(isInert)
    return remember {
        LaneEdits(
            readingOf = { currentReadingOf(it) },
            onDraftChanged = { merge, change -> currentOnDraftChanged(merge, change) },
            isInert = { currentIsInert() },
            written = WrittenText(),
        )
    }
}

/** The text a [LaneEdits] last wrote; never state, as nothing draws it. */
internal class WrittenText {
    var text: String? = null
}
