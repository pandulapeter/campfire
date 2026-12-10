/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.toolbar

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames

/** What the Grid menu's entries beyond an empty grid do: a strum pattern ([insertStrumPattern]) and Chart from chords ([insertChartFromChords]). */
internal class GridMenuActions(
    val onStrumPattern: () -> Unit,
    val onChartFromChords: () -> Unit,
)

/** The [GridMenuActions] writing into [textFieldState]: Chart from chords names its section in the reader's language. */
@Composable
internal fun rememberGridMenuActions(textFieldState: TextFieldState): GridMenuActions {
    val sectionNames = sectionKindNames()
    return remember(textFieldState, sectionNames) {
        GridMenuActions(
            onStrumPattern = textFieldState::insertStrumPattern,
            onChartFromChords = { textFieldState.insertChartFromChords(sectionNames) },
        )
    }
}
