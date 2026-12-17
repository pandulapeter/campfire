/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.pandulapeter.campfire.presentation.ui.platform.AppBuild
import com.pandulapeter.campfire.presentation.ui.platform.appBuild

/**
 * Keeps Ctrl + Cmd + Space, the Mac's key for its emoji and symbols, from every text field under this on iOS, which leaves
 * it to iPadOS's own emoji palette. A Compose text field reads it on iOS as on a Mac and asks for a character palette,
 * which Compose does not implement there: the call throws, and the app ends. It can go once Compose has a palette on iOS.
 *
 * Keys travel only within the window that has the focus, so this is on each window a field can be in: the app's root and
 * `CampfireBottomSheet`. A dialog of another kind that holds a field needs it too. It cannot be left to a key command of
 * UIKit's: a menu's is asked only after the focused field, and SwiftUI keeps the app's own delegates out of the
 * responder chain.
 *
 * Not a `KeyShortcut`, which is listed, hinted, and the same with Ctrl as with Cmd; this key presses nothing.
 */
@Composable
fun Modifier.swallowCharacterPaletteKey(): Modifier {
    if (appBuild != AppBuild.IOS) return this
    val paletteKey = remember { CharacterPaletteKey() }
    return onPreviewKeyEvent { keyEvent ->
        paletteKey.swallows(
            key = keyEvent.key,
            type = keyEvent.type,
            isCtrl = keyEvent.isCtrlPressed,
            isMeta = keyEvent.isMetaPressed,
            isShift = keyEvent.isShiftPressed,
            isAlt = keyEvent.isAltPressed,
        )
    }
}

/** Which key events are the character palette's: its press, and the release of that press, whatever is still held by then. */
internal class CharacterPaletteKey {

    private var isPressSwallowed = false

    fun swallows(key: Key, type: KeyEventType, isCtrl: Boolean, isMeta: Boolean, isShift: Boolean, isAlt: Boolean): Boolean {
        if (key != Key.Spacebar) return false
        // Ctrl or Cmd may go up before Space, whose release then looks like any other's.
        if (type == KeyEventType.KeyUp) return isPressSwallowed.also { isPressSwallowed = false }
        // Exactly the keys Compose maps to the palette. Every other press starts anew, in case a release went elsewhere.
        isPressSwallowed = isCtrl && isMeta && !isShift && !isAlt
        return isPressSwallowed
    }
}
