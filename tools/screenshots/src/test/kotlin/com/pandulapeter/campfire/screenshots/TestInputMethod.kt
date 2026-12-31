/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.text.input.EditCommand
import androidx.compose.ui.text.input.ImeOptions
import androidx.compose.ui.text.input.TextFieldValue

/**
 * The input method of the field being typed into, which a test types through as the system does: what is committed and what is
 * still being composed (a dead key waiting for its letter, a word a phone's keyboard may still correct), with no frame between
 * two of them unless the test draws one.
 */
@OptIn(ExperimentalComposeUiApi::class)
internal class TestInputMethod {
    private var request: PlatformTextInputMethodRequest? = null

    /** What the field says of itself to the keyboard, null while none is typed into. */
    val options: ImeOptions? get() = request?.imeOptions

    /** Hears which field of [content] is typed into, a dialog's included. */
    @Composable
    fun Content(content: @Composable () -> Unit) = InterceptPlatformTextInput(
        interceptor = { request, nextHandler ->
            this.request = request
            try {
                nextHandler.startInputMethod(request)
            } finally {
                if (this.request === request) this.request = null
            }
        },
        content = content,
    )

    /** [committed] in place of what was being composed, then [composing] in the place after it, as one event of the system's. */
    fun type(committed: String = "", composing: String = "") = checkNotNull(request) { "No field is being typed into." }.editText {
        commitText(committed, 1)
        if (composing.isNotEmpty()) setComposingText(composing, 1)
    }

    /** The letters [start] to [end] taken up as a word still being composed, or let go of, with nothing typed: a phone's keyboard does so where a tap lands. */
    fun compose(start: Int, end: Int) = checkNotNull(request) { "No field is being typed into." }.editText { setComposingRegion(start, end) }

    fun finishComposing() = checkNotNull(request) { "No field is being typed into." }.editText { finishComposingText() }

    /** What the field holds and has selected, as it tells the system. */
    val value: TextFieldValue get() = checkNotNull(request) { "No field is being typed into." }.value()

    /** Carries out [commands] as one event of the system's, as a browser and a phone's keyboard that count in [value] send them. */
    fun edit(vararg commands: EditCommand) = checkNotNull(request) { "No field is being typed into." }.onEditCommand(commands.toList())

    /** The character before the caret taken out, as a phone's keyboard does it. */
    fun deleteBackwards() = checkNotNull(request) { "No field is being typed into." }.editText { deleteSurroundingTextInCodePoints(1, 0) }
}
