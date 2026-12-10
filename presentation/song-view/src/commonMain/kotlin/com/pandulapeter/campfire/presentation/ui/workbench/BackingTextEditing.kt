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
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftAreas
import com.pandulapeter.campfire.presentation.ui.chordProField.EditorKeyboard
import com.pandulapeter.campfire.presentation.ui.chordProField.rememberEditorKeyboard
import com.pandulapeter.campfire.presentation.ui.chordProSearch.EditorSearchMode

/**
 * The Text side's editing, the song editor's own parts over the draft's two fields ([groove], [chart], the draft's
 * `BackingDraftAreas`): their searches, the Shortcuts rows and whether they are folded away, the [whole] draft the rows
 * act on (each write landing in the field it belongs to), and which field is the [active] one, the one that last held the
 * caret (the chart's at first: the song's header and its sections, what the rows' first buttons write), which the search
 * and the formatting keys act on. Held by the workbench rather than by [BackingTextPane], since the screen's menu, which stands in the
 * pinned row above the pane, opens the search and folds the rows; the menu is handed it only while Text is shown.
 */
@Stable
class BackingTextEditing internal constructor(
    internal val groove: BackingTextArea,
    internal val chart: BackingTextArea,
    internal val whole: BackingWholeDraft,
    activeArea: MutableState<BackingDraftAreas.Area>,
    areShortcutsShown: MutableState<Boolean>,
) {

    /** The area that last held the caret. */
    internal var activeArea by activeArea

    internal val active get() = areaOf(activeArea)

    /** Whether the Shortcuts rows stand over the fields. */
    var areShortcutsShown by areShortcutsShown
        private set

    internal fun areaOf(area: BackingDraftAreas.Area) = when (area) {
        BackingDraftAreas.Area.GROOVE -> groove
        BackingDraftAreas.Area.CHART -> chart
    }

    fun toggleShortcuts() {
        areShortcutsShown = !areShortcutsShown
        println("Backing text shortcuts ${if (areShortcutsShown) "shown" else "hidden"}")
    }

    /** Folds the Shortcuts rows away for the keyboard, which is no pick of the player's and so is not logged. */
    internal fun foldShortcuts() {
        areShortcutsShown = false
    }

    fun find() = open(EditorSearchMode.FIND)

    fun findAndReplace() = open(EditorSearchMode.REPLACE)

    private fun open(mode: EditorSearchMode) {
        println("Backing text search opened: ${mode.name.lowercase()}")
        active.search.open(mode)
    }
}

/**
 * The editing of fields that start as the areas of [draft]. The Shortcuts rows start folded where the song editor's do (a
 * window whose shorter side is a phone's, [EditorKeyboard.isSmallScreen]).
 */
@Composable
internal fun rememberBackingTextEditing(draft: String): BackingTextEditing {
    val areas = remember { BackingDraftAreas.split(draft) }
    val groove = rememberBackingTextArea(area = BackingDraftAreas.Area.GROOVE, text = areas.groove)
    val chart = rememberBackingTextArea(area = BackingDraftAreas.Area.CHART, text = areas.chart)
    val activeArea = rememberSaveable { mutableStateOf(BackingDraftAreas.Area.CHART) }
    val whole = rememberBackingWholeDraft(groove = groove, chart = chart, activeArea = activeArea)
    val isSmallScreen = rememberEditorKeyboard().isSmallScreen
    val areShortcutsShown = rememberSaveable { mutableStateOf(!isSmallScreen) }
    return remember(groove, chart, whole) {
        BackingTextEditing(
            groove = groove,
            chart = chart,
            whole = whole,
            activeArea = activeArea,
            areShortcutsShown = areShortcutsShown,
        )
    }
}
