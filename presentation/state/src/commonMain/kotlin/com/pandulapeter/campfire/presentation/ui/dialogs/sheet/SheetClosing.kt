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

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * How a [CampfireBottomSheet] slides away when one of its own controls closes it. Hiding the sheet by hand does not count
 * as dismissing it, so the dialog state is cleared ([onDismiss]) once it is gone: left as it was, the invisible sheet's
 * modal layer would stay over the screen, swallowing the next tap. The close button's hide only counts when it ran to its
 * end: one cut short by a finger taking hold of the sheet leaves the sheet where Material settles it, with the draft still
 * in it, and one cut short by another dialog replacing the sheet has nothing left to dismiss.
 */
@OptIn(ExperimentalMaterial3Api::class)
internal class SheetClosing(private val sheetState: SheetState, private val scope: CoroutineScope, private val onDismiss: () -> Unit) {

    /** Set as the tap is handled, so the second tap of the same frame already reads it. */
    private var isRequested by mutableStateOf(false)

    /**
     * Set by a close that follows something the sheet has already done - a Save, a Create, a Delete. Such a hide is
     * never taken back: the sheet's gestures are off for the slide, and a hide cut short anyway is finished from where
     * it is, since a sheet left up after its action would offer an action that has already happened.
     */
    var isFinal by mutableStateOf(false)
        private set

    /** Material's own hide (a swipe, the scrim) shows up as the sheet's target becoming Hidden while it is still on screen. */
    fun isClosing() = isRequested || (sheetState.targetValue == SheetValue.Hidden && sheetState.currentValue != SheetValue.Hidden)

    fun request(isFinal: Boolean) {
        // Also over a close under way: what the sheet was for may be done while its close button's hide still runs.
        if (isFinal) this.isFinal = true
        if (isRequested) return
        isRequested = true
        scope.launch { sheetState.hide() }.invokeOnCompletion { cause ->
            when {
                cause == null -> onDismiss()
                // A finger that took hold of the sheet keeps it, and its actions with it.
                !this.isFinal -> isRequested = false
                else -> scope.launch { finishHiding() }.invokeOnCompletion { onDismiss() }
            }
        }
    }

    /**
     * Ends a hide cut short after the sheet's action: by a hide of Material's own (the scrim, back, Escape), which is let
     * run to its end, or by a press that took hold of the sheet before the recomposition that turned its gestures off, from
     * whose hold it is hidden again. A frame first, by which either has started. Calling hide while Material's own runs
     * would cancel that one, and back's settle dismisses in one frame when it is cancelled.
     */
    private suspend fun finishHiding() {
        while (sheetState.isVisible) {
            withFrameNanos { }
            if (sheetState.isAnimationRunning && sheetState.targetValue == SheetValue.Hidden) continue
            try {
                sheetState.hide()
            } catch (exception: CancellationException) {
                // Refused while a press still holds the sheet: tried again on the next frame.
                currentCoroutineContext().ensureActive()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberSheetClosing(sheetState: SheetState, onDismiss: () -> Unit): SheetClosing {
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    return remember(sheetState, scope) { SheetClosing(sheetState, scope) { currentOnDismiss() } }
}
