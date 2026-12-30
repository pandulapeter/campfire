/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.sheet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester

/**
 * The [FocusRequester] of the field a dialog opens onto. A dialog that is there to be typed into puts the caret in
 * its first field rather than asking for one more tap, which on a touch platform is also what brings the keyboard
 * up with it - and every such dialog here has one field that obviously comes first (its first field, or its only one,
 * under whatever the dialog has to say before it), so there is only ever the one field to open on. The forms that are opened to be looked over as much as to be typed into are the exception,
 * opening on none of their fields: the song metadata form unless one of its fields was itself pressed, and a setlist's details being edited. Both assignment
 * sheets and the style picker leave their search fields unfocused. A sheet of rows opens on a row only where that row is
 * new and empty: the links sheet of a song with no links, and each row its Add link makes.
 *
 * @param isFocused Whether the field is given the caret as the dialog opens, for a dialog that does so only some of the
 *   ways it is opened.
 */
@Composable
fun rememberFirstFieldFocusRequester(isFocused: Boolean = true): FocusRequester {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (isFocused) focusRequester.requestFocusWhenOpened() }
    return focusRequester
}

/**
 * Gives what a sheet opens onto the focus, asking again on the frames that follow for as long as it is refused: on iOS
 * a sheet's content takes no focus in the frame it is composed in, so a single request from an effect is lost there, and
 * with it the keyboard. Given up on after [OPENING_FOCUS_FRAMES], for a field that cannot take the focus at all.
 */
suspend fun FocusRequester.requestFocusWhenOpened() {
    repeat(OPENING_FOCUS_FRAMES) {
        if (requestFocus()) return
        withFrameNanos { }
    }
}

private const val OPENING_FOCUS_FRAMES = 10
