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
 * What the actions under a written line typed into do ([TypedLineActions]): a chord added at the caret ([onChord], also
 * Ctrl / Cmd + K), a note after the line ([onNote], a comment written through its sheet), the part cut before the line into a section of the kind picked ([onSectionSplit], null on a part's
 * first line, typing going on at the caret), the line deleted ([onDeleted]), and typing going on in the line above or
 * below ([onArrow], Up or Down at the field's first or last row, answering whether there was one). Each is handed the caret's place in the
 * line's words as typed where it needs it.
 */
@Stable
internal class TypedLineEdits(
    val onChord: (caret: Int) -> Unit,
    val onNote: () -> Unit,
    val onSectionSplit: ((caret: Int, environment: String, label: String?) -> Unit)?,
    val onDeleted: () -> Unit,
    val onArrow: (isUp: Boolean, caret: Int) -> Boolean,
)
