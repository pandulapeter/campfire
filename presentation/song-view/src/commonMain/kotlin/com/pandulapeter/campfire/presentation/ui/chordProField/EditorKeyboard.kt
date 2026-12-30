/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.SHORT_WINDOW_HEIGHT
import kotlinx.coroutines.flow.first

/**
 * What the keyboard leaves the editor, read through states derived from its inset so that it sliding in recomposes the
 * editor only as it crosses a line these care about, not on every frame of its animation.
 *
 * @param isSmallScreen Whether the shorter side of the window is a phone's. The two rows of insertions are taller than
 *   what a phone has left for the text once the keyboard is up, so a phone opens the editor with them folded away. The
 *   shorter side is what decides that rather than the width class: a phone turned sideways is wide enough to count as a
 *   large screen and is the one with the least height of all.
 * @param isControlRowHiddenState Above a phone's landscape keyboard the control row would leave the field a single
 *   line, so there it gives way and only its quick buttons chevron stays, in the title row; transposing and switching panes
 *   wait for the keyboard to go.
 */
class EditorKeyboard(
    val isSmallScreen: Boolean,
    val isKeyboardVisibleState: State<Boolean>,
    val isTypingInShortWindowState: State<Boolean>,
    val isControlRowHiddenState: State<Boolean>,
)

@Composable
fun rememberEditorKeyboard(): EditorKeyboard {
    val windowContainerSize = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val isSmallScreen = with(density) { minOf(windowContainerSize.width, windowContainerSize.height).toDp() } < SMALL_SCREEN_SIZE
    val ime = WindowInsets.ime
    val windowHeight = with(density) { windowContainerSize.height.toDp() }
    val isKeyboardVisibleState = remember(ime, density, windowHeight) {
        derivedStateOf { isKeyboardUp(imeHeight = with(density) { ime.getBottom(this).toDp() }, windowHeight = windowHeight) }
    }
    val isTypingInShortWindowState = remember(ime, density, windowHeight) {
        derivedStateOf { isTypingInShortWindow(imeHeight = with(density) { ime.getBottom(this).toDp() }, windowHeight = windowHeight) }
    }
    val isControlRowHiddenState = remember(ime, density, windowHeight) {
        derivedStateOf { isControlRowHidden(imeHeight = with(density) { ime.getBottom(this).toDp() }, windowHeight = windowHeight) }
    }
    return EditorKeyboard(
        isSmallScreen = isSmallScreen,
        isKeyboardVisibleState = isKeyboardVisibleState,
        isTypingInShortWindowState = isTypingInShortWindowState,
        isControlRowHiddenState = isControlRowHiddenState,
    )
}

/**
 * Whether a keyboard takes room from the text: one [imeHeight] tall over the window, or, in a browser that shortens the page
 * for its keyboard and reports no inset (`KeyboardInsets`), one told by a [windowHeight] no phone has without it. A
 * window that short for another reason (made so, or a page zoomed in on) is served the same way, its text needing the
 * room as much, until it is made taller.
 */
internal fun isKeyboardUp(imeHeight: Dp, windowHeight: Dp) = imeHeight > 0.dp || windowHeight < MIN_WINDOW_WITHOUT_KEYBOARD

/** Whether the keyboard, [imeHeight] tall, leaves a window [windowHeight] tall a short one. */
internal fun isTypingInShortWindow(imeHeight: Dp, windowHeight: Dp) = isKeyboardUp(imeHeight, windowHeight) && windowHeight - imeHeight < SHORT_WINDOW_HEIGHT

/** Whether the keyboard, [imeHeight] tall, leaves a window [windowHeight] tall too little for the control row. */
internal fun isControlRowHidden(imeHeight: Dp, windowHeight: Dp) = isKeyboardUp(imeHeight, windowHeight) && windowHeight - imeHeight < MIN_ROOM_FOR_CONTROL_ROW

private val SMALL_SCREEN_SIZE = 600.dp

/**
 * Under the page a browser's own bars leave of the smallest phone on its side (about 240dp), and too little for more than
 * two lines of text under the 64dp title row and the 56dp control row.
 */
private val MIN_WINDOW_WITHOUT_KEYBOARD = 180.dp

/**
 * The least the keyboard has to leave of the window for the editor's control row to stay over the field: the 48dp
 * compact title row, the 56dp control row and three 18sp lines with the field's padding. The smallest phone keeps
 * about 340dp upright and so keeps the row, and about 112dp on its side and so loses it.
 */
private val MIN_ROOM_FOR_CONTROL_ROW = 240.dp

/**
 * Folds the toolbar once when the keyboard appears ([onFold]). The user can reopen the shortcuts while typing, and
 * closing the keyboard leaves their current choice intact.
 */
@Composable
fun FoldToolbarWithKeyboard(keyboard: EditorKeyboard, isKeyboardVisible: Boolean, onFold: () -> Unit) {
    val latestOnFold by rememberUpdatedState(onFold)
    LaunchedEffect(isKeyboardVisible) {
        if (!isKeyboardVisible) return@LaunchedEffect
        // The keyboard's inset is animated, so its first frame is only a few pixels and a large window is not short
        // yet: the rows are folded once the keyboard has grown far enough to make it so, if it ever does.
        if (!keyboard.isSmallScreen) snapshotFlow { keyboard.isTypingInShortWindowState.value }.first { it }
        latestOnFold()
    }
}
