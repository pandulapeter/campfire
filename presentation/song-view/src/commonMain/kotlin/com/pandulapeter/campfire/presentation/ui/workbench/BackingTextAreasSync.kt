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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftAreas
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.writeKeepingSelection

/**
 * Keeps the two fields of [editing] and the [draft] one text. While typing, the fields are the truth: the draft typed is
 * their [BackingDraftAreas.join], handed to [onTyped], so a line half typed in one field never moves into the other,
 * whatever it reads as meanwhile. Only a draft that moved without them (an undo, a redo, a pick, Start over: one their
 * join is not) is split into them again, each field written only where its text differs, the caret kept next to its
 * text. Each field's own history is emptied after every change, the draft's being the one.
 */
@Composable
internal fun SyncAreasWithDraft(editing: BackingTextEditing, draft: String, onTyped: (String) -> Unit) {
    val latestDraft = rememberUpdatedState(draft)
    val latestOnTyped = rememberUpdatedState(onTyped)
    // The fields as last written from the draft, which no typing of the player's made: a draft whose grooves a hand
    // scattered splits into fields whose join puts the grooves back at the top, which only typing is to write.
    val written = remember(editing) { arrayOf<Pair<String, String>?>(fieldsOf(editing)) }
    LaunchedEffect(editing, draft) {
        val (groove, chart) = fieldsOf(editing)
        if (BackingDraftAreas.join(groove, chart) == draft) return@LaunchedEffect
        val areas = BackingDraftAreas.split(draft)
        written[0] = areas.groove to areas.chart
        // Both in one snapshot, so that the fields are never seen half written, the one new and the other old, which
        // would read as typing.
        Snapshot.withMutableSnapshot {
            if (groove != areas.groove) editing.groove.textFieldState.writeKeepingSelection(areas.groove)
            if (chart != areas.chart) editing.chart.textFieldState.writeKeepingSelection(areas.chart)
        }
    }
    LaunchedEffect(editing) {
        snapshotFlow { fieldsOf(editing) }.collect { fields ->
            editing.groove.textFieldState.undoState.clearHistory()
            editing.chart.textFieldState.undoState.clearHistory()
            if (fields == written[0]) return@collect
            written[0] = null
            val typed = BackingDraftAreas.join(fields.first, fields.second)
            if (typed != latestDraft.value) latestOnTyped.value(typed)
        }
    }
}

private fun fieldsOf(editing: BackingTextEditing) = editing.groove.textFieldState.text.toString() to editing.chart.textFieldState.text.toString()
