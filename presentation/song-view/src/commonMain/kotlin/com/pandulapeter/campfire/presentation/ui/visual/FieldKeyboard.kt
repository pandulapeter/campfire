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

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/**
 * Whether the touch keyboard going away is the player putting it away from a field of the Visual pane, which ends its
 * typing ([typingEndAfter]), or only another window's keyboard leaving, or the phone being turned. A keyboard counts as
 * the field's once it is seen up while the field's window has the focus, unless it was up while the window had not: it is
 * then another window's (a chord sheet's field, the line's typing going on as the sheet closes), which Android takes away
 * as the focus comes back, before the field's own comes up, until it has gone once. Taken for the field's, its leaving
 * would end the typing just started, and the field's own keyboard, already on its way, would stay up with nothing to type
 * into.
 *
 * Android takes the field's own away as the phone turns, too, and brings it back half a second later. The window's new
 * width comes with the keyboard's leaving (Android 17) or after it (Android 11), so a keyboard gone is put away only once
 * the width has had the time to change. The height says nothing: a keyboard may change it.
 */
internal class FieldKeyboard {

    private var isSeen = false
    private var isOtherWindows = false
    private var isGone = false
    private var seenWidth = 0

    /**
     * The keyboard now [isVisible], the field's window [windowWidth] wide and holding the focus as [isWindowFocused]: how
     * long after typing ends, unless any of them changes by then; null where it goes on.
     */
    fun typingEndAfter(isVisible: Boolean, isWindowFocused: Boolean, windowWidth: Int): Duration? {
        if (isVisible) {
            if (!isWindowFocused) isOtherWindows = true
            if (isGone && isOtherWindows) return Duration.ZERO
            isGone = false
            if (!isOtherWindows) {
                isSeen = true
                seenWidth = windowWidth
            }
            return null
        }
        isOtherWindows = false
        if (isSeen && windowWidth != seenWidth) isSeen = false
        isGone = isSeen
        return if (!isSeen) null else if (isWindowFocused) TURN_TIME else Duration.ZERO
    }

    companion object {
        val TURN_TIME = 500.milliseconds
    }
}

/** Calls [onEnd] as the touch keyboard is put away from the field typed into, a new one with each [field] ([FieldKeyboard]). */
@Composable
internal fun EndTypingWithKeyboard(field: Any, onEnd: () -> Unit) {
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val isVisible by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    val windowInfo = LocalWindowInfo.current
    val isWindowFocused = windowInfo.isWindowFocused
    val windowWidth = windowInfo.containerSize.width
    val keyboard = remember(field) { FieldKeyboard() }
    val currentOnEnd by rememberUpdatedState(onEnd)
    LaunchedEffect(keyboard, isVisible, isWindowFocused, windowWidth) {
        keyboard.typingEndAfter(isVisible = isVisible, isWindowFocused = isWindowFocused, windowWidth = windowWidth)?.let {
            delay(it)
            currentOnEnd()
        }
    }
}
