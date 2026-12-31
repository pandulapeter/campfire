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
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.model.ChordProLine.Lyrics.Formatting
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenuState
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut

/**
 * What the actions under a written line typed into or selected do ([TypedLineActions]): a chord added at the caret
 * ([onChord], also Ctrl / Cmd + K), what Add puts after the line ([onAdded], [AddMenu], the song's [metadata] heading a
 * tune: a note after it, written through its sheet; a tab, sheet music, or bars after its part, which no section can hold), the
 * part cut before the line into a section of the kind picked ([onSectionSplit], null on a part's first line, typing going
 * on at the caret; by its keys, of the part's own kind, [ownEnvironment]), what is done with the line as a whole ([line]), a style or a colour set
 * on the words selected or the whole line ([onFormatted], [LineFormat], also Ctrl / Cmd + B, I, and U), and typing
 * going on in the line above or below ([onArrow], Up or Down at the field's first or last row and Tab anywhere, answering whether there
 * was one), and Add's picture menu ([pictures], pictures written after [pictureAfter], also Ctrl / Cmd + Shift + I). Each is handed the caret's place in the line's words as typed where it needs it.
 */
@Stable
internal class TypedLineEdits(
    val metadata: ChordProMetadata,
    val onChord: (caret: Int) -> Unit,
    val onAdded: (PartAddition) -> Unit,
    val onSectionSplit: ((caret: Int, environment: String, label: String?) -> Unit)?,
    val ownEnvironment: String,
    val line: WholeLineEdits,
    val onFormatted: (format: LineFormat, selection: TextRange) -> Unit,
    val onArrow: (isUp: Boolean, caret: Int) -> Boolean,
    val pictureAfter: () -> Int,
    val pictures: OverflowMenuState,
)

/**
 * What the actions under a line do with it as a whole: a copy of it after it ([onDuplicated], typing going on in the copy at
 * the caret), the line deleted ([onDeleted]), and the line moved up or down ([onMoved], where [canMove] says it can go,
 * typing going on in it at the caret).
 */
@Stable
internal class WholeLineEdits(
    val onDuplicated: (caret: Int) -> Unit,
    val onDeleted: () -> Unit,
    val canMove: (isUp: Boolean) -> Boolean,
    val onMoved: (isUp: Boolean, caret: Int) -> Unit,
)

/** Does what the line's action for [shortcut] does ([TypedLineActions]), over [selection] or at its start, the caret. */
internal fun TypedLineEdits.onShortcut(shortcut: KeyShortcut, selection: TextRange) {
    val caret = selection.start
    when (shortcut) {
        KeyShortcut.ADD_CHORD -> onChord(caret)
        KeyShortcut.MOVE_LINE_UP -> if (line.canMove(true)) line.onMoved(true, caret)
        KeyShortcut.MOVE_LINE_DOWN -> if (line.canMove(false)) line.onMoved(false, caret)
        KeyShortcut.BOLD -> onFormatted(LineFormat.Styled(Formatting.Style.BOLD), selection)
        KeyShortcut.ITALIC -> onFormatted(LineFormat.Styled(Formatting.Style.ITALIC), selection)
        KeyShortcut.UNDERLINE -> onFormatted(LineFormat.Styled(Formatting.Style.UNDERLINE), selection)
        KeyShortcut.NEW_SECTION_HERE -> onSectionSplit?.invoke(caret, ownEnvironment, null)
        KeyShortcut.INSERT_IMAGE -> pictures.open()
        else -> Unit
    }
}
