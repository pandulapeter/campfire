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

/**
 * What an item of the Visual pane typed as written ([VisualSourceField]) asks of its host, each by its first line in the
 * text: its lines as the draft now holds them ([sourceOf], null where it has no such lines); its lines edited ([onEdited]: its lines as typed over and the stretch that changed, a run of typing one undo
 * step), the item moved past the line or item beside it ([onMoved]: its lines as typed, answering the index of its first
 * line where it moved, null where it could not, which [canMove] tells beforehand), and the item removed ([onRemoved], its lines as typed).
 */
@Stable
internal class VisualItemActions(
    val sourceOf: (lines: IntRange) -> String?,
    val onEdited: (line: Int, previous: String, edit: TypedEdit, run: TypingRun) -> Unit,
    val onMoved: (lines: IntRange, isUp: Boolean) -> Int?,
    val canMove: (lines: IntRange, isUp: Boolean) -> Boolean,
    val onRemoved: (lines: IntRange) -> Unit,
)
