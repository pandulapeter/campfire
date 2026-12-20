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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/**
 * The keys that leave a line of the Visual pane typed into or selected. Escape ends it ([onEnded]), unless a menu of its
 * row is open ([isMenuOpen]), which that Escape closes instead. Tab goes on in the line below and Shift + Tab in the one
 * above ([onLineLeft], answering whether there was one), or ends it at the song's edge, so that Tab never writes white
 * space among the words and the focus is never caught in the song.
 */
internal class LineLeavingKeys(
    private val isMenuOpen: () -> Boolean,
    private val onLineLeft: (isUp: Boolean) -> Boolean,
    private val onEnded: () -> Unit,
) {

    /** Whether the Escape held was pressed for the line: the menu it closes may be gone by the time it is released. */
    private var isEscapeTaken = false

    /** Whether [keyEvent] is one of them, then taken, press and release both. */
    fun isTaken(keyEvent: KeyEvent): Boolean = when {
        keyEvent.key == Key.Escape -> isEscapeTaken(keyEvent)
        keyEvent.key == Key.Tab && !keyEvent.isCtrlPressed && !keyEvent.isAltPressed && !keyEvent.isMetaPressed -> {
            if (keyEvent.type == KeyEventType.KeyDown && !onLineLeft(keyEvent.isShiftPressed)) onEnded()
            true
        }
        else -> false
    }

    /**
     * Ends on its release, and the press is taken too: Compose turns an Escape nobody consumed into a back, which would
     * leave the editor rather than the line.
     */
    private fun isEscapeTaken(keyEvent: KeyEvent): Boolean {
        if (keyEvent.type == KeyEventType.KeyDown) {
            isEscapeTaken = !isMenuOpen()
            return isEscapeTaken
        }
        return isEscapeTaken.also {
            isEscapeTaken = false
            if (it) onEnded()
        }
    }
}
