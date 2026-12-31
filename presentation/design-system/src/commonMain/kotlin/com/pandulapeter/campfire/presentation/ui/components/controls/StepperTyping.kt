/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.controls

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.foundation.text.input.setTextAndSelectAll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow

/**
 * What keeps the text of a [StepperField] and its stepper's number together, whichever changes, and however many edits come
 * before a frame. While the field is typed into, its text is the user's: a number of the range in it is handed over at once,
 * and only a number that something else set replaces it. Otherwise the text is the number.
 */
internal class StepperTyping(
    private val state: TextFieldState,
    private var entry: StepperEntry,
) {

    var isFocused by mutableStateOf(false)
        private set

    /**
     * The numbers handed over that [entry] has not come back with, the latest last. It says a frame late what was set, and by
     * then the text may be ahead of it (565 after the 56 that was set, 300 after 30).
     */
    private val handedOver = mutableListOf<Int>()
    private var numberAtFocus = entry.number

    /** The number as set last, which [entry] may not have yet. */
    private val number get() = handedOver.lastOrNull() ?: entry.number

    @Composable
    fun KeepWithNumber(entry: StepperEntry) {
        SideEffect { this.entry = entry }
        LaunchedEffect(entry.number) { onNumberSet(entry.number) }
        LaunchedEffect(this) {
            snapshotFlow { state.text.toString() }.collect { text -> if (isFocused) typedNumber(text, this@StepperTyping.entry.range)?.let(::handOver) }
        }
        // By the text too: a number set and set back within a frame changes nothing else.
        if (!isFocused) LaunchedEffect(entry.number, state.text.toString()) { show(entry.number) }
    }

    fun onFocusChanged(isFocused: Boolean) {
        if (isFocused == this.isFocused) return
        if (isFocused) {
            numberAtFocus = number
            // The number is there to be typed over rather than edited a digit at a time. This covers Tab; a press places its
            // caret once it is released, which selectsAllOnRelease answers.
            state.edit { selectAll() }
        } else {
            settle()
            handedOver.clear()
        }
        this.isFocused = isFocused
    }

    /**
     * Takes a number past the range as its nearest end, since otherwise the prefix the typing set on the way (45 of 450) would
     * stay, which is no number anybody typed; the field then shows the value.
     */
    fun settle() {
        state.text.toString().toIntOrNull()?.let { handOver(it.coerceIn(entry.range)) }
        show(number)
    }

    /** One up or down from what is typed, as the arrows do. */
    fun step(delta: Int) {
        val stepped = ((typedNumber(state.text, entry.range) ?: number) + delta).coerceIn(entry.range)
        handOver(stepped)
        show(stepped)
    }

    /** Puts back the number the field was focused at, whatever is typed. */
    fun revert() {
        handOver(numberAtFocus)
        show(numberAtFocus)
    }

    private fun handOver(typed: Int) {
        if (typed == number) return
        handedOver += typed
        entry.onEntered(typed)
    }

    private fun onNumberSet(number: Int) {
        val index = handedOver.indexOf(number)
        if (index >= 0) return handedOver.subList(0, index + 1).clear()
        handedOver.clear()
        if (isFocused) show(number)
    }

    private fun show(number: Int) {
        if (state.text.toString().toIntOrNull() != number) state.setTextAndSelectAll(number.toString())
    }
}
