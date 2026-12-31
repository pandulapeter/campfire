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

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.ui.dialogs.SingleConfirmation

/**
 * Whether the [CampfireBottomSheet] around it has started closing - its close button, a Save that closes it, a swipe or
 * the scrim. The sheet stays on screen and live for the length of its slide, and a Save tapped in it would write the
 * draft the close button had just cancelled, so the actions that write ask this first, and so do the ones that open
 * something over the sheet. A form is as good as closing from the press that confirmed it on, while its write runs
 * ([SingleConfirmation.isConfirmed]), and is itself again where that fails. It is a function rather than a
 * value, read at the tap, so that nothing recomposes on the frames of the slide.
 */
val LocalIsSheetClosing = compositionLocalOf<() -> Boolean> { { false } }

/**
 * Runs what a press in the content of the sheet around it writes at once, unless the sheet has started closing
 * ([LocalIsSheetClosing]): one sliding out still hears a finger, a key, and a screen reader, and what it was open on may be gone.
 */
@Composable
fun whileSheetIsOpen(): (write: () -> Unit) -> Unit {
    val isClosing = LocalIsSheetClosing.current
    return { write -> if (!isClosing()) write() }
}

/**
 * [value] as it was when the sheet around it started closing ([LocalIsSheetClosing]), for content the sheet's last action
 * changes the height of (a chord typed unfolds its qualities): Material starts the slide over at every change of the height
 * it anchors the sheet by, which would hold the sheet up, and every key pressed meanwhile with it.
 */
@Composable
fun <T> keptWhileClosing(value: T): T {
    val isClosing = LocalIsSheetClosing.current
    val kept = remember { arrayOf<Any?>(value) }
    if (!isClosing()) kept[0] = value
    @Suppress("UNCHECKED_CAST")
    return kept[0] as T
}

/** The column of a [CampfireBottomSheet], which its content can also close the sheet from. */
class BottomSheetContentScope(
    columnScope: ColumnScope,
    private val close: () -> Unit,
) : ColumnScope by columnScope {

    fun close() = close.invoke()
}
