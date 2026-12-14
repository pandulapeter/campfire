/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.Stable
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut

/**
 * What the actions under a written line typed into or selected do ([TypedLineActions]): a chord added at the caret
 * ([onChord], also Ctrl / Cmd + K), what Add puts after the line ([onAdded], [AddMenu], the song's [metadata] heading a
 * tune: a note after it, written through its sheet; a tab, sheet music, or bars after its part, which no section can hold), the
 * part cut before the line into a section of the kind picked ([onSectionSplit], null on a part's first line, typing going
 * on at the caret; by its keys, of the part's own kind, [ownEnvironment]), the line deleted ([onDeleted]), the line moved
 * up or down ([onMoved], where [canMoveUp] and [canMoveDown] say it can go, typing going on in it at the caret), and typing
 * going on in the line above or below ([onArrow], Up or Down at the field's first or last row, answering whether there
 * was one), and Add's picture menu ([pictures], pictures written after [pictureAfter], also Ctrl / Cmd + Shift + I). Each is handed the caret's place in the line's words as typed where it needs it.
 */
@Stable
internal class TypedLineEdits(
    val metadata: ChordProMetadata,
    val onChord: (caret: Int) -> Unit,
    val onAdded: (PartAddition) -> Unit,
    val onSectionSplit: ((caret: Int, environment: String, label: String?) -> Unit)?,
    val ownEnvironment: String,
    val onDeleted: () -> Unit,
    val canMoveUp: Boolean,
    val canMoveDown: Boolean,
    val onMoved: (isUp: Boolean, caret: Int) -> Unit,
    val onArrow: (isUp: Boolean, caret: Int) -> Boolean,
    val pictureAfter: Int,
    val pictures: OverflowMenuState,
)

/** Does what the line's action for [shortcut] does ([TypedLineActions]), at [caret]. */
internal fun TypedLineEdits.onShortcut(shortcut: KeyShortcut, caret: Int) {
    when (shortcut) {
        KeyShortcut.ADD_CHORD -> onChord(caret)
        KeyShortcut.MOVE_LINE_UP -> if (canMoveUp) onMoved(true, caret)
        KeyShortcut.MOVE_LINE_DOWN -> if (canMoveDown) onMoved(false, caret)
        KeyShortcut.NEW_SECTION_HERE -> onSectionSplit?.invoke(caret, ownEnvironment, null)
        KeyShortcut.INSERT_IMAGE -> pictures.open()
        else -> Unit
    }
}
