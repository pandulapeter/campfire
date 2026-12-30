/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs

import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.LocalIsSheetClosing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lets a dialog's confirmation through once, and closes the dialog when what it confirmed is done: at once where there is
 * nothing to wait for, and otherwise as the write ends, so that one that fails (a full disk) leaves the form up with
 * everything typed into it, its message said, to be confirmed again.
 *
 * Until the dialog has left, its button and the keyboard's Done key are both still live, and a second tap would create
 * the song or the setlist a second time. The state is written as the event is handled, so the second event of the same
 * frame already reads it. That is the keyboard's Done and the button landing on the same frame; a Done that comes after
 * the sheet has started closing is dropped by the form itself, through [LocalIsSheetClosing]. The sheet's close after a
 * confirmation cannot be taken back ([CampfireBottomSheet]), so one that went through is never left on a sheet that
 * stays up.
 */
@Stable
class SingleConfirmation internal constructor(private val scope: CoroutineScope) {

    /**
     * Whether it was confirmed, from the press on until the form is gone or its write failed. The sheet handed this rests
     * meanwhile ([CampfireBottomSheet]), and nothing in the form counts as unsaved.
     */
    var isConfirmed by mutableStateOf(false)
        private set

    /**
     * Whether the write takes long enough to be shown, as it does where something else holds the files: the button greys and
     * the keyboard goes. Not for the milliseconds a write takes otherwise, since Material starts a sheet's slide again with
     * every change of its height, and one leaving along with the keyboard would hang until that is down.
     */
    var isWaiting by mutableStateOf(false)
        private set

    /** [confirm] answers whether what it started was done, null where the dialog has nothing to wait for. */
    operator fun invoke(close: () -> Unit, confirm: () -> Deferred<Boolean>?) {
        if (isConfirmed) return
        isConfirmed = true
        val isDone = confirm() ?: return close()
        scope.launch {
            val showing = launch {
                delay(SHOWN_WAIT_MILLIS)
                isWaiting = true
            }
            val isWritten = isDone.await()
            showing.cancel()
            if (isWritten) return@launch close()
            isWaiting = false
            isConfirmed = false
        }
    }
}

@Composable
fun rememberSingleConfirmation(): SingleConfirmation {
    val scope = rememberCoroutineScope()
    return remember(scope) { SingleConfirmation(scope) }
}

/** Far longer than a write takes that nothing holds up, and short enough for a form that waits to say so at once. */
private const val SHOWN_WAIT_MILLIS = 250L
