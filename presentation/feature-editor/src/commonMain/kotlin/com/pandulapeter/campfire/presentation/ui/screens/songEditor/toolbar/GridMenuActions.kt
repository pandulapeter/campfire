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
import androidx.compose.runtime.rememberCoroutineScope
import com.pandulapeter.campfire.presentation.ui.backing.BuiltInBackingStyles
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames
import kotlinx.coroutines.launch

/**
 * What the Grid menu's entries beyond an empty grid do: a strum pattern ([insertStrumPattern]), Chart from chords
 * ([insertChartFromChords]), and Backing style ([insertBackingStyle]), null where the Backing tracks switch is off.
 */
internal class GridMenuActions(
    val onStrumPattern: () -> Unit,
    val onChartFromChords: () -> Unit,
    val onBackingStyle: (() -> Unit)?,
)

/**
 * The [GridMenuActions] writing into [textFieldState]: Chart from chords names its section in the reader's language, and
 * Backing style, offered where [isBackingStyleShown], reads the first built-in of the song's meter as it is pressed.
 */
@Composable
internal fun rememberGridMenuActions(textFieldState: TextFieldState, isBackingStyleShown: Boolean): GridMenuActions {
    val sectionNames = sectionKindNames()
    val coroutineScope = rememberCoroutineScope()
    return remember(textFieldState, isBackingStyleShown, sectionNames) {
        GridMenuActions(
            onStrumPattern = textFieldState::insertStrumPattern,
            onChartFromChords = { textFieldState.insertChartFromChords(sectionNames) },
            onBackingStyle = if (isBackingStyleShown) {
                { coroutineScope.launch { textFieldState.insertBackingStyle(BuiltInBackingStyles.firstForSong(textFieldState.text.toString())) } }
            } else {
                null
            },
        )
    }
}
