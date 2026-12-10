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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager

/**
 * What takes the focus as a line of the Visual pane stops being typed into: the editor's own target, whose keys (its
 * Undo, Save, and Find) are heard only along the focus path, so focus given to nothing would leave them unheard until
 * something in the editor is clicked. Null where nothing provides one, the focus then simply cleared.
 */
val LocalTypingEndFocus = staticCompositionLocalOf<FocusRequester?> { null }

/**
 * Ends the typing of a line of the Visual pane the one way that leaves the editor's keys heard: the focus handed to
 * [LocalTypingEndFocus] (else cleared), which the field losing it hears as its end. A field that simply leaves the
 * composition while focused leaves the focus nowhere, so every way of ending typing goes through this.
 */
@Composable
internal fun rememberTypingEnd(): () -> Unit {
    val focusManager = LocalFocusManager.current
    val endFocus = LocalTypingEndFocus.current
    return remember(focusManager, endFocus) { { if (endFocus != null) endFocus.requestFocus() else focusManager.clearFocus() } }
}
