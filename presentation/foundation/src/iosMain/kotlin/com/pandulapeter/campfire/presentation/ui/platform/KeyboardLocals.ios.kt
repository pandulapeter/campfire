/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.remember
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.TextInputContainer
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.uikit.LocalTextInputContainer

@OptIn(InternalComposeUiApi::class)
@Composable
internal actual fun sessionOnlyTextInput(): ProvidedValue<*>? {
    val container = LocalTextInputContainer.current
    return LocalTextInputContainer provides remember(container) { SessionOnlyTextInputContainer(container) }
}

/**
 * Hands [container] the app's fields as ones that take text only while they are typed into.
 *
 * A field that loses the focus commits its composition (the pinyin or romaji no candidate was picked for) and ends its
 * session, and one taken off the screen ends with its word in place; only then does its view resign as first responder, and
 * UIKit, which still holds the word as marked, inserts it. With no session that reaches the field through its
 * [TextInputContainer.Delegate], past the composition it was meant to replace, and the word would stand in the text twice.
 * Compose needs the delegate to take text for filling in and saving passwords alone, which the app has no field for.
 *
 * The delegate is internal to Compose, so a new version may take it away; this goes once Compose itself drops what UIKit
 * inserts as a session ends.
 */
@OptIn(InternalComposeUiApi::class)
private class SessionOnlyTextInputContainer(private val container: TextInputContainer) : TextInputContainer by container {

    override fun createTextInput(delegate: TextInputContainer.Delegate) = container.createTextInput(SessionOnlyDelegate(delegate))
}

/** Answers for the field [delegate] as it is, and leaves its text alone. */
@OptIn(InternalComposeUiApi::class)
private class SessionOnlyDelegate(delegate: TextInputContainer.Delegate) : TextInputContainer.Delegate by delegate {

    override fun insertText(text: String) = Unit

    override fun replaceRange(range: TextRange, text: String) = Unit

    override fun deleteBackward() = Unit

    override fun setMarkedText(markedText: String?, selectedRange: TextRange) = Unit
}
