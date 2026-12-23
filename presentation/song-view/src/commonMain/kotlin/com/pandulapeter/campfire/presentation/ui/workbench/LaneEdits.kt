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
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricMarks
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf

/**
 * How the lane's edits reach the draft: each read against the draft's text as it is when the edit runs, its lane read
 * again from it, and on the Backing screen the styles no section plays any more dropped with it
 * (`BackingDraftText.withoutStylesLeft`), but for an edit of a line's words or chords ([changeLine]); a song's file
 * ([keepsStyles], the song editor's) keeps every style it holds, which only an explicit Remove takes out.
 * While a bar's sheet slides out after Remove ([isInert]), the lane's edits write nothing.
 */
internal class LaneEdits(
    private val readingOf: (text: String) -> BackingDraftReading,
    private val onDraftChanged: (merge: Any?, change: (String) -> String) -> Unit,
    private val isInert: () -> Boolean,
    private val keepsStyles: Boolean,
) {

    /** The draft with [edit] of its lane, merged into one undo step with the edit before it naming the same [merge]. */
    fun changeMerged(merge: Any?, edit: ChordLane.(String) -> String) {
        if (isInert()) return
        onDraftChanged(merge) { current ->
            val changed = chordLaneOf(readingOf(current), tabs = null)?.edit(current) ?: current
            if (changed == current || keepsStyles) changed else BackingDraftText.withoutStylesLeft(current, changed)
        }
    }

    /** The draft with [edit] of its lane, one undo step. */
    fun change(edit: ChordLane.(String) -> String) = changeMerged(null, edit)

    /** The draft with [edit] of its text, one undo step. */
    fun changeText(edit: (String) -> String) = changeTextMerged(null, edit)

    /** The draft with [edit] of its text, merged into one undo step with the edit before it naming the same [merge]. */
    fun changeTextMerged(merge: Any?, edit: (String) -> String) = onLinesChanged(merge) { current ->
        edit(current).let { if (it == current || keepsStyles) it else BackingDraftText.withoutStylesLeft(current, it) }
    }

    /** The draft with [edit] of its text, one undo step: an edit of a line's words or chords, which names no style. */
    fun changeLine(edit: (String) -> String) = changeLineMerged(null, edit)

    /**
     * The draft with [edit] of a line's words or chords, merged into one undo step with the edit before it naming the same
     * [merge]. Such an edit never takes a style's last section away, so the styles are not read again to find one to
     * drop: a keystroke would otherwise read the whole draft twice more.
     */
    fun changeLineMerged(merge: Any?, edit: (String) -> String) = onLinesChanged(merge, edit)

    /** The one way every edit of the text's lines goes, so that no stroke drawn over several of them loses count of them. */
    private fun onLinesChanged(merge: Any?, edit: (String) -> String) = onDraftChanged(merge) { current -> ChordProLyricMarks.withFallsFollowed(current, edit(current)) }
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
    keepsStyles: Boolean,
): LaneEdits {
    val currentReadingOf by rememberUpdatedState(readingOf)
    val currentOnDraftChanged by rememberUpdatedState(onDraftChanged)
    val currentIsInert by rememberUpdatedState(isInert)
    return remember(keepsStyles) {
        LaneEdits(
            readingOf = { currentReadingOf(it) },
            onDraftChanged = { merge, change -> currentOnDraftChanged(merge, change) },
            isInert = { currentIsInert() },
            keepsStyles = keepsStyles,
        )
    }
}
