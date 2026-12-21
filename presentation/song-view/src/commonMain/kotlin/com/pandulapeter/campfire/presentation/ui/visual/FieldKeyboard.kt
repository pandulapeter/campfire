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

/**
 * Whether the touch keyboard going away is the player putting it away from a line's field, which ends the line's typing
 * ([onChanged]), or only another window's keyboard leaving. A keyboard counts as the field's once it is seen up while
 * the field's window has the focus, unless it was up while the window had not: it is then another window's (a chord
 * sheet's field, the line's typing going on as the sheet closes), which Android takes away as the focus comes back,
 * before the field's own comes up, until it has gone once. Taken for the field's, its leaving would end the typing just
 * started, and the field's own keyboard, already on its way, would stay up with nothing to type into.
 */
internal class FieldKeyboard {

    private var isSeen = false
    private var isOtherWindows = false

    /** The keyboard now [isVisible], the field's window holding the focus as [isWindowFocused]: whether typing ends. */
    fun onChanged(isVisible: Boolean, isWindowFocused: Boolean): Boolean {
        if (!isVisible) {
            isOtherWindows = false
            return isSeen
        }
        if (!isWindowFocused) isOtherWindows = true
        if (!isOtherWindows) isSeen = true
        return false
    }
}
